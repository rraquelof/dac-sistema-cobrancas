package br.edu.ifpb.dac.manager.business;

import br.edu.ifpb.dac.manager.api.CobrancaRequest;
import br.edu.ifpb.dac.manager.infra.ChargeProxySoapClient;
import br.edu.ifpb.dac.manager.infra.ClienteRepository;
import br.edu.ifpb.dac.manager.infra.CobrancaRepository;
import br.edu.ifpb.dac.manager.infra.DatabaseConnection;
import br.edu.ifpb.dac.manager.infra.MailtrapEmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class CobrancaService {

    private static final Logger log = LoggerFactory.getLogger(CobrancaService.class);
    private static final Set<String> STATUS_VALIDOS = Set.of("PENDING", "REGISTERED", "CANCELED", "PAID");

    private final DatabaseConnection databaseConnection;
    private final ClienteRepository clienteRepository;
    private final CobrancaRepository cobrancaRepository;
    private final ChargeProxySoapClient soapClient;
    private final MailtrapEmailService emailService;

    public CobrancaService(
            DatabaseConnection databaseConnection,
            ClienteRepository clienteRepository,
            CobrancaRepository cobrancaRepository,
            ChargeProxySoapClient soapClient,
            MailtrapEmailService emailService
    ) {
        this.databaseConnection = databaseConnection;
        this.clienteRepository = clienteRepository;
        this.cobrancaRepository = cobrancaRepository;
        this.soapClient = soapClient;
        this.emailService = emailService;
    }

    public Cobranca criarCobranca(CobrancaRequest request) {
        if (request == null || request.clienteId() == null) {
            throw new IllegalArgumentException("clienteId e obrigatorio.");
        }
        if (request.valor() == null || request.valor().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("valor deve ser maior que zero.");
        }

        LocalDate vencimento = parseVencimento(request.vencimento());
        String descricao = normalizarDescricao(request.descricao());

        CobrancaRepository.ClienteInfo cliente;
        Cobranca pendente;

        try (Connection connection = databaseConnection.getConnection()) {
            try {
                cliente = cobrancaRepository.buscarClienteInfo(connection, request.clienteId())
                        .orElseThrow(() -> new NoSuchElementException("Cliente nao encontrado: id=" + request.clienteId()));
                pendente = cobrancaRepository.salvarPendente(
                        connection,
                        cliente.id(),
                        request.valor(),
                        descricao,
                        vencimento
                );
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao criar cobranca pendente: " + ex.getMessage(), ex);
        }

        String asaasCustomerId = cliente.asaasCustomerId();
        if (asaasCustomerId == null || asaasCustomerId.isBlank()) {
            ChargeProxySoapClient.ClienteSoapResponse clienteSoap = soapClient.criarCliente(
                    cliente.nome(),
                    cliente.email(),
                    cliente.cpf()
            );
            if (clienteSoap.id() == null || clienteSoap.id().isBlank()) {
                throw new RuntimeException("charge-proxy nao retornou o id do cliente no Asaas.");
            }
            asaasCustomerId = clienteSoap.id();
            atualizarAsaasCustomerId(cliente.id(), asaasCustomerId);
        }

        ChargeProxySoapClient.CobrancaSoapResponse cobrancaSoap = soapClient.criarCobrancaPix(
                asaasCustomerId,
                request.valor(),
                vencimento.toString(),
                descricao
        );
        if (cobrancaSoap.id() == null || cobrancaSoap.id().isBlank()) {
            throw new RuntimeException("charge-proxy nao retornou o id da cobranca no Asaas.");
        }

        Cobranca registrada;
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                registrada = cobrancaRepository.registrarNoAsaas(
                        connection,
                        pendente.id(),
                        cobrancaSoap.id(),
                        "REGISTERED",
                        cobrancaSoap.pixPayload()
                );
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao atualizar cobranca registrada: " + ex.getMessage(), ex);
        }

        String corpoEmail = montarEmailCriacao(cliente.nome(), registrada, cobrancaSoap.invoiceUrl());
        emailService.enviar(
                cliente.email(),
                "Nova cobranca registrada - #" + registrada.id(),
                corpoEmail
        );

        return registrada;
    }

    public List<Cobranca> listarTodas() {
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                List<Cobranca> lista = cobrancaRepository.listarTodas(connection);
                connection.commit();
                return lista;
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao listar cobrancas: " + ex.getMessage(), ex);
        }
    }

    public Cobranca buscarPorId(Long id) {
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                Cobranca cobranca = cobrancaRepository.buscarPorId(connection, id)
                        .orElseThrow(() -> new NoSuchElementException("Cobranca nao encontrada: id=" + id));
                connection.commit();
                return cobranca;
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao buscar cobranca: " + ex.getMessage(), ex);
        }
    }

    public Cobranca cancelarCobranca(Long id) {
        CobrancaRepository.CobrancaDetalhe detalhe;
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                detalhe = cobrancaRepository.buscarDetalhePorId(connection, id)
                        .orElseThrow(() -> new NoSuchElementException("Cobranca nao encontrada: id=" + id));
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao buscar cobranca para cancelamento: " + ex.getMessage(), ex);
        }

        Cobranca atual = detalhe.cobranca();
        if ("CANCELED".equals(atual.status())) {
            return atual;
        }
        if ("PAID".equals(atual.status())) {
            throw new IllegalStateException("Nao e possivel cancelar uma cobranca ja paga.");
        }

        if (atual.asaasChargeId() != null && !atual.asaasChargeId().isBlank()) {
            ChargeProxySoapClient.CancelamentoSoapResponse resp = soapClient.cancelarCobranca(atual.asaasChargeId());
            if (!resp.cancelado()) {
                throw new RuntimeException("Asaas nao confirmou o cancelamento da cobranca " + atual.asaasChargeId());
            }
        }

        Cobranca cancelada;
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                cancelada = cobrancaRepository.atualizarStatus(connection, id, "CANCELED");
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao marcar cobranca como cancelada: " + ex.getMessage(), ex);
        }

        String corpo = """
                Ola, %s!

                Sua cobranca #%d no valor de R$ %s (vencimento %s) foi cancelada.
                ID no Asaas: %s
                """.formatted(
                detalhe.clienteNome(),
                cancelada.id(),
                cancelada.valor().toPlainString(),
                cancelada.vencimento(),
                cancelada.asaasChargeId() == null ? "-" : cancelada.asaasChargeId()
        );
        emailService.enviar(detalhe.clienteEmail(), "Cobranca cancelada - #" + cancelada.id(), corpo);

        return cancelada;
    }

    public WebhookResult atualizarStatusPorWebhook(String asaasChargeId, String statusRecebido, String event) {
        if (asaasChargeId == null || asaasChargeId.isBlank()) {
            throw new IllegalArgumentException("asaasChargeId e obrigatorio.");
        }
        if (statusRecebido == null || statusRecebido.isBlank()) {
            throw new IllegalArgumentException("status e obrigatorio.");
        }

        String status = statusRecebido.trim().toUpperCase();
        if (!STATUS_VALIDOS.contains(status)) {
            log.warn(
                    "Status {} (event={}) ignorado pois nao consta na constraint CHECK da tabela cobrancas.",
                    status,
                    event
            );
            return new WebhookResult(false, asaasChargeId, status, "Status nao suportado pela constraint do banco.");
        }

        CobrancaRepository.CobrancaDetalhe detalhe;
        Cobranca atualizada;
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                var opt = cobrancaRepository.buscarDetalhePorAsaasChargeId(connection, asaasChargeId);
                if (opt.isEmpty()) {
                    connection.commit();
                    log.warn("Webhook recebido para cobranca inexistente: asaasChargeId={}", asaasChargeId);
                    return new WebhookResult(false, asaasChargeId, status, "Cobranca nao encontrada.");
                }
                detalhe = opt.get();
                if (status.equals(detalhe.cobranca().status())) {
                    connection.commit();
                    return new WebhookResult(true, asaasChargeId, status, "Status ja estava atualizado.");
                }
                atualizada = cobrancaRepository.atualizarStatus(connection, detalhe.cobranca().id(), status);
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao atualizar status via webhook: " + ex.getMessage(), ex);
        }

        if ("PAID".equals(status)) {
            String corpo = """
                    Ola, %s!

                    Confirmamos o pagamento da sua cobranca #%d no valor de R$ %s.
                    ID no Asaas: %s
                    Evento: %s
                    """.formatted(
                    detalhe.clienteNome(),
                    atualizada.id(),
                    atualizada.valor().toPlainString(),
                    asaasChargeId,
                    event == null ? "-" : event
            );
            emailService.enviar(detalhe.clienteEmail(), "Pagamento confirmado - #" + atualizada.id(), corpo);
        } else if ("CANCELED".equals(status)) {
            String corpo = """
                    Ola, %s!

                    Sua cobranca #%d no valor de R$ %s foi atualizada para CANCELED.
                    ID no Asaas: %s
                    Evento: %s
                    """.formatted(
                    detalhe.clienteNome(),
                    atualizada.id(),
                    atualizada.valor().toPlainString(),
                    asaasChargeId,
                    event == null ? "-" : event
            );
            emailService.enviar(detalhe.clienteEmail(), "Cobranca cancelada - #" + atualizada.id(), corpo);
        }

        return new WebhookResult(true, asaasChargeId, status, "Status atualizado com sucesso.");
    }

    private void atualizarAsaasCustomerId(Long clienteId, String asaasCustomerId) {
        try (Connection connection = databaseConnection.getConnection()) {
            try {
                clienteRepository.atualizarAsaasCustomerId(connection, clienteId, asaasCustomerId);
                connection.commit();
            } catch (Exception ex) {
                rollbackSilencioso(connection);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Erro de banco ao salvar asaas_customer_id: " + ex.getMessage(), ex);
        }
    }

    private LocalDate parseVencimento(String vencimento) {
        if (vencimento == null || vencimento.isBlank()) {
            return LocalDate.now().plusDays(3);
        }
        try {
            return LocalDate.parse(vencimento.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("vencimento deve estar no formato yyyy-MM-dd.");
        }
    }

    private String normalizarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }
        String trimmed = descricao.trim();
        if (trimmed.length() > 255) {
            throw new IllegalArgumentException("descricao deve ter no maximo 255 caracteres.");
        }
        return trimmed;
    }

    private String montarEmailCriacao(String nomeCliente, Cobranca cobranca, String invoiceUrl) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ola, ").append(nomeCliente).append("!\n\n");
        sb.append("Sua cobranca #").append(cobranca.id()).append(" foi registrada com sucesso.\n");
        sb.append("Valor: R$ ").append(cobranca.valor().toPlainString()).append("\n");
        sb.append("Vencimento: ").append(cobranca.vencimento()).append("\n");
        if (cobranca.descricao() != null) {
            sb.append("Descricao: ").append(cobranca.descricao()).append("\n");
        }
        sb.append("Status: ").append(cobranca.status()).append("\n");
        sb.append("ID no Asaas: ").append(cobranca.asaasChargeId()).append("\n");
        if (invoiceUrl != null && !invoiceUrl.isBlank()) {
            sb.append("Link da fatura: ").append(invoiceUrl).append("\n");
        }
        if (cobranca.pixPayload() != null && !cobranca.pixPayload().isBlank()) {
            sb.append("\nPix Copia e Cola:\n").append(cobranca.pixPayload()).append("\n");
        }
        return sb.toString();
    }

    private void rollbackSilencioso(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ex) {
            log.warn("Erro ao executar rollback: {}", ex.getMessage());
        }
    }

    public record WebhookResult(boolean atualizado, String asaasChargeId, String status, String mensagem) {
    }
}
