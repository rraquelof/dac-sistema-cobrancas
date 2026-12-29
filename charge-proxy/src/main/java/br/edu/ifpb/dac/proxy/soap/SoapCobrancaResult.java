package br.edu.ifpb.dac.proxy.soap;

import java.math.BigDecimal;

public class SoapCobrancaResult {

    private String id;
    private String status;
    private BigDecimal valor;
    private String vencimento;
    private String invoiceUrl;
    private String pixPayload;
    private String pixEncodedImage;

    public SoapCobrancaResult() {
    }

    public SoapCobrancaResult(
            String id,
            String status,
            BigDecimal valor,
            String vencimento,
            String invoiceUrl,
            String pixPayload,
            String pixEncodedImage
    ) {
        this.id = id;
        this.status = status;
        this.valor = valor;
        this.vencimento = vencimento;
        this.invoiceUrl = invoiceUrl;
        this.pixPayload = pixPayload;
        this.pixEncodedImage = pixEncodedImage;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public String getVencimento() {
        return vencimento;
    }

    public void setVencimento(String vencimento) {
        this.vencimento = vencimento;
    }

    public String getInvoiceUrl() {
        return invoiceUrl;
    }

    public void setInvoiceUrl(String invoiceUrl) {
        this.invoiceUrl = invoiceUrl;
    }

    public String getPixPayload() {
        return pixPayload;
    }

    public void setPixPayload(String pixPayload) {
        this.pixPayload = pixPayload;
    }

    public String getPixEncodedImage() {
        return pixEncodedImage;
    }

    public void setPixEncodedImage(String pixEncodedImage) {
        this.pixEncodedImage = pixEncodedImage;
    }
}
