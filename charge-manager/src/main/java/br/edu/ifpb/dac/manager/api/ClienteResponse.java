package br.edu.ifpb.dac.manager.api;

import br.edu.ifpb.dac.manager.business.Cliente;

import java.time.LocalDateTime;

public record ClienteResponse(
        Long id,
        String nome,
        String email,
        String cpf,
        LocalDateTime criadoEm
) {
    public static ClienteResponse from(Cliente cliente) {
        return new ClienteResponse(
                cliente.id(),
                cliente.nome(),
                cliente.email(),
                cliente.cpf(),
                cliente.criadoEm()
        );
    }
}