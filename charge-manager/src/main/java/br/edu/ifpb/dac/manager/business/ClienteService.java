package br.edu.ifpb.dac.manager.business;

import br.edu.ifpb.dac.manager.infra.ClienteRepository;
import br.edu.ifpb.dac.manager.infra.DatabaseConnection;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

@Service
public class ClienteService {

    private final DatabaseConnection databaseConnection;
    private final ClienteRepository clienteRepository;

    public ClienteService(DatabaseConnection databaseConnection, ClienteRepository clienteRepository) {
        this.databaseConnection = databaseConnection;
        this.clienteRepository = clienteRepository;
    }

    public Cliente cadastrar(String nome, String email, String cpf) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("O nome do cliente é obrigatório.");
        }
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new IllegalArgumentException("Informe um e-mail válido.");
        }
        if (cpf == null || cpf.isBlank()) {
            throw new IllegalArgumentException("O CPF do cliente é obrigatório.");
        }

        String cpfLimpo = cpf.replaceAll("\\D", "");
        if (cpfLimpo.length() != 11) {
            throw new IllegalArgumentException("O CPF deve conter 11 dígitos.");
        }

        Connection connection = null;
        try {
            connection = databaseConnection.getConnection();
            Cliente cliente = clienteRepository.salvar(connection, nome.trim(), email.trim(), cpfLimpo);
            connection.commit();
            return cliente;
        } catch (SQLException e) {
            rollbackSilencioso(connection, e);
            if ("23505".equals(e.getSQLState())) {
                throw new IllegalStateException("Já existe um cliente cadastrado com este e-mail ou CPF.", e);
            }
            throw new RuntimeException("Erro ao cadastrar cliente no banco de dados.", e);
        } finally {
            fecharConexao(connection);
        }
    }

    public List<Cliente> listarTodos() {
        Connection connection = null;
        try {
            connection = databaseConnection.getConnection();
            List<Cliente> clientes = clienteRepository.listarTodos(connection);
            connection.commit();
            return clientes;
        } catch (SQLException e) {
            rollbackSilencioso(connection, e);
            throw new RuntimeException("Erro ao listar clientes no banco de dados.", e);
        } finally {
            fecharConexao(connection);
        }
    }

    private void rollbackSilencioso(Connection connection, SQLException causaOriginal) {
        if (connection != null) {
            try {
                connection.rollback();
            } catch (SQLException rollbackEx) {
                causaOriginal.addSuppressed(rollbackEx);
            }
        }
    }

    private void fecharConexao(Connection connection) {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // Evita mascarar a exceção principal ao encerrar a conexão
            }
        }
    }
}