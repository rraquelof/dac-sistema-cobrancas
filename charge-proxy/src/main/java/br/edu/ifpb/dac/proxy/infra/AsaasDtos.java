package br.edu.ifpb.dac.proxy.infra;

import java.math.BigDecimal;

public final class AsaasDtos {

    private AsaasDtos() {
    }

    public record CustomerRequest(String name, String email, String cpfCnpj) {
    }

    public record CustomerResponse(String id, String name, String email, String cpfCnpj) {
    }

    public record PaymentRequest(
            String customer,
            String billingType,
            BigDecimal value,
            String dueDate,
            String description
    ) {
    }

    public record PaymentResponse(
            String id,
            String customer,
            String billingType,
            BigDecimal value,
            String dueDate,
            String status,
            String invoiceUrl
    ) {
    }

    public record PixQrCodeResponse(
            Boolean success,
            String encodedImage,
            String payload,
            String expirationDate
    ) {
    }

    public record DeleteResponse(Boolean deleted, String id) {
    }

    public record CobrancaResultado(
            String id,
            String status,
            BigDecimal value,
            String dueDate,
            String invoiceUrl,
            String pixPayload,
            String pixEncodedImage
    ) {
    }

    public record WebhookPayload(String event, WebhookPayment payment) {
    }

    public record WebhookPayment(String id, String status, BigDecimal value, String billingType) {
    }
}
