package br.edu.ifpb.dac.manager.api;

import java.math.BigDecimal;

public record CobrancaRequest(
        Long clienteId,
        BigDecimal valor,
        String vencimento,
        String descricao
) {
}
