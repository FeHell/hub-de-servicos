package br.com.hubdeservicos.dto.app;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

import br.com.hubdeservicos.entity.usuario.MunicipioEntity;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ContratosPerfilApp {
    private ContratosPerfilApp() {
    }

    @Schema(name = "EnderecoCobrancaCadastro")
    public static final class EnderecoCobrancaCadastroBean {
        @Pattern(regexp = "(?:[0-9]{5}-?[0-9]{3})?")
        private String cep;

        @Size(max = 100)
        private String logradouro;

        @Size(max = 20)
        private String numero;

        @Size(max = 128)
        private String complemento;

        @Size(max = 80)
        private String bairro;

        @Size(max = 64)
        private String cidade;

        @Pattern(regexp = "(?:[A-Za-z]{2})?")
        private String uf;

        public EnderecoCobrancaCadastroBean() {
        }

        public String getCep() { return cep; }
        public void setCep(String cep) { this.cep = cep; }
        public String getLogradouro() { return logradouro; }
        public void setLogradouro(String logradouro) { this.logradouro = logradouro; }
        public String getNumero() { return numero; }
        public void setNumero(String numero) { this.numero = numero; }
        public String getComplemento() { return complemento; }
        public void setComplemento(String complemento) { this.complemento = complemento; }
        public String getBairro() { return bairro; }
        public void setBairro(String bairro) { this.bairro = bairro; }
        public String getCidade() { return cidade; }
        public void setCidade(String cidade) { this.cidade = cidade; }
        public String getUf() { return uf; }
        public void setUf(String uf) { this.uf = uf; }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) return true;
            if (!(objeto instanceof EnderecoCobrancaCadastroBean outro)) return false;
            return Objects.equals(cep, outro.cep) && Objects.equals(logradouro, outro.logradouro)
                    && Objects.equals(numero, outro.numero) && Objects.equals(complemento, outro.complemento)
                    && Objects.equals(bairro, outro.bairro) && Objects.equals(cidade, outro.cidade)
                    && Objects.equals(uf, outro.uf);
        }

        @Override
        public int hashCode() {
            return Objects.hash(cep, logradouro, numero, complemento, bairro, cidade, uf);
        }

        public static EnderecoCobrancaCadastroBean de(UsuarioEntity usuario) {
            if (!usuario.possuiEnderecoCobranca()) return null;
            var endereco = new EnderecoCobrancaCadastroBean();
            endereco.setCep(usuario.getEnderecoCobrancaCep());
            endereco.setLogradouro(usuario.getEnderecoCobrancaLogradouro());
            endereco.setNumero(usuario.getEnderecoCobrancaNumero());
            endereco.setComplemento(usuario.getEnderecoCobrancaComplemento());
            endereco.setBairro(usuario.getEnderecoCobrancaBairro());
            endereco.setCidade(usuario.getEnderecoCobrancaCidade());
            endereco.setUf(usuario.getEnderecoCobrancaUf());
            return endereco;
        }
    }

    @Schema(name = "AtualizarCadastro")
    public static final class AtualizarCadastroBean {
        @Size(max = 150)
        private String nome;

        @Size(max = 32)
        private String telefone;

        @Size(max = 14)
        @Pattern(regexp = "(?:[0-9]{11}|[0-9]{14})?")
        private String documentoPagador;

        @Valid
        private RemuneracaoBean remuneracao;

        @Valid
        private EnderecoCobrancaCadastroBean enderecoCobranca;

        public AtualizarCadastroBean() {
        }

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public String getTelefone() {
            return telefone;
        }

        public void setTelefone(String telefone) {
            this.telefone = telefone;
        }

        public String getDocumentoPagador() {
            return documentoPagador;
        }

        public void setDocumentoPagador(String documentoPagador) {
            this.documentoPagador = documentoPagador;
        }

        public RemuneracaoBean getRemuneracao() {
            return remuneracao;
        }

        public void setRemuneracao(RemuneracaoBean remuneracao) {
            this.remuneracao = remuneracao;
        }

        public EnderecoCobrancaCadastroBean getEnderecoCobranca() {
            return enderecoCobranca;
        }

        public void setEnderecoCobranca(EnderecoCobrancaCadastroBean enderecoCobranca) {
            this.enderecoCobranca = enderecoCobranca;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof AtualizarCadastroBean outro)) {
                return false;
            }
            return Objects.equals(nome, outro.nome) && Objects.equals(telefone, outro.telefone)
                    && Objects.equals(documentoPagador, outro.documentoPagador)
                    && Objects.equals(remuneracao, outro.remuneracao)
                    && Objects.equals(enderecoCobranca, outro.enderecoCobranca);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(nome);
            resultado = 31 * resultado + Objects.hashCode(telefone);
            resultado = 31 * resultado + Objects.hashCode(documentoPagador);
            resultado = 31 * resultado + Objects.hashCode(remuneracao);
            resultado = 31 * resultado + Objects.hashCode(enderecoCobranca);
            return resultado;
        }

        @Override
        public String toString() {
            return "AtualizarCadastro[" + "nome=" + nome + ", telefone=" + telefone + ", remuneracao=" + remuneracao
                    + ", documentoPagador=" + (documentoPagador == null ? "ausente" : "[REDACTED]")
                    + ", enderecoCobranca=" + (enderecoCobranca == null ? "ausente" : "informado") + "]";
        }
    }

    @Schema(name = "Remuneracao")
    public static final class RemuneracaoBean {
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        private BigDecimal valorHora;

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        private BigDecimal valorDiaria;

        public RemuneracaoBean() {
        }

        public BigDecimal getValorHora() {
            return valorHora;
        }

        public void setValorHora(BigDecimal valorHora) {
            this.valorHora = valorHora;
        }

        public BigDecimal getValorDiaria() {
            return valorDiaria;
        }

        public void setValorDiaria(BigDecimal valorDiaria) {
            this.valorDiaria = valorDiaria;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof RemuneracaoBean outro)) {
                return false;
            }
            return Objects.equals(valorHora, outro.valorHora) && Objects.equals(valorDiaria, outro.valorDiaria);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(valorHora);
            resultado = 31 * resultado + Objects.hashCode(valorDiaria);
            return resultado;
        }

        @Override
        public String toString() {
            return "Remuneracao[" + "valorHora=" + valorHora + ", valorDiaria=" + valorDiaria + "]";
        }
    }

    @Schema(name = "SelecionarPapel")
    public static final class SelecionarPapelBean {
        @NotNull
        private Boolean selecionado;

        public SelecionarPapelBean() {
        }

        public Boolean getSelecionado() {
            return selecionado;
        }

        public void setSelecionado(Boolean selecionado) {
            this.selecionado = selecionado;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof SelecionarPapelBean outro)) {
                return false;
            }
            return Objects.equals(selecionado, outro.selecionado);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(selecionado);
            return resultado;
        }

        @Override
        public String toString() {
            return "SelecionarPapel[" + "selecionado=" + selecionado + "]";
        }
    }

    @Schema(name = "IdentificarMunicipio")
    public static final class IdentificarMunicipioBean {
        @NotBlank
        @Size(max = 120)
        private String cidade;

        @NotBlank
        @Size(max = 40)
        private String estado;

        private boolean confirmada;

        public IdentificarMunicipioBean() {
        }

        public String getCidade() {
            return cidade;
        }

        public void setCidade(String cidade) {
            this.cidade = cidade;
        }

        public String getEstado() {
            return estado;
        }

        public void setEstado(String estado) {
            this.estado = estado;
        }

        public boolean getConfirmada() {
            return confirmada;
        }

        public void setConfirmada(boolean confirmada) {
            this.confirmada = confirmada;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof IdentificarMunicipioBean outro)) {
                return false;
            }
            return Objects.equals(cidade, outro.cidade) && Objects.equals(estado, outro.estado)
                    && Objects.equals(confirmada, outro.confirmada);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(cidade);
            resultado = 31 * resultado + Objects.hashCode(estado);
            resultado = 31 * resultado + Objects.hashCode(confirmada);
            return resultado;
        }

        @Override
        public String toString() {
            return "IdentificarMunicipio[" + "cidade=" + cidade + ", estado=" + estado + ", confirmada=" + confirmada
                    + "]";
        }
    }

    @Schema(name = "SelecionarMunicipio")
    public static final class SelecionarMunicipioBean {
        @NotNull
        @Positive
        private Integer codigoIbge;

        public SelecionarMunicipioBean() {
        }

        public Integer getCodigoIbge() {
            return codigoIbge;
        }

        public void setCodigoIbge(Integer codigoIbge) {
            this.codigoIbge = codigoIbge;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof SelecionarMunicipioBean outro)) {
                return false;
            }
            return Objects.equals(codigoIbge, outro.codigoIbge);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(codigoIbge);
            return resultado;
        }

        @Override
        public String toString() {
            return "SelecionarMunicipio[" + "codigoIbge=" + codigoIbge + "]";
        }
    }

    @Schema(name = "OpcaoMunicipio")
    public static final class OpcaoMunicipioBean {
        private int codigoIbge;

        private String nome;

        private String uf;

        public OpcaoMunicipioBean() {
        }

        public int getCodigoIbge() {
            return codigoIbge;
        }

        public void setCodigoIbge(int codigoIbge) {
            this.codigoIbge = codigoIbge;
        }

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public String getUf() {
            return uf;
        }

        public void setUf(String uf) {
            this.uf = uf;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof OpcaoMunicipioBean outro)) {
                return false;
            }
            return Objects.equals(codigoIbge, outro.codigoIbge) && Objects.equals(nome, outro.nome)
                    && Objects.equals(uf, outro.uf);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(codigoIbge);
            resultado = 31 * resultado + Objects.hashCode(nome);
            resultado = 31 * resultado + Objects.hashCode(uf);
            return resultado;
        }

        @Override
        public String toString() {
            return "OpcaoMunicipio[" + "codigoIbge=" + codigoIbge + ", nome=" + nome + ", uf=" + uf + "]";
        }

        public static OpcaoMunicipioBean de(MunicipioEntity municipio) {
            OpcaoMunicipioBean opcaoMunicipioPreparado = new OpcaoMunicipioBean();
            opcaoMunicipioPreparado.setCodigoIbge(municipio.getCodigoIbge());
            opcaoMunicipioPreparado.setNome(municipio.getNome());
            opcaoMunicipioPreparado.setUf(municipio.getUf());
            return opcaoMunicipioPreparado;
        }
    }

    @Schema(name = "Municipio")
    public static final class MunicipioBean {
        private int codigoIbge;

        private String nome;

        private String uf;

        private Instant observadoEm;

        private boolean manual;

        public MunicipioBean() {
        }

        public int getCodigoIbge() {
            return codigoIbge;
        }

        public void setCodigoIbge(int codigoIbge) {
            this.codigoIbge = codigoIbge;
        }

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public String getUf() {
            return uf;
        }

        public void setUf(String uf) {
            this.uf = uf;
        }

        public Instant getObservadoEm() {
            return observadoEm;
        }

        public void setObservadoEm(Instant observadoEm) {
            this.observadoEm = observadoEm;
        }

        public boolean getManual() {
            return manual;
        }

        public void setManual(boolean manual) {
            this.manual = manual;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof MunicipioBean outro)) {
                return false;
            }
            return Objects.equals(codigoIbge, outro.codigoIbge) && Objects.equals(nome, outro.nome)
                    && Objects.equals(uf, outro.uf) && Objects.equals(observadoEm, outro.observadoEm)
                    && Objects.equals(manual, outro.manual);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(codigoIbge);
            resultado = 31 * resultado + Objects.hashCode(nome);
            resultado = 31 * resultado + Objects.hashCode(uf);
            resultado = 31 * resultado + Objects.hashCode(observadoEm);
            resultado = 31 * resultado + Objects.hashCode(manual);
            return resultado;
        }

        @Override
        public String toString() {
            return "Municipio[" + "codigoIbge=" + codigoIbge + ", nome=" + nome + ", uf=" + uf + ", observadoEm="
                    + observadoEm + ", manual=" + manual + "]";
        }
    }

    @Schema(name = "SalvarLocalizacaoVaga")
    public static final class SalvarLocalizacaoVagaBean {
        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        private BigDecimal latitude;

        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        private BigDecimal longitude;

        @NotBlank
        @Size(max = 200)
        private String rotulo;

        public SalvarLocalizacaoVagaBean() {
        }

        public BigDecimal getLatitude() {
            return latitude;
        }

        public void setLatitude(BigDecimal latitude) {
            this.latitude = latitude;
        }

        public BigDecimal getLongitude() {
            return longitude;
        }

        public void setLongitude(BigDecimal longitude) {
            this.longitude = longitude;
        }

        public String getRotulo() {
            return rotulo;
        }

        public void setRotulo(String rotulo) {
            this.rotulo = rotulo;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof SalvarLocalizacaoVagaBean outro)) {
                return false;
            }
            return Objects.equals(latitude, outro.latitude) && Objects.equals(longitude, outro.longitude)
                    && Objects.equals(rotulo, outro.rotulo);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(latitude);
            resultado = 31 * resultado + Objects.hashCode(longitude);
            resultado = 31 * resultado + Objects.hashCode(rotulo);
            return resultado;
        }

        @Override
        public String toString() {
            return "SalvarLocalizacaoVaga[" + "latitude=" + latitude + ", longitude=" + longitude + ", rotulo="
                    + rotulo + "]";
        }
    }

    @Schema(name = "LocalizacaoVaga")
    public static final class LocalizacaoVagaBean {
        private BigDecimal latitude;

        private BigDecimal longitude;

        private String rotulo;

        private Instant atualizadoEm;

        public LocalizacaoVagaBean() {
        }

        public BigDecimal getLatitude() {
            return latitude;
        }

        public void setLatitude(BigDecimal latitude) {
            this.latitude = latitude;
        }

        public BigDecimal getLongitude() {
            return longitude;
        }

        public void setLongitude(BigDecimal longitude) {
            this.longitude = longitude;
        }

        public String getRotulo() {
            return rotulo;
        }

        public void setRotulo(String rotulo) {
            this.rotulo = rotulo;
        }

        public Instant getAtualizadoEm() {
            return atualizadoEm;
        }

        public void setAtualizadoEm(Instant atualizadoEm) {
            this.atualizadoEm = atualizadoEm;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof LocalizacaoVagaBean outro)) {
                return false;
            }
            return Objects.equals(latitude, outro.latitude) && Objects.equals(longitude, outro.longitude)
                    && Objects.equals(rotulo, outro.rotulo) && Objects.equals(atualizadoEm, outro.atualizadoEm);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(latitude);
            resultado = 31 * resultado + Objects.hashCode(longitude);
            resultado = 31 * resultado + Objects.hashCode(rotulo);
            resultado = 31 * resultado + Objects.hashCode(atualizadoEm);
            return resultado;
        }

        @Override
        public String toString() {
            return "LocalizacaoVaga[" + "latitude=" + latitude + ", longitude=" + longitude + ", rotulo=" + rotulo
                    + ", atualizadoEm=" + atualizadoEm + "]";
        }
    }

    public enum Pendencia { NOME, TELEFONE }

    @Schema(name = "Cadastro")
    public static final class CadastroBean {
        private UUID id;

        private String email;

        private String nome;

        private String telefone;

        private List<Pendencia> pendencias;

        private List<PapelUsuario> papeis;

        private RemuneracaoBean remuneracao;

        private MunicipioBean municipio;

        private LocalizacaoVagaBean localizacaoVaga;

        private EnderecoCobrancaCadastroBean enderecoCobranca;

        private String documentoPagador;

        public CadastroBean() {
        }

        public UUID getId() {
            return id;
        }

        public void setId(UUID id) {
            this.id = id;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getNome() {
            return nome;
        }

        public void setNome(String nome) {
            this.nome = nome;
        }

        public String getTelefone() {
            return telefone;
        }

        public void setTelefone(String telefone) {
            this.telefone = telefone;
        }

        public List<Pendencia> getPendencias() {
            return pendencias;
        }

        public void setPendencias(List<Pendencia> pendencias) {
            this.pendencias = pendencias;
        }

        public List<PapelUsuario> getPapeis() {
            return papeis;
        }

        public void setPapeis(List<PapelUsuario> papeis) {
            this.papeis = papeis;
        }

        public RemuneracaoBean getRemuneracao() {
            return remuneracao;
        }

        public void setRemuneracao(RemuneracaoBean remuneracao) {
            this.remuneracao = remuneracao;
        }

        public MunicipioBean getMunicipio() {
            return municipio;
        }

        public void setMunicipio(MunicipioBean municipio) {
            this.municipio = municipio;
        }

        public LocalizacaoVagaBean getLocalizacaoVaga() {
            return localizacaoVaga;
        }

        public void setLocalizacaoVaga(LocalizacaoVagaBean localizacaoVaga) {
            this.localizacaoVaga = localizacaoVaga;
        }

        public EnderecoCobrancaCadastroBean getEnderecoCobranca() {
            return enderecoCobranca;
        }

        public void setEnderecoCobranca(EnderecoCobrancaCadastroBean enderecoCobranca) {
            this.enderecoCobranca = enderecoCobranca;
        }

        public String getDocumentoPagador() {
            return documentoPagador;
        }

        public void setDocumentoPagador(String documentoPagador) {
            this.documentoPagador = documentoPagador;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof CadastroBean outro)) {
                return false;
            }
            return Objects.equals(id, outro.id) && Objects.equals(email, outro.email)
                    && Objects.equals(nome, outro.nome) && Objects.equals(telefone, outro.telefone)
                    && Objects.equals(pendencias, outro.pendencias) && Objects.equals(papeis, outro.papeis)
                    && Objects.equals(remuneracao, outro.remuneracao) && Objects.equals(municipio, outro.municipio)
                    && Objects.equals(localizacaoVaga, outro.localizacaoVaga)
                    && Objects.equals(enderecoCobranca, outro.enderecoCobranca)
                    && Objects.equals(documentoPagador, outro.documentoPagador);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(id);
            resultado = 31 * resultado + Objects.hashCode(email);
            resultado = 31 * resultado + Objects.hashCode(nome);
            resultado = 31 * resultado + Objects.hashCode(telefone);
            resultado = 31 * resultado + Objects.hashCode(pendencias);
            resultado = 31 * resultado + Objects.hashCode(papeis);
            resultado = 31 * resultado + Objects.hashCode(remuneracao);
            resultado = 31 * resultado + Objects.hashCode(municipio);
            resultado = 31 * resultado + Objects.hashCode(localizacaoVaga);
            resultado = 31 * resultado + Objects.hashCode(enderecoCobranca);
            resultado = 31 * resultado + Objects.hashCode(documentoPagador);
            return resultado;
        }

        @Override
        public String toString() {
            return "Cadastro[" + "id=" + id + ", email=" + email + ", nome=" + nome + ", telefone=" + telefone
                    + ", pendencias=" + pendencias + ", papeis=" + papeis
                    + ", remuneracao=" + remuneracao + ", municipio=" + municipio
                    + ", localizacaoVaga=" + localizacaoVaga
                    + ", enderecoCobranca=" + (enderecoCobranca == null ? "ausente" : "informado")
                    + ", documentoPagador=" + (documentoPagador == null ? "ausente" : "[REDACTED]") + "]";
        }

        public static CadastroBean de(UsuarioEntity usuario, List<PapelUsuario> papeis) {
            List<Pendencia> pendencias = new ArrayList<>();
            if (usuario.getNome() == null) {
                pendencias.add(Pendencia.NOME);
            }
            if (usuario.getTelefone() == null) {
                pendencias.add(Pendencia.TELEFONE);
            }
            var local = usuario.getMunicipioAtual();
            MunicipioBean municipio;
            if (local == null) {
                municipio = null;
            } else {
                MunicipioBean municipioPreparado = new MunicipioBean();
                municipioPreparado.setCodigoIbge(local.getCodigoIbge());
                municipioPreparado.setNome(local.getNome());
                municipioPreparado.setUf(local.getUf());
                municipioPreparado.setObservadoEm(usuario.getMunicipioObservadoEm());
                municipioPreparado.setManual(usuario.isMunicipioManual());
                municipio = municipioPreparado;
            }
            LocalizacaoVagaBean localizacaoVaga;
            if (usuario.possuiLocalizacaoVaga()) {
                localizacaoVaga = new LocalizacaoVagaBean();
                localizacaoVaga.setLatitude(usuario.getLocalizacaoVagaLatitude());
                localizacaoVaga.setLongitude(usuario.getLocalizacaoVagaLongitude());
                localizacaoVaga.setRotulo(usuario.getLocalizacaoVagaRotulo());
                localizacaoVaga.setAtualizadoEm(usuario.getLocalizacaoVagaAtualizadaEm());
            } else {
                localizacaoVaga = null;
            }
            CadastroBean cadastroPreparado = new CadastroBean();
            cadastroPreparado.setId(usuario.getId());
            cadastroPreparado.setEmail(usuario.getEmail());
            cadastroPreparado.setNome(usuario.getNome());
            cadastroPreparado.setTelefone(usuario.getTelefone());
            cadastroPreparado.setPendencias(List.copyOf(pendencias));
            cadastroPreparado.setPapeis(papeis);
            RemuneracaoBean remuneracaoPreparado = new RemuneracaoBean();
            remuneracaoPreparado.setValorHora(usuario.getValorHora());
            remuneracaoPreparado.setValorDiaria(usuario.getValorDiaria());
            cadastroPreparado.setRemuneracao(remuneracaoPreparado);
            cadastroPreparado.setMunicipio(municipio);
            cadastroPreparado.setLocalizacaoVaga(localizacaoVaga);
            cadastroPreparado.setEnderecoCobranca(EnderecoCobrancaCadastroBean.de(usuario));
            cadastroPreparado.setDocumentoPagador(usuario.getDocumentoPagador());
            return cadastroPreparado;
        }
    }

}
