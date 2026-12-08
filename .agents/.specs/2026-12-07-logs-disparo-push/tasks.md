# Tarefas

- [x] Adicionar logs do ciclo de disparo, inclusive lotes FCM.
- [x] Incluir causa raiz e stack trace nas falhas de configuração/inicialização e nas falhas retornadas pelo FCM.
- [x] Documentar o formato dos logs e a configuração de credenciais no Eclipse.
- [x] Recompilar o backend sem executar testes e registrar o resultado desta correção.
- [ ] Configurar as credenciais ADC na execução do Eclipse e confirmar um envio aceito pelo FCM.

## Resultado

`EnvioPushFirebaseService` registra início do disparo, total de destinatários, ausência de destinatários, configuração indisponível, cada lote e o resumo final com status, aceitos, falhas e tokens inválidos. As falhas antes do FCM e as exceções de envio agora incluem causa raiz, detalhe e stack trace; tokens FCM e conteúdo da mensagem permanecem fora dos logs.

O stack trace enviado confirmou `IOException: Your default credentials were not found` em `GoogleCredentials.getApplicationDefault()`. A busca selecionou `destinatarios=1`, mas não chegou a chamar o FCM. Neste ambiente de trabalho, `GOOGLE_APPLICATION_CREDENTIALS` está ausente e não há arquivo ADC padrão. A validação de envio aceito permanece pendente até configurar uma conta de serviço na execução do Eclipse. `mvn -DskipTests package` concluiu com `BUILD SUCCESS`; os testes foram ignorados. Nenhum schema ou dado PostgreSQL foi alterado.
