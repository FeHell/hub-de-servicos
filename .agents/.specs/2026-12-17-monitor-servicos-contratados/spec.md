# Monitor de serviços contratados

## Objetivo

Ativar no backend um monitor Spring Scheduling para recuperar serviços no PostgreSQL durante toda a execução. A primeira implementação executa somente PUSH de oportunidades. Preservar os disparos manuais do Marketing e a caixa de notificações. Não publicar banners nem alterar Android, iOS ou painel nesta etapa.

## Critérios de aceite

1. O componente de agendamento inicia com a aplicação (exceto no perfil de bootstrap administrativo), mas só executa ciclos enquanto a configuração persistida `MONITOR_SERVICOS_ATIVO` em `configuracao_sistema` estiver `true` — controlada no painel administrativo (**Configurações → Sistema → Monitor de serviços contratados**, `GET`/`PUT /api/v1/admin/configuracoes/monitor-servicos`, com auditoria), relida a cada ciclo, sem argumentos de execução nem reinício para ligar/desligar. O seed da migration é `false`. Consultar por instante vencido, inclusive após reinícios. Intervalo padrão de 10 segundos, até 50 serviços por ciclo e 5 processamentos paralelos. O envio não mantém a transação da reserva aberta.
2. Selecionar PUSH com pagamento PAGO no serviço e no cartão ou PIX do ambiente global ativo. Ignorar pendentes de pagamento, estornados, cancelados, já concluídos e futuros. Revalidar antes dos lotes. Uma cobrança DEV nunca usa o Firebase PROD e vice-versa.
3. Ao contratar, copiar o município do perfil da empresa para `oportunidade_trabalho.codigo_municipio_ibge` com chave estrangeira para `municipio_ibge`. A seleção manual da Home e a localização resolvida pelo app alimentam esse perfil. O ponto da vaga tem coordenadas e rótulo livre, sem código municipal próprio. Mudanças posteriores no perfil não alteram a oportunidade. Para nova cobrança com PUSH e empresa sem município, responder 422 antes da transação no provedor. Não alterar a elegibilidade de quem contrata só banner.
4. Somente instalações Android ativas de trabalhadores ativos da mesma aplicação e do mesmo município, com vínculo e permissão ativos e excluindo a própria empresa. Sem código confirmado, registrar falha e não enviar. Preservar a informação histórica.
5. Processar cada serviço de forma independente. Reservar sob bloqueio com SKIP LOCKED e identificação temporária de posse. Recuperar após vencimento. Um disparo por serviço, uma notificação por trabalhador e uma entrega por instalação. Não reenviar aceites. Se o processo cair durante a chamada ao FCM, registrar o resultado ambíguo para revisão em vez de duplicar o envio.
6. Compor título e texto curtos com vagas, município e jornada. Informar os IDs de serviço, oportunidade e disparo sem dados sensíveis. Usar multicast do Firebase Admin Java em lotes de até 500 tokens com resultado por instalação. O limite de 50 serviços é independente do lote do FCM.
7. Tolerar até 30 minutos de atraso, respeitando a última jornada da oportunidade e o TTL do FCM. Processar novas tentativas apenas para falhas temporárias, no máximo quatro tentativas, com espera de 30 segundos, 1 minuto e 5 minutos e mínimo de um minuto em caso de cota. Registrar falhas permanentes, sucesso parcial, expiração e ausência de público.
8. Não permitir que uma mensagem automática seja reenviada pela campanha manual sem o filtro municipal. Preservar o histórico do disparo e registrar apenas identificadores, totais e códigos seguros nos logs.

## Resultados

- O serviço sai de PENDENTE ou AGENDADO para PROCESSANDO. Uma reserva de cinco minutos é renovada antes de cada lote. O monitor só retoma PROCESSANDO quando vence a reserva. Na recuperação, as entregas ENVIANDO ficam com erro RESULTADO_INDETERMINADO para revisão.
- O resultado EXECUTADO exige pelo menos um aceite do Firebase. O histórico distingue ENVIADO de PARCIAL e preserva totais por instalação. Falha total ou SEM_DESTINATARIOS implica FALHA. Registrar EXPIRADO se a validade terminou ou CANCELADO se o pagamento perdeu a elegibilidade durante o processamento.
- A validade termina no menor instante entre início programado mais a tolerância e fim da última jornada. Sem hora final, considerar o fim do dia local. Para término anterior à hora inicial, considerar a virada do dia em America/Sao_Paulo.

## Referências

- [Agendamento do Spring](https://docs.spring.io/spring-framework/reference/integration/scheduling.html)
- [Multicast do Firebase](https://firebase.google.com/docs/cloud-messaging/send/admin-sdk?hl=pt-br) e [contrato do SDK Java](https://firebase.google.com/docs/reference/admin/java/reference/com/google/firebase/messaging/FirebaseMessaging).
- [Contratações de serviços](../2026-12-15-contratacoes-servicos-oportunidade-trabalho/spec.md). A exclusão do agendador naquela etapa é substituída por esta especificação para PUSH.
