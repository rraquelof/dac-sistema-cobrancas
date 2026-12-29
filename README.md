# DAC - Sistema de Cobranças

Sistema distribuído em 3 camadas para cadastro de clientes, geração de cobranças Pix integradas ao **Asaas Sandbox**, atualização de status via **Webhook** e notificações por e-mail via **Mailtrap (SMTP)**, orquestrado com **Docker Swarm**.

**Fluxo principal:**
`Cliente REST` → `charge-manager (:8080)` → `SOAP (:8082)` → `charge-proxy (:8081)` → `Asaas Sandbox` → `Webhook` → `charge-manager` → `Mailtrap SMTP`

## Serviços da stack

| Serviço | Tecnologia | Portas | Função |
| :--- | :--- | :--- | :--- |
| **`postgres`** | PostgreSQL 16 | Interna (`5432`) | Armazena `clientes` e `cobrancas` (com volume persistente `pgdata`) |
| **`charge-proxy`** | Spring Boot 3.2.5, OpenFeign, JAX-WS (SOAP) | `8081` (REST/Webhook) e `8082` (SOAP/WSDL) | Integra com o Asaas Sandbox e repassa webhooks para o `charge-manager` |
| **`charge-manager`** | Spring Boot 3.2.5, JDBC puro, JavaMailSender | `8080` (REST) | Regras de negócio, persistência JDBC, cliente SOAP e envio de e-mails |

## Pré-requisitos

* **Docker Desktop** aberto e funcionando.
* **Chave de API do Asaas Sandbox** (e uma chave Pix cadastrada na conta Sandbox para que o código Pix Copia e Cola venha preenchido).
* **Credenciais SMTP do Mailtrap Sandbox** (`Username` e `Password` da sua Inbox em *Email Testing → SMTP Settings*).

---

## 1. Como subir o projeto (PowerShell)

Abra o PowerShell na raiz da pasta `dac-sistema-cobrancas` e execute:

### Inicializar o Docker Swarm (apenas se ainda não estiver ativo)

```powershell
docker swarm init
```

### Gerar as imagens Docker

```powershell
docker build -t dac-postgres:1.0 ./database
docker build -t dac-charge-proxy:1.0 ./charge-proxy
docker build -t dac-charge-manager:1.0 ./charge-manager
```

### Definir variáveis de ambiente e subir a stack

Substitua os valores pelos seus. **Mantenha aspas simples (`'...'`)** na chave do Asaas e na senha do Mailtrap para o PowerShell não interpretar caracteres especiais como `$`.

```powershell
$env:DB_PASSWORD="sua_senha_do_banco"
$env:ASAAS_API_KEY='SUA_CHAVE_ASAAS_SANDBOX'
$env:MAILTRAP_USERNAME="SEU_USERNAME_MAILTRAP"
$env:MAILTRAP_PASSWORD='SUA_PASSWORD_MAILTRAP'

docker stack deploy --resolve-image=never -c stack.yml dac
```

### Confirmar que os 3 serviços estão no ar

```powershell
Start-Sleep -Seconds 20
docker stack services dac
```

Todos devem aparecer com **`1/1`** na coluna `REPLICAS`.

---

## 2. Testar o sistema ponta a ponta (copiar e colar)

### 2.1. Conferir se os serviços e o WSDL respondem

```powershell
Invoke-RestMethod http://localhost:8080/health
Invoke-RestMethod http://localhost:8081/health
(Invoke-WebRequest -Uri "http://localhost:8082/ws/charge-proxy?wsdl" -UseBasicParsing).StatusCode
```

O último comando deve retornar `200`. Você também pode abrir `http://localhost:8082/ws/charge-proxy?wsdl` no navegador para ver o contrato SOAP.

### 2.2. Cadastrar cliente, gerar cobrança, pagar via webhook e cancelar

> Substitua `CPF_VALIDO_DE_TESTE` por um CPF com dígitos verificadores válidos (o Asaas rejeita sequências inválidas como `12345678901`). Se rodar o teste mais de uma vez, altere `email` e `cpf`, pois ambos são únicos no banco.

```powershell
# 1. Cadastrar cliente no PostgreSQL
$clienteBody = @{
    nome  = "Cliente Teste"
    email = "cliente.teste@example.com"
    cpf   = "CPF_VALIDO_DE_TESTE"
} | ConvertTo-Json

$cli = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/clientes" -ContentType "application/json" -Body $clienteBody
$cli

# 2. Criar cobranca (PENDING -> SOAP -> Asaas -> REGISTERED -> E-mail Mailtrap)
$cobBody = @{
    clienteId  = $cli.id
    valor      = 75.50
    vencimento = "2027-01-20"
    descricao  = "Mensalidade Teste"
} | ConvertTo-Json

$cob = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/cobrancas" -ContentType "application/json" -Body $cobBody
$cob

# 3. Simular webhook de pagamento (Proxy :8081 -> Manager :8080 -> PAID -> E-mail Mailtrap)
$evento = @{
    event   = "PAYMENT_RECEIVED"
    payment = @{ id = $cob.asaasChargeId; status = "RECEIVED"; value = 75.50; billingType = "PIX" }
} | ConvertTo-Json -Depth 3

Invoke-RestMethod -Method Post -Uri "http://localhost:8081/webhooks/asaas" -ContentType "application/json" -Body $evento

# 4. Confirmar status PAID no PostgreSQL
Invoke-RestMethod "http://localhost:8080/cobrancas/$($cob.id)"

# 5. Criar segunda cobranca e cancelar (CANCELED no Asaas + banco + E-mail Mailtrap)
$cob2 = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/cobrancas" -ContentType "application/json" -Body $cobBody
Invoke-RestMethod -Method Delete -Uri "http://localhost:8080/cobrancas/$($cob2.id)"
```

### Resultado esperado

* Passo 2: `status : REGISTERED` com `asaasChargeId` (`pay_...`) e `pixPayload` preenchido.
* Passo 3: `recebido : True`, `statusMapeado : PAID` e **`notificouManager : True`**.
* Passo 4: `status : PAID`.
* Passo 5: `status : CANCELED`.
* **Mailtrap:** 4 e-mails na sua Sandbox Inbox (criação da 1ª cobrança, confirmação de pagamento, criação da 2ª cobrança e cancelamento).

---

## Endpoints principais

| Serviço | Método / Protocolo | Endpoint | Descrição |
| :--- | :--- | :--- | :--- |
| `charge-manager` | `GET` | `http://localhost:8080/health` | Status do serviço |
| `charge-manager` | `POST` | `http://localhost:8080/clientes` | Cadastra cliente no PostgreSQL |
| `charge-manager` | `GET` | `http://localhost:8080/clientes` | Lista clientes cadastrados |
| `charge-manager` | `POST` | `http://localhost:8080/cobrancas` | Cria cobrança Pix via SOAP no Asaas e envia e-mail |
| `charge-manager` | `GET` | `http://localhost:8080/cobrancas` | Lista todas as cobranças |
| `charge-manager` | `GET` | `http://localhost:8080/cobrancas/{id}` | Busca uma cobrança por ID |
| `charge-manager` | `DELETE` | `http://localhost:8080/cobrancas/{id}` | Cancela cobrança no Asaas, atualiza status e envia e-mail |
| `charge-manager` | `POST` | `http://localhost:8080/cobrancas/status` | Recebe atualizações de status repassadas pelo webhook |
| `charge-proxy` | `GET` | `http://localhost:8081/health` | Status do proxy |
| `charge-proxy` | `POST` | `http://localhost:8081/asaas/clientes` | Cria cliente diretamente no Asaas Sandbox |
| `charge-proxy` | `POST` | `http://localhost:8081/asaas/cobrancas` | Cria cobrança Pix diretamente no Asaas Sandbox |
| `charge-proxy` | `POST` | `http://localhost:8081/webhooks/asaas` | Recebe webhook do Asaas e repassa ao `charge-manager` |
| `charge-proxy` | `SOAP` | `http://localhost:8082/ws/charge-proxy?wsdl` | Operações `criarCliente`, `criarCobrancaPix` e `cancelarCobranca` |

---

## Comandos úteis

**Ver logs dos serviços:**

```powershell
docker service logs --tail 40 dac_charge-manager
docker service logs --tail 40 dac_charge-proxy
```

**Listar clientes e cobranças salvos:**

```powershell
Invoke-RestMethod http://localhost:8080/clientes
Invoke-RestMethod http://localhost:8080/cobrancas
```

**Remover a stack quando terminar:**

```powershell
docker stack rm dac
```

*(O volume `pgdata` preserva os dados do PostgreSQL mesmo após remover a stack.)*

---

## Estrutura de pastas

* `database/` — Dockerfile e `schema.sql` (`clientes` e `cobrancas`).
* `charge-proxy/` — Camadas `api`, `business`, `infra` (OpenFeign/Asaas) e `soap` (JAX-WS).
* `charge-manager/` — Camadas `api` (REST), `business` (regras de negócio) e `infra` (JDBC, cliente SOAP e Mailtrap SMTP).
* `stack.yml` — Definição dos serviços, rede overlay `dac-net` e volume `pgdata` no Docker Swarm.

## Segurança

Nunca adicione senhas ou chaves reais no código, no `stack.yml` ou em commits. Todas as credenciais (`DB_PASSWORD`, `ASAAS_API_KEY`, `MAILTRAP_USERNAME`, `MAILTRAP_PASSWORD`) são passadas apenas via variáveis de ambiente na hora do deploy.