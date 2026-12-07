package br.com.hubdeservicos.repository.marketing;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.hubdeservicos.persistencia.ConexaoPostgresTeste;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest(showSql = false, properties = {
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "MARKETING_PESQUISA_POSTGRES", matches = "true")
@Transactional(readOnly = true)
class MensagemMarketingPesquisaPostgresTest {

    @DynamicPropertySource
    static void configurarConexao(DynamicPropertyRegistry propriedades) {
        ConexaoPostgresTeste.configurar(propriedades);
    }

    @Autowired
    private MensagemMarketingRepository mensagens;

    @ParameterizedTest
    @ValueSource(strings = { "", "marketing" })
    void pesquisaComTextoVazioOuPreenchidoExecutaNoPostgres(String termo) {
        var resultado = mensagens.pesquisar(termo, null, PageRequest.of(0, 1));

        assertThat(resultado.getTotalElements()).isNotNegative();
    }
}
