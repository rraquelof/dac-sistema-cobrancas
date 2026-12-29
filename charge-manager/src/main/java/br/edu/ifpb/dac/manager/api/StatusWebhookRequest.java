package br.edu.ifpb.dac.manager.api;

public record StatusWebhookRequest(
        String asaasChargeId,
        String status,
        String event
) {
}
