package br.edu.ifpb.dac.manager.api;

import br.edu.ifpb.dac.manager.business.Cobranca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record CobrancaResponse(
        Long id,
        Long clienteId,
        String asaasChargeId,
        BigDecimal valor,
        String descricao,
        LocalDate vencimento,
        String status,
        String pixPayload,
        LocalDateTime criadoEm,
        LocalDateTime atualizadoEm
) {
    public static CobrancaResponse from(Cobranca c) {
        return new CobrancaResponse(
                c.id(),
                c.clienteId(),
                c.asaasChargeId(),
                c.valor(),
                c.descricao(),
                c.vencimento(),
                c.status(),
                c.pixPayload(),
                c.criadoEm(),
                c.atualizadoEm()
        );
    }
}
