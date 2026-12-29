package br.edu.ifpb.dac.manager.business;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record Cobranca(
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
}
