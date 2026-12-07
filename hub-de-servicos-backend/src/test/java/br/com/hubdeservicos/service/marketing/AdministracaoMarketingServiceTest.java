package br.com.hubdeservicos.service.marketing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.MensagemMarketingRepository;
import java.time.Clock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

class AdministracaoMarketingServiceTest {
    private final MensagemMarketingRepository mensagens = mock(MensagemMarketingRepository.class);
    private final AdministracaoMarketingService service = new AdministracaoMarketingService(
            mensagens,
            mock(DisparoPushRepository.class),
            mock(DisparosPushService.class),
            mock(EnvioPushFirebaseService.class),
            Clock.systemUTC());

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "\t" })
    void pesquisaSemTermoUsaStringVaziaEmVezDeParametroNulo(String texto) {
        when(mensagens.pesquisar(eq(""), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());

        service.pesquisar(texto, null, 0, 20);

        verify(mensagens).pesquisar(eq(""), isNull(), any(Pageable.class));
    }
}
