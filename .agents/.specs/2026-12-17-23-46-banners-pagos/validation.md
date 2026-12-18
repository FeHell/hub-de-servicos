# Validação dos banners pagos

Verificações locais de 17 e 18/12/2026. [Arquivos alterados](arquivos.md) · [Tarefas](tasks.md)

## Persistência e inicialização

- Confirmado o destino local `hub_de_servicos`, schema `public`. Liquibase validou o changelog e a prévia SQL apresentou somente o changeset desta entrega.
- Aplicado `20261217-banner-oportunidade`. Conferidos o registro `EXECUTED`, as colunas `banner_url` e `banner_solicitado_em` em `oportunidade_trabalho` e o índice parcial `ix_banner_pago_vigencia` de `servico_contratado`. A vigência, o pagamento, as vagas e a situação da execução continuam nas estruturas existentes.
- O Spring Boot iniciou com perfil local e Hibernate em `ddl-auto=validate` no destino migrado. Liquibase foi desativado somente para essa verificação após a execução pelo CLI. O monitor registrou BANNER e PUSH. As duas rotas novas responderam 401 sem login. O processo temporário foi encerrado.
- A verificação das consultas de reserva e vigência usou planos de execução e conjuntos de dados simulados em consultas de leitura no PostgreSQL. Nenhuma cobrança, oportunidade ou conta de teste foi gravada.

## Resultados

| Cenário | Resultado local |
| --- | --- |
| Cartão e Pix pagos | Os testes de confirmação cobriram os dois meios, a repetição da confirmação e o estorno. A consulta de reserva aceitou pagamentos confirmados no ambiente correto. |
| Pendente, recusado, expirado ou cancelado | Excluídos nos cenários de seleção. A geração não depende do clique ou da criação de um QR Code. |
| Repetição, interrupção e reprocessamento | Reserva e marca de envio verificadas. Uma resposta perdida impede novo POST automático. HTTP 429 permite nova tentativa limitada. O reprocessamento só reagenda falhas elegíveis. O pagamento não é reenviado. |
| Vigência | Os dados simulados incluíram início inclusivo, fim exclusivo, períodos contíguos e lacuna por cancelamento. Fora da janela, sem URL, em outra aplicação ou ambiente e para o próprio anunciante, o anúncio ficou fora da seleção. |
| Público | Perfil só de empresa bloqueado, trabalhador com perfil duplo aceito, sem exigir município. O filtro por município continua no push. |
| Consulta e imagens | Falha de rede, imagem inválida e lista vazia preservam a apresentação padrão. Repetir a renderização não inicia outra consulta. Uma nova entrada reconsulta os dados e pode reaproveitar a imagem do cache. Respostas de uma sessão encerrada são descartadas. |
| Interação no Android | No emulador API 35, com a Home nativa em app temporário isolado, foram verificados setas, rotação automática, toque, detalhes locais e retorno ao padrão ao vencer. O app temporário e seu pacote de testes foram removidos. |
| Administração | Chrome com API simulada em larguras de 375 e 1.400 px. Enter abre a confirmação, Escape fecha sem enviar e a confirmação executa um único pedido. Sem rolagem horizontal nas duas larguras. |
| Arte | HTML e CSS do gerador Java renderizados em Chrome a 352 × 188 e escala 3, com dados fictícios. Conferidos nomes longos, várias vagas e turnos que terminam no dia seguinte. |

## Compilação e testes

- Backend — Maven `package` com 43 testes aprovados em oito classes de geração, confirmação, consulta, HCTI, Pix, administração, monitor e push. Foram usados serviços externos simulados.
- Painel — build de produção, ESLint e Prettier dos arquivos alterados, além dos 25 testes aprovados dos módulos de Marketing e Configuração.
- Android — Gradle offline com `:app:assembleDebug`, `:app:testDebugUnitTest` e `:app:assembleDebugAndroidTest`. 84 testes unitários aprovados e um ignorado (`integraClienteComBackendDoHub`). Dois testes instrumentados de banners aprovados no emulador.
- A validação não incluiu dispositivo físico, cobrança real, disparo de push ou criação de imagem na conta HCTI. O teste de créditos não confirma a [permissão de criar imagens](https://docs.htmlcsstoimage.com/getting-started/using-the-api/api-keys/). O resultado da etapa externa posterior consta no [registro de DEV](dev/validacao.md).

## Prévias com dados fictícios

![Arte com várias funções e jornadas](previa/banner.png)

[Nome longo](previa/nome-longo.png) · [Home no emulador](previa/home-android.png) · [Detalhes no emulador](previa/detalhes.png)
