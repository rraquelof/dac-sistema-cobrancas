package br.edu.ifpb.dac.proxy.soap;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebService;

import java.math.BigDecimal;

@WebService(
        name = "ChargeProxyPortType",
        targetNamespace = "http://soap.proxy.dac.ifpb.edu.br/"
)
public interface ChargeProxySoapService {

    @WebMethod
    SoapClienteResult criarCliente(
            @WebParam(name = "nome") String nome,
            @WebParam(name = "email") String email,
            @WebParam(name = "cpf") String cpf
    );

    @WebMethod
    SoapCobrancaResult criarCobrancaPix(
            @WebParam(name = "customerId") String customerId,
            @WebParam(name = "valor") BigDecimal valor,
            @WebParam(name = "vencimento") String vencimento,
            @WebParam(name = "descricao") String descricao
    );

    @WebMethod
    SoapCancelamentoResult cancelarCobranca(
            @WebParam(name = "paymentId") String paymentId
    );
}
