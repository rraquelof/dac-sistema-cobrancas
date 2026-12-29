package br.edu.ifpb.dac.proxy.business;

import br.edu.ifpb.dac.proxy.infra.AsaasClient;
import br.edu.ifpb.dac.proxy.infra.AsaasDtos;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class AsaasService {

    private static final Logger log = LoggerFactory.getLogger(AsaasService.class);

    private final AsaasClient asaasClient;

    public AsaasService(AsaasClient asaasClient) {
        this.asaasClient = asaasClient;
    }

    public AsaasDtos.CustomerResponse criarCliente(String nome, String email, String cpf) {
        String cpfLimpo = cpf == null ? "" : cpf.replaceAll("\\D", "");
        return asaasClient.criarCliente(new AsaasDtos.CustomerRequest(nome, email, cpfLimpo));
    }

    public AsaasDtos.CobrancaResultado criarCobrancaPix(
            String customerId,
            BigDecimal valor,
            String vencimento,
            String descricao
    ) {
        String dueDate = (vencimento == null || vencimento.isBlank())
                ? LocalDate.now().plusDays(3).toString()
                : vencimento;

        AsaasDtos.PaymentResponse payment = asaasClient.criarCobranca(
                new AsaasDtos.PaymentRequest(customerId, "PIX", valor, dueDate, descricao)
        );

        String pixPayload = null;
        String pixEncodedImage = null;
        try {
            AsaasDtos.PixQrCodeResponse qr = asaasClient.buscarPixQrCode(payment.id());
            if (qr != null) {
                pixPayload = qr.payload();
                pixEncodedImage = qr.encodedImage();
            }
        } catch (FeignException ex) {
            log.warn(
                    "Nao foi possivel obter QR Code Pix para paymentId={}: status={}, detalhe={}",
                    payment.id(),
                    ex.status(),
                    ex.contentUTF8()
            );
        }

        return new AsaasDtos.CobrancaResultado(
                payment.id(),
                payment.status(),
                payment.value(),
                payment.dueDate(),
                payment.invoiceUrl(),
                pixPayload,
                pixEncodedImage
        );
    }

    public AsaasDtos.DeleteResponse cancelarCobranca(String paymentId) {
        return asaasClient.cancelarCobranca(paymentId);
    }
}
