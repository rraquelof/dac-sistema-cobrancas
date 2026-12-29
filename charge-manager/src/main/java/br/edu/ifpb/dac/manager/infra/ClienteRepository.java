package br.edu.ifpb.dac.manager.infra;

import br.edu.ifpb.dac.manager.business.Cliente;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class ClienteRepository {

    public Cliente salvar(Connection connection, String nome, String email, String cpf) throws SQLException {
        String sql = """
                INSERT INTO clientes (nome, email, cpf)
                VALUES (?, ?, ?)
                RETURNING id, criado_em
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, nome);
            stmt.setString(2, email);
            stmt.setString(3, cpf);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new Cliente(
                            rs.getLong("id"),
                            nome,
                            email,
                            cpf,
                            null,
                            rs.getTimestamp("criado_em").toLocalDateTime()
                    );
                }
                throw new SQLException("Falha ao recuperar o ID gerado para o cliente.");
            }
        }
    }

    public Optional<Cliente> buscarPorId(Connection connection, Long id) throws SQLException {
        String sql = """
                SELECT id, nome, email, cpf, asaas_customer_id, criado_em
                FROM clientes
                WHERE id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public void atualizarAsaasCustomerId(Connection connection, Long clienteId, String asaasCustomerId) throws SQLException {
        String sql = """
                UPDATE clientes
                SET asaas_customer_id = ?
                WHERE id = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, asaasCustomerId);
            stmt.setLong(2, clienteId);
            int updated = stmt.executeUpdate();
            if (updated == 0) {
                throw new SQLException("Cliente nao encontrado para atualizar asaas_customer_id: id=" + clienteId);
            }
        }
    }

    public List<Cliente> listarTodos(Connection connection) throws SQLException {
        String sql = """
                SELECT id, nome, email, cpf, asaas_customer_id, criado_em
                FROM clientes
                ORDER BY id
                """;

        List<Cliente> clientes = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                clientes.add(mapRow(rs));
            }
        }
        return clientes;
    }

    private Cliente mapRow(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getLong("id"),
                rs.getString("nome"),
                rs.getString("email"),
                rs.getString("cpf"),
                rs.getString("asaas_customer_id"),
                rs.getTimestamp("criado_em").toLocalDateTime()
        );
    }
}
