package br.edu.ifpb.dac.proxy.infra;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "asaasClient",
        url = "${asaas.base-url}",
        configuration = AsaasFeignConfig.class
)
public interface AsaasClient {

    @PostMapping("/customers")
    AsaasDtos.CustomerResponse criarCliente(@RequestBody AsaasDtos.CustomerRequest request);

    @PostMapping("/payments")
    AsaasDtos.PaymentResponse criarCobranca(@RequestBody AsaasDtos.PaymentRequest request);

    @GetMapping("/payments/{id}/pixQrCode")
    AsaasDtos.PixQrCodeResponse buscarPixQrCode(@PathVariable("id") String paymentId);

    @DeleteMapping("/payments/{id}")
    AsaasDtos.DeleteResponse cancelarCobranca(@PathVariable("id") String paymentId);
}
