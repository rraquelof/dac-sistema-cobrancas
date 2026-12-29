package br.edu.ifpb.dac.proxy.soap;

public class SoapCancelamentoResult {

    private String id;
    private boolean cancelado;

    public SoapCancelamentoResult() {
    }

    public SoapCancelamentoResult(String id, boolean cancelado) {
        this.id = id;
        this.cancelado = cancelado;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isCancelado() {
        return cancelado;
    }

    public void setCancelado(boolean cancelado) {
        this.cancelado = cancelado;
    }
}
