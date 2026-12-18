# Validação de 18/12/2026 em DEV

## Agenda e diagnóstico

| Oportunidade | Início em Brasília | Fim em Brasília | Duração salva no pedido | Geração |
| --- | --- | --- | --- | --- |
| 97281420… | 07h54 | 17h54 | 1 período de 10 horas | Pronto, uma tentativa |
| 48290a49… | 08h09 | 18h09 | 1 período de 10 horas | Pronto, uma tentativa |

O snapshot do pagamento, os registros de `servico_contratado` e o mapeamento de datas do detalhe administrativo preservam a duração. Às 08h06 a segunda contratação ainda não tinha iniciado. Às 08h09, a consulta retornou ambos os banners para terceiros e os excluiu para o próprio anunciante. A conta usada na validação anterior era temporária e distinta da empresa.

O usuário confirmou que observou o desaparecimento na conta contratante. A exclusão dessa conta explica a ausência do próprio anúncio durante a vigência. Não foi possível reproduzir a exibição inicial nessa mesma conta nem a indicação de horários iguais no painel.

 O Android descartava o conteúdo da Home ao receber `onStop`. Essa conduta podia gerar um intervalo sem imagem na retomada. O ajuste conserva a imagem da mesma conta até a revalidação e descarta os anúncios expirados. Falhas de consulta, imagem e confirmação de exibição deixam registro no Logcat sob `BannersHome`, sem conteúdo privado. A expiração real às 17h54 e 18h09 não foi acompanhada. Testes com relógio controlado cobrem o limite de dez horas e o fim exclusivo.

## Verificações

- PostgreSQL local em 127.0.0.1, banco `hub_de_servicos`, schema `public`. Liquibase validate passou, a prévia apresentou só `20261218-notificacao-banner`, o update aplicou um changeset e o histórico registrou EXECUTED. Colunas e índice conferidos. As notificações push existentes foram preservadas.
- Backend compilado com Maven package. 48 testes passaram em nove classes selecionadas. Spring iniciado com perfil local após o CLI e Hibernate em validate, com Liquibase desativado apenas nessa verificação. Porta temporária 57481 e monitor adiado na instância de validação para não interferir no processo do Eclipse.
- Painel com build, formatação, lint dos arquivos envolvidos e 12 testes de Marketing aprovados. Chrome com respostas simuladas usando as datas do pedido, em larguras de 375 e 1.400 px. A tela exibiu 08:09, 18:09 e 10 horas. O teste de componente incluiu um período adicional atravessando a meia-noite.
- Android com assembleDebug, assembleDebugAndroidTest e testDebugUnitTest aprovados. 85 testes unitários passaram e um teste opcional de integração foi ignorado. Quatro testes instrumentados de Home e três verificações instrumentadas de conta, lista e encerramento no emulador API 35. O APK temporário usou o código da Home, porta local de teste, identificador isolado e sem Google Services. Sem alteração de cadastro no app principal.
- Dois banners reais de DEV, sem cobrança adicional ou geração de imagem. O teste usou uma conta sintética sem município. Às 08h14min51s havia zero avisos sob os diálogos de permissão. A primeira exibição ficou registrada às 08h15min13s e a segunda às 08h15min18s. Antes de abrir a gaveta havia duas visualizações e zero leituras. Após a abertura havia duas leituras. A nova abertura e a repetição dos dois PUTs não mudaram os primeiros horários nem duplicaram registros.
- O aplicativo manteve ambos os banners após ler os avisos e voltar do segundo plano duas vezes. Uma oportunidade inexistente retornou 404 e uma conta sem papel de trabalhador recebeu 403 no endpoint da Home. A conta sintética ficou sem papéis, com sessão encerrada, e dois avisos na base local. Os APKs e os processos de teste foram encerrados. Nenhum push externo foi enviado.

[Home após retomada](retorno.png) · [Gaveta com dois avisos](gaveta.png) · [Alternativas de atualização](alternativas.md)
