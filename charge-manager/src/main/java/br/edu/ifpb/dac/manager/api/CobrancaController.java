package br.edu.ifpb.dac.manager.api;

import br.edu.ifpb.dac.manager.business.Cobranca;
import br.edu.ifpb.dac.manager.business.CobrancaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/cobrancas")
public class CobrancaController {

    private final CobrancaService cobrancaService;

    public CobrancaController(CobrancaService cobrancaService) {
        this.cobrancaService = cobrancaService;
    }

    @PostMapping
    public ResponseEntity<CobrancaResponse> criar(@RequestBody CobrancaRequest request) {
        Cobranca cobranca = cobrancaService.criarCobranca(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(CobrancaResponse.from(cobranca));
    }

    @GetMapping
    public List<CobrancaResponse> listar() {
        return cobrancaService.listarTodas().stream()
                .map(CobrancaResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public CobrancaResponse buscarPorId(@PathVariable("id") Long id) {
        return CobrancaResponse.from(cobrancaService.buscarPorId(id));
    }

    @DeleteMapping("/{id}")
    public CobrancaResponse cancelar(@PathVariable("id") Long id) {
        return CobrancaResponse.from(cobrancaService.cancelarCobranca(id));
    }

    @PostMapping("/status")
    public CobrancaService.WebhookResult atualizarStatus(@RequestBody StatusWebhookRequest request) {
        return cobrancaService.atualizarStatusPorWebhook(
                request.asaasChargeId(),
                request.status(),
                request.event()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErroResponse> handleBadRequest(IllegalArgumentException ex) {
        return erro(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ErroResponse> handleNotFound(NoSuchElementException ex) {
        return erro(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErroResponse> handleConflict(IllegalStateException ex) {
        return erro(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErroResponse> handleRuntime(RuntimeException ex) {
        return erro(HttpStatus.BAD_GATEWAY, ex.getMessage());
    }

    private ResponseEntity<ErroResponse> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(new ErroResponse(mensagem));
    }

    public record ErroResponse(String erro) {
    }
}
