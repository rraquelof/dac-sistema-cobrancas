package br.edu.ifpb.dac.proxy.api;

import br.edu.ifpb.dac.proxy.infra.AsaasDtos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    @PostMapping("/asaas")
    public WebhookAck receberEventoAsaas(@RequestBody AsaasDtos.WebhookPayload payload) {
        String event = payload.event() == null ? "UNKNOWN" : payload.event();
        String paymentId = payload.payment() == null ? null : payload.payment().id();
        String statusMapeado = mapearStatus(event);

        log.info("Webhook Asaas recebido: event={}, paymentId={}, statusMapeado={}", event, paymentId, statusMapeado);
        return new WebhookAck(true, event, paymentId, statusMapeado);
    }

    private String mapearStatus(String event) {
        return switch (event) {
            case "PAYMENT_RECEIVED", "PAYMENT_CONFIRMED" -> "PAID";
            case "PAYMENT_DELETED", "PAYMENT_REFUNDED" -> "CANCELED";
            case "PAYMENT_OVERDUE" -> "OVERDUE";
            default -> "IGNORED";
        };
    }

    public record WebhookAck(boolean recebido, String event, String paymentId, String statusMapeado) {
    }
}
