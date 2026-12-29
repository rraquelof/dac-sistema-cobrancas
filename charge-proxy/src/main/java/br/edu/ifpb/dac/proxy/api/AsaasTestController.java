package br.edu.ifpb.dac.proxy.api;

import br.edu.ifpb.dac.proxy.business.AsaasService;
import br.edu.ifpb.dac.proxy.infra.AsaasDtos;
import feign.FeignException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/asaas")
public class AsaasTestController {

    private final AsaasService asaasService;

    public AsaasTestController(AsaasService asaasService) {
        this.asaasService = asaasService;
    }

    @PostMapping("/clientes")
    public AsaasDtos.CustomerResponse criarCliente(@RequestBody NovoClienteRequest request) {
        return asaasService.criarCliente(request.nome(), request.email(), request.cpf());
    }

    @PostMapping("/cobrancas")
    public AsaasDtos.CobrancaResultado criarCobranca(@RequestBody NovaCobrancaRequest request) {
        return asaasService.criarCobrancaPix(
                request.customerId(),
                request.valor(),
                request.vencimento(),
                request.descricao()
        );
    }

    @DeleteMapping("/cobrancas/{id}")
    public AsaasDtos.DeleteResponse cancelarCobranca(@PathVariable("id") String id) {
        return asaasService.cancelarCobranca(id);
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErroAsaas> handleFeignError(FeignException ex) {
        int status = ex.status() > 0 ? ex.status() : 502;
        return ResponseEntity.status(status).body(new ErroAsaas(status, ex.contentUTF8()));
    }

    public record NovoClienteRequest(String nome, String email, String cpf) {
    }

    public record NovaCobrancaRequest(String customerId, BigDecimal valor, String vencimento, String descricao) {
    }

    public record ErroAsaas(int status, String detalhe) {
    }
}
