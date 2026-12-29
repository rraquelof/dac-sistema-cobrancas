package br.edu.ifpb.dac.proxy.soap;

import br.edu.ifpb.dac.proxy.business.AsaasService;
import br.edu.ifpb.dac.proxy.infra.AsaasDtos;
import feign.FeignException;
import jakarta.jws.WebService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@WebService(
        serviceName = "ChargeProxyService",
        portName = "ChargeProxyPort",
        targetNamespace = "http://soap.proxy.dac.ifpb.edu.br/",
        endpointInterface = "br.edu.ifpb.dac.proxy.soap.ChargeProxySoapService"
)
public class ChargeProxySoapServiceImpl implements ChargeProxySoapService {

    private final AsaasService asaasService;

    public ChargeProxySoapServiceImpl(AsaasService asaasService) {
        this.asaasService = asaasService;
    }

    @Override
    public SoapClienteResult criarCliente(String nome, String email, String cpf) {
        try {
            AsaasDtos.CustomerResponse res = asaasService.criarCliente(nome, email, cpf);
            return new SoapClienteResult(res.id(), res.name(), res.email(), res.cpfCnpj());
        } catch (FeignException ex) {
            throw erroAsaas(ex);
        }
    }

    @Override
    public SoapCobrancaResult criarCobrancaPix(
            String customerId,
            BigDecimal valor,
            String vencimento,
            String descricao
    ) {
        try {
            AsaasDtos.CobrancaResultado res = asaasService.criarCobrancaPix(
                    customerId,
                    valor,
                    vencimento,
                    descricao
            );
            return new SoapCobrancaResult(
                    res.id(),
                    res.status(),
                    res.value(),
                    res.dueDate(),
                    res.invoiceUrl(),
                    res.pixPayload(),
                    res.pixEncodedImage()
            );
        } catch (FeignException ex) {
            throw erroAsaas(ex);
        }
    }

    @Override
    public SoapCancelamentoResult cancelarCobranca(String paymentId) {
        try {
            AsaasDtos.DeleteResponse res = asaasService.cancelarCobranca(paymentId);
            boolean cancelado = res != null && Boolean.TRUE.equals(res.deleted());
            return new SoapCancelamentoResult(res != null ? res.id() : paymentId, cancelado);
        } catch (FeignException ex) {
            throw erroAsaas(ex);
        }
    }

    private RuntimeException erroAsaas(FeignException ex) {
        int status = ex.status() > 0 ? ex.status() : 502;
        return new RuntimeException("Erro ao comunicar com Asaas (HTTP " + status + "): " + ex.contentUTF8(), ex);
    }
}
