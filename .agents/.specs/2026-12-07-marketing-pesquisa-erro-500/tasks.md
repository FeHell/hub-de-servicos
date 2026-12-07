# Tarefas

- [x] Remover a comparação nullable de texto da consulta JPQL.
- [x] Normalizar busca nula/branca para string vazia.
- [x] Cobrir o contrato do termo com teste unitário.
- [x] Validar consulta JPQL contra PostgreSQL sem gravar dados.
- [x] Executar teste e build do backend; atualizar o resultado desta spec.

## Resultado

A causa era o parâmetro `:termo` nulo no predicado `:termo IS NULL OR lower(...)`. O PostgreSQL recebia o nulo como `bytea` e falhava ao executar `lower(bytea)`. O serviço agora converte busca ausente ou em branco para `""`, e a consulta compara diretamente o título e o conteúdo sem o ramo `:termo IS NULL`.

`mvn -Dtest=AdministracaoMarketingServiceTest,MensagemMarketingPesquisaPostgresTest test` passou com 6 testes: 4 casos de normalização e 2 consultas paginadas no PostgreSQL local, para termo vazio e preenchido. A conexão foi executada com `default_transaction_read_only=on`. Sem migration ou gravações no banco.
