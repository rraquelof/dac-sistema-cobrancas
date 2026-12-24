package br.edu.ifpb.dac.manager.business;

import java.time.LocalDateTime;

public record Cliente(
        Long id,
        String nome,
        String email,
        String cpf,
        String asaasCustomerId,
        LocalDateTime criadoEm
) {
}