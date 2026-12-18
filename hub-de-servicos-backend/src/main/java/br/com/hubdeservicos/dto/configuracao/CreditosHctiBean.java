package br.com.hubdeservicos.dto.configuracao;

import java.time.Instant;

public class CreditosHctiBean {
    private Instant inicio;
    private Instant fim;
    private Long consumidos;
    private Integer cota;
    private Long disponiveis;

    public Instant getInicio() {
        return inicio;
    }

    public void setInicio(Instant inicio) {
        this.inicio = inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public void setFim(Instant fim) {
        this.fim = fim;
    }

    public Long getConsumidos() {
        return consumidos;
    }

    public void setConsumidos(Long consumidos) {
        this.consumidos = consumidos;
    }

    public Integer getCota() {
        return cota;
    }

    public void setCota(Integer cota) {
        this.cota = cota;
    }

    public Long getDisponiveis() {
        return disponiveis;
    }

    public void setDisponiveis(Long disponiveis) {
        this.disponiveis = disponiveis;
    }
}
