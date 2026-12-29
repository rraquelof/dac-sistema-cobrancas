package br.edu.ifpb.dac.proxy.api;

import br.edu.ifpb.dac.proxy.infra.AsaasDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final String chargeManagerUrl;
    private final RestTemplate restTemplate;

    public WebhookController(@Value("${charge-manager.url}") String chargeManagerUrl) {
        this.chargeManagerUrl = chargeManagerUrl;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    @PostMapping("/asaas")
    public WebhookAck receberEventoAsaas(@RequestBody AsaasDtos.WebhookPayload payload) {
        String event = payload.event() == null ? "UNKNOWN" : payload.event();
        String paymentId = payload.payment() == null ? null : payload.payment().id();
        String statusMapeado = mapearStatus(event);

        log.info("Webhook Asaas recebido: event={}, paymentId={}, statusMapeado={}", event, paymentId, statusMapeado);

        boolean notificouManager = false;
        if (paymentId != null && !paymentId.isBlank() && !"IGNORED".equals(statusMapeado)) {
            notificouManager = notificarChargeManager(paymentId, statusMapeado, event);
        }

        return new WebhookAck(true, event, paymentId, statusMapeado, notificouManager);
    }

    private boolean notificarChargeManager(String paymentId, String statusMapeado, String event) {
        String url = chargeManagerUrl + "/cobrancas/status";
        try {
            restTemplate.postForEntity(
                    url,
                    new ManagerStatusRequest(paymentId, statusMapeado, event),
                    Void.class
            );
            log.info("Status repassado ao charge-manager: paymentId={}, status={}", paymentId, statusMapeado);
            return true;
        } catch (Exception ex) {
            log.warn(
                    "Nao foi possivel notificar charge-manager em {} (paymentId={}, status={}): {}",
                    url,
                    paymentId,
                    statusMapeado,
                    ex.getMessage()
            );
            return false;
        }
    }

    private String mapearStatus(String event) {
        return switch (event) {
            case "PAYMENT_RECEIVED", "PAYMENT_CONFIRMED" -> "PAID";
            case "PAYMENT_DELETED", "PAYMENT_REFUNDED" -> "CANCELED";
            case "PAYMENT_OVERDUE" -> "OVERDUE";
            default -> "IGNORED";
        };
    }

    public record ManagerStatusRequest(String asaasChargeId, String status, String event) {
    }

    public record WebhookAck(
            boolean recebido,
            String event,
            String paymentId,
            String statusMapeado,
            boolean notificouManager
    ) {
    }
}
