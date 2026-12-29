package br.edu.ifpb.dac.manager.infra;

import br.edu.ifpb.dac.manager.business.Cobranca;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class CobrancaRepository {

    public Optional<ClienteInfo> buscarClienteInfo(Connection connection, Long clienteId) throws SQLException {
        String sql = """
                SELECT id, nome, email, cpf, asaas_customer_id
                FROM clientes
                WHERE id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, clienteId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new ClienteInfo(
                            rs.getLong("id"),
                            rs.getString("nome"),
                            rs.getString("email"),
                            rs.getString("cpf"),
                            rs.getString("asaas_customer_id")
                    ));
                }
                return Optional.empty();
            }
        }
    }

    public Cobranca salvarPendente(
            Connection connection,
            Long clienteId,
            BigDecimal valor,
            String descricao,
            LocalDate vencimento
    ) throws SQLException {
        String sql = """
                INSERT INTO cobrancas (cliente_id, valor, descricao, vencimento, status)
                VALUES (?, ?, ?, ?, 'PENDING')
                RETURNING id, cliente_id, asaas_charge_id, valor, descricao, vencimento, status, pix_payload, criado_em, atualizado_em
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, clienteId);
            stmt.setBigDecimal(2, valor);
            stmt.setString(3, descricao);
            stmt.setDate(4, Date.valueOf(vencimento));

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapCobranca(rs);
                }
                throw new SQLException("Falha ao recuperar a cobranca inserida.");
            }
        }
    }

    public Cobranca registrarNoAsaas(
            Connection connection,
            Long id,
            String asaasChargeId,
            String status,
            String pixPayload
    ) throws SQLException {
        String sql = """
                UPDATE cobrancas
                SET asaas_charge_id = ?,
                    status = ?,
                    pix_payload = ?,
                    atualizado_em = CURRENT_TIMESTAMP
                WHERE id = ?
                RETURNING id, cliente_id, asaas_charge_id, valor, descricao, vencimento, status, pix_payload, criado_em, atualizado_em
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, asaasChargeId);
            stmt.setString(2, status);
            stmt.setString(3, pixPayload);
            stmt.setLong(4, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapCobranca(rs);
                }
                throw new SQLException("Cobranca nao encontrada ao registrar retorno do Asaas: id=" + id);
            }
        }
    }

    public Cobranca atualizarStatus(Connection connection, Long id, String status) throws SQLException {
        String sql = """
                UPDATE cobrancas
                SET status = ?,
                    atualizado_em = CURRENT_TIMESTAMP
                WHERE id = ?
                RETURNING id, cliente_id, asaas_charge_id, valor, descricao, vencimento, status, pix_payload, criado_em, atualizado_em
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, status);
            stmt.setLong(2, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapCobranca(rs);
                }
                throw new SQLException("Cobranca nao encontrada ao atualizar status: id=" + id);
            }
        }
    }

    public Optional<Cobranca> buscarPorId(Connection connection, Long id) throws SQLException {
        String sql = """
                SELECT id, cliente_id, asaas_charge_id, valor, descricao, vencimento, status, pix_payload, criado_em, atualizado_em
                FROM cobrancas
                WHERE id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapCobranca(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<CobrancaDetalhe> buscarDetalhePorId(Connection connection, Long id) throws SQLException {
        String sql = """
                SELECT c.id, c.cliente_id, c.asaas_charge_id, c.valor, c.descricao,
                       c.vencimento, c.status, c.pix_payload, c.criado_em, c.atualizado_em,
                       cl.nome AS cliente_nome, cl.email AS cliente_email
                FROM cobrancas c
                JOIN clientes cl ON cl.id = c.cliente_id
                WHERE c.id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new CobrancaDetalhe(
                            mapCobranca(rs),
                            rs.getString("cliente_nome"),
                            rs.getString("cliente_email")
                    ));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<CobrancaDetalhe> buscarDetalhePorAsaasChargeId(
            Connection connection,
            String asaasChargeId
    ) throws SQLException {
        String sql = """
                SELECT c.id, c.cliente_id, c.asaas_charge_id, c.valor, c.descricao,
                       c.vencimento, c.status, c.pix_payload, c.criado_em, c.atualizado_em,
                       cl.nome AS cliente_nome, cl.email AS cliente_email
                FROM cobrancas c
                JOIN clientes cl ON cl.id = c.cliente_id
                WHERE c.asaas_charge_id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, asaasChargeId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new CobrancaDetalhe(
                            mapCobranca(rs),
                            rs.getString("cliente_nome"),
                            rs.getString("cliente_email")
                    ));
                }
                return Optional.empty();
            }
        }
    }

    public List<Cobranca> listarTodas(Connection connection) throws SQLException {
        String sql = """
                SELECT id, cliente_id, asaas_charge_id, valor, descricao, vencimento, status, pix_payload, criado_em, atualizado_em
                FROM cobrancas
                ORDER BY id
                """;

        List<Cobranca> cobrancas = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                cobrancas.add(mapCobranca(rs));
            }
        }
        return cobrancas;
    }

    private Cobranca mapCobranca(ResultSet rs) throws SQLException {
        return new Cobranca(
                rs.getLong("id"),
                rs.getLong("cliente_id"),
                rs.getString("asaas_charge_id"),
                rs.getBigDecimal("valor"),
                rs.getString("descricao"),
                rs.getDate("vencimento").toLocalDate(),
                rs.getString("status"),
                rs.getString("pix_payload"),
                rs.getTimestamp("criado_em").toLocalDateTime(),
                rs.getTimestamp("atualizado_em").toLocalDateTime()
        );
    }

    public record ClienteInfo(Long id, String nome, String email, String cpf, String asaasCustomerId) {
    }

    public record CobrancaDetalhe(Cobranca cobranca, String clienteNome, String clienteEmail) {
    }
}
