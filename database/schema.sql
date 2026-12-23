CREATE TABLE IF NOT EXISTS clientes (
                                        id BIGSERIAL PRIMARY KEY,
                                        nome VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    cpf VARCHAR(14) NOT NULL UNIQUE,
    asaas_customer_id VARCHAR(100) UNIQUE,
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

CREATE TABLE IF NOT EXISTS cobrancas (
                                         id BIGSERIAL PRIMARY KEY,
                                         cliente_id BIGINT NOT NULL REFERENCES clientes(id),
    asaas_charge_id VARCHAR(100) UNIQUE,
    valor NUMERIC(10, 2) NOT NULL CHECK (valor > 0),
    descricao VARCHAR(255),
    vencimento DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'REGISTERED', 'CANCELED', 'PAID')),
    pix_payload TEXT,
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
    );

CREATE INDEX IF NOT EXISTS idx_cobrancas_cliente_id ON cobrancas(cliente_id);
CREATE INDEX IF NOT EXISTS idx_cobrancas_asaas_charge_id ON cobrancas(asaas_charge_id);
CREATE INDEX IF NOT EXISTS idx_cobrancas_status ON cobrancas(status);