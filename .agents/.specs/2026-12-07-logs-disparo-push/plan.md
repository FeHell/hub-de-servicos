# Plano

1. Adicionar logs estruturados de início, ausência de destinatários, envio por lote e resumo final em `EnvioPushFirebaseService`.
2. Manter identificadores de disparo/mensagem, público, contagens e estado; nunca incluir tokens ou conteúdo.
3. Registrar a exceção, a causa raiz e o stack trace em falhas antes do FCM e nas chamadas recusadas pelo FCM, sem incluir tokens ou conteúdo.
4. Documentar a configuração de credenciais no Eclipse e compilar o backend sem executar testes.
