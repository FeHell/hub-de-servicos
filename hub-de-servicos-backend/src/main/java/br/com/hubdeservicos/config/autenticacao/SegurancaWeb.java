package br.com.hubdeservicos.config.autenticacao;

import br.com.hubdeservicos.service.autenticacao.TokenJwt;
import br.com.hubdeservicos.controller.app.AutenticacaoAppController;
import br.com.hubdeservicos.controller.app.PerfilAppController;
import br.com.hubdeservicos.controller.app.CredenciamentoController;
import br.com.hubdeservicos.controller.app.CartoesAppController;
import br.com.hubdeservicos.controller.app.NotificacoesAppController;
import br.com.hubdeservicos.controller.app.ParametrosAnuncioAppController;
import br.com.hubdeservicos.controller.app.PagamentoAnuncioAppController;
import br.com.hubdeservicos.controller.app.PagamentoPixAppController;
import br.com.hubdeservicos.controller.app.OportunidadeAppController;
import br.com.hubdeservicos.controller.app.BannersHomeController;
import br.com.hubdeservicos.controller.webhook.PagarmeWebhookController;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableMethodSecurity
public class SegurancaWeb {

    private static final String AUTENTICACAO = "/api/v1/aplicacoes/*/autenticacao";

    @Bean
    SecurityFilterChain api(HttpSecurity http, TokenJwt jwt, ObjectMapper json, Environment ambiente) throws Exception {
        boolean local = ambiente.matchesProfiles("local & !homologacao & !producao");
        var autenticado = AuthenticatedAuthorizationManager.<org.springframework.security.web.access.intercept.RequestAuthorizationContext>authenticated();
        var filtroJwtPreparado = new FiltroJwt(jwt);
        return http
                // Só as rotas de sessão do navegador leem cookie. Elas exigem um cabeçalho
                // não permitido em requisições simples de outra origem; não habilitar CORS
                // nelas.
                .csrf(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/.well-known/jwks.json", "/v3/api-docs", "/v3/api-docs/**",
                                "/swagger-ui.html", "/swagger-ui/**")
                        .permitAll()
                        .requestMatchers("/api/v1/aplicacoes/" + AutenticacaoAppService.SLUG + "/autenticacao/**")
                        .denyAll()
                        .requestMatchers(HttpMethod.POST, AutenticacaoAppController.ROTA + "/cadastro",
                                AutenticacaoAppController.ROTA + "/login", AutenticacaoAppController.ROTA + "/renovar")
                        .permitAll()
                        .requestMatchers(HttpMethod.PUT, PerfilAppController.ROTA + PerfilAppController.PAPEIS,
                                PerfilAppController.ROTA + PerfilAppController.LOCALIZACAO,
                                PerfilAppController.ROTA + PerfilAppController.LOCALIZACAO_MANUAL,
                                PerfilAppController.ROTA + PerfilAppController.LOCALIZACAO_VAGA)
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, PerfilAppController.ROTA + PerfilAppController.MUNICIPIOS)
                        .authenticated()
                        .requestMatchers(PerfilAppController.ROTA)
                        .authenticated()
                        .requestMatchers(CredenciamentoController.ROTA + "/{provedor}",
                                CredenciamentoController.ROTA + "/{provedor}/completude",
                                CredenciamentoController.ROTA + "/{provedor}/validacao",
                                CredenciamentoController.ROTA + "/{provedor}/recebedor",
                                CredenciamentoController.ROTA + "/{provedor}/recebedor/consulta")
                        .authenticated()
                        .requestMatchers(HttpMethod.POST,
                                CredenciamentoController.ROTA + "/{provedor}/recebedor/reenvio")
                        .authenticated().requestMatchers(HttpMethod.GET, AutenticacaoAppController.ROTA + "/eu")
                        .authenticated().requestMatchers(HttpMethod.POST, AutenticacaoAppController.ROTA + "/logout")
                        .authenticated()
                        .requestMatchers(HttpMethod.POST, AUTENTICACAO + "/login", AUTENTICACAO + "/renovar")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, AUTENTICACAO + "/navegador/login",
                                AUTENTICACAO + "/navegador/renovar", AUTENTICACAO + "/navegador/logout")
                        .permitAll().requestMatchers(HttpMethod.GET, AUTENTICACAO + "/eu", AUTENTICACAO + "/permissoes")
                        .authenticated().requestMatchers(HttpMethod.POST, AUTENTICACAO + "/logout").authenticated()
                        .requestMatchers(HttpMethod.GET, CartoesAppController.ROTA,
                                CartoesAppController.ROTA + "/configuracao")
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, ParametrosAnuncioAppController.ROTA + "/configuracao")
                        .authenticated()
                        .requestMatchers(HttpMethod.POST, PagamentoAnuncioAppController.ROTA).authenticated()
                        .requestMatchers(HttpMethod.GET, PagamentoAnuncioAppController.ROTA + "/{id}").authenticated()
                        .requestMatchers(HttpMethod.POST, PagamentoPixAppController.ROTA).authenticated()
                        .requestMatchers(HttpMethod.POST, PagamentoPixAppController.ROTA + "/{id}/cancelar").authenticated()
                        .requestMatchers(HttpMethod.GET, PagamentoPixAppController.ROTA + "/{id}").authenticated()
                        .requestMatchers(HttpMethod.GET, PagamentoPixAppController.ROTA + "/{id}/qrcode").authenticated()
                        .requestMatchers(HttpMethod.GET, BannersHomeController.ROTA, OportunidadeAppController.ROTA,
                                OportunidadeAppController.ROTA + "/{id}").authenticated()
                        .requestMatchers(HttpMethod.POST, PagarmeWebhookController.ROTA + "/pix").permitAll()
                        .requestMatchers(HttpMethod.POST, CartoesAppController.ROTA).authenticated()
                        .requestMatchers(HttpMethod.DELETE, CartoesAppController.ROTA + "/{idCartao}").authenticated()
                        .requestMatchers(HttpMethod.PUT, NotificacoesAppController.ROTA + "/fcm",
                                BannersHomeController.ROTA + "/{id}/visualizacao",
                                NotificacoesAppController.ROTA + "/{id}/leitura")
                        .authenticated()
                        .requestMatchers(HttpMethod.DELETE, NotificacoesAppController.ROTA + "/fcm").authenticated()
                        .requestMatchers(HttpMethod.GET, NotificacoesAppController.ROTA).authenticated()
                        .requestMatchers("/api/v1/admin/configuracoes/servicos/{servico}",
                                "/api/v1/admin/configuracoes/servicos/HTML_CSS_TO_IMAGE/{ambiente}/creditos",
                                "/api/v1/admin/credenciamentos/{id}/payload",
                                "/api/v1/admin/credenciamentos/tentativas/{tentativa}/diagnostico")
                        .access((identidade, contexto) -> {
                            var acesso = autenticado.check(identidade, contexto);
                            var requisicao = contexto.getRequest();
                            boolean localSeguro = local && java.util.Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1")
                                    .contains(requisicao.getRemoteAddr());
                            var authorizationDecisionPreparado = new AuthorizationDecision(
                                    acesso != null && acesso.isGranted() && (localSeguro || requisicao.isSecure()));
                            return authorizationDecisionPreparado;
                        }).requestMatchers("/api/v1/admin/**", "/api/v1/aplicacoes/*/admin/**").authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(erros -> erros.authenticationEntryPoint((requisicao, resposta, erro) -> {
                    resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                    responderErro(json, resposta, HttpStatus.UNAUTHORIZED, "Autenticação necessária.");
                }).accessDeniedHandler((requisicao, resposta, erro) -> responderErro(json, resposta,
                        HttpStatus.FORBIDDEN, "Acesso negado.")))
                .addFilterBefore(filtroJwtPreparado, AnonymousAuthenticationFilter.class).build();
    }

    private static void responderErro(ObjectMapper json, HttpServletResponse resposta, HttpStatus status,
            String detalhe) throws IOException {
        resposta.setStatus(status.value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(resposta.getOutputStream(), ProblemDetail.forStatusAndDetail(status, detalhe));
    }
}
