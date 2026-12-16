package br.com.hubdeservicos.entity.usuario;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "usuario")
public class UsuarioEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "login", nullable = false, length = 50)
    private String login;

    @JsonIgnore
    @Column(name = "senha_hash", nullable = false, columnDefinition = "text")
    private String senhaHash;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private StatusUsuario status;

    @Generated(event = EventType.INSERT)
    @Column(name = "data_criacao", nullable = false, insertable = false, updatable = false)
    private Instant dataCriacao;

    @Column(name = "nome", length = 150)
    private String nome;

    @Column(name = "telefone", length = 16)
    private String telefone;

    @Column(name = "documento_pagador", length = 14)
    private String documentoPagador;

    @Column(name = "valor_hora", precision = 12, scale = 2)
    private BigDecimal valorHora;

    @Column(name = "valor_diaria", precision = 12, scale = 2)
    private BigDecimal valorDiaria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "codigo_municipio_atual")
    private MunicipioEntity municipioAtual;

    @Column(name = "municipio_observado_em")
    private Instant municipioObservadoEm;

    @Column(name = "municipio_manual", nullable = false)
    private boolean municipioManual;

    @Column(name = "localizacao_vaga_latitude", precision = 9, scale = 6)
    private BigDecimal localizacaoVagaLatitude;

    @Column(name = "localizacao_vaga_longitude", precision = 9, scale = 6)
    private BigDecimal localizacaoVagaLongitude;

    @Column(name = "localizacao_vaga_rotulo", length = 200)
    private String localizacaoVagaRotulo;

    @Column(name = "localizacao_vaga_atualizada_em")
    private Instant localizacaoVagaAtualizadaEm;

    @Column(name = "endereco_cobranca_cep", length = 8)
    private String enderecoCobrancaCep;

    @Column(name = "endereco_cobranca_logradouro", length = 100)
    private String enderecoCobrancaLogradouro;

    @Column(name = "endereco_cobranca_numero", length = 20)
    private String enderecoCobrancaNumero;

    @Column(name = "endereco_cobranca_complemento", length = 128)
    private String enderecoCobrancaComplemento;

    @Column(name = "endereco_cobranca_bairro", length = 80)
    private String enderecoCobrancaBairro;

    @Column(name = "endereco_cobranca_cidade", length = 64)
    private String enderecoCobrancaCidade;

    @Column(name = "endereco_cobranca_uf", length = 2)
    private String enderecoCobrancaUf;

    protected UsuarioEntity() {
    }

    public UsuarioEntity(String login, String senhaHash, String email, StatusUsuario status) {
        this.login = Objects.requireNonNull(login, "login");
        this.senhaHash = Objects.requireNonNull(senhaHash, "senhaHash");
        this.email = Objects.requireNonNull(email, "email");
        this.status = Objects.requireNonNull(status, "status");
    }

    public UUID getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public String getEmail() {
        return email;
    }

    public StatusUsuario getStatus() {
        return status;
    }

    public Instant getDataCriacao() {
        return dataCriacao;
    }

    public String getNome() {
        return nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public String getDocumentoPagador() {
        return documentoPagador;
    }

    public void atualizarDocumentoPagador(String documentoPagador) {
        if (documentoPagador != null && !documentoPagador.matches("[0-9]{11}|[0-9]{14}")) {
            throw new IllegalArgumentException("O documento do pagador deve conter 11 ou 14 dígitos.");
        }
        this.documentoPagador = documentoPagador;
    }

    public BigDecimal getValorHora() {
        return valorHora;
    }

    public BigDecimal getValorDiaria() {
        return valorDiaria;
    }

    public MunicipioEntity getMunicipioAtual() {
        return municipioAtual;
    }

    public Instant getMunicipioObservadoEm() {
        return municipioObservadoEm;
    }

    public boolean isMunicipioManual() {
        return municipioManual;
    }

    public BigDecimal getLocalizacaoVagaLatitude() {
        return localizacaoVagaLatitude;
    }

    public BigDecimal getLocalizacaoVagaLongitude() {
        return localizacaoVagaLongitude;
    }

    public String getLocalizacaoVagaRotulo() {
        return localizacaoVagaRotulo;
    }

    public Instant getLocalizacaoVagaAtualizadaEm() {
        return localizacaoVagaAtualizadaEm;
    }

    public String getEnderecoCobrancaCep() {
        return enderecoCobrancaCep;
    }

    public String getEnderecoCobrancaLogradouro() {
        return enderecoCobrancaLogradouro;
    }

    public String getEnderecoCobrancaNumero() {
        return enderecoCobrancaNumero;
    }

    public String getEnderecoCobrancaComplemento() {
        return enderecoCobrancaComplemento;
    }

    public String getEnderecoCobrancaBairro() {
        return enderecoCobrancaBairro;
    }

    public String getEnderecoCobrancaCidade() {
        return enderecoCobrancaCidade;
    }

    public String getEnderecoCobrancaUf() {
        return enderecoCobrancaUf;
    }

    public boolean possuiEnderecoCobranca() {
        return enderecoCobrancaCep != null && enderecoCobrancaLogradouro != null
                && enderecoCobrancaNumero != null && enderecoCobrancaBairro != null
                && enderecoCobrancaCidade != null && enderecoCobrancaUf != null;
    }

    public void atualizarEnderecoCobranca(String cep, String logradouro, String numero, String complemento,
            String bairro, String cidade, String uf) {
        this.enderecoCobrancaCep = cep;
        this.enderecoCobrancaLogradouro = logradouro;
        this.enderecoCobrancaNumero = numero;
        this.enderecoCobrancaComplemento = complemento;
        this.enderecoCobrancaBairro = bairro;
        this.enderecoCobrancaCidade = cidade;
        this.enderecoCobrancaUf = uf;
    }

    public boolean possuiLocalizacaoVaga() {
        return localizacaoVagaRotulo != null;
    }

    public void atualizarLocalizacaoVaga(BigDecimal latitude, BigDecimal longitude, String rotulo,
            Instant atualizadaEm) {
        this.localizacaoVagaLatitude = Objects.requireNonNull(latitude);
        this.localizacaoVagaLongitude = Objects.requireNonNull(longitude);
        this.localizacaoVagaRotulo = Objects.requireNonNull(rotulo);
        this.localizacaoVagaAtualizadaEm = Objects.requireNonNull(atualizadaEm);
    }

    public void atualizarRemuneracao(BigDecimal hora, BigDecimal diaria) {
        this.valorHora = hora;
        this.valorDiaria = diaria;
    }

    public void atualizarMunicipio(MunicipioEntity municipio, Instant observadoEm, boolean manual) {
        this.municipioAtual = Objects.requireNonNull(municipio);
        this.municipioObservadoEm = Objects.requireNonNull(observadoEm);
        this.municipioManual = manual;
    }

    public void atualizarNome(String nome) {
        String valor = nome == null ? "" : nome.strip();
        this.nome = valor.isEmpty() ? null : valor;
    }

    public void atualizarTelefone(String telefone) {
        if (!Objects.equals(this.telefone, telefone)) {
            this.telefone = telefone;
        }
    }

    public void atualizar(String login, String email, StatusUsuario status) {
        this.login = Objects.requireNonNull(login);
        this.email = Objects.requireNonNull(email);
        this.status = Objects.requireNonNull(status);
    }

    public void alterarSenhaHash(String senhaHash) {
        this.senhaHash = Objects.requireNonNull(senhaHash);
    }
}
