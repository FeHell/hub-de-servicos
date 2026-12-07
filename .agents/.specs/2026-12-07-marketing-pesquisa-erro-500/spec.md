# Busca de Marketing sem filtro

## Problema

Ao abrir a tela Marketing sem preencher o filtro de texto, a API retorna HTTP 500. O PostgreSQL reporta `function lower(bytea) does not exist`. O repositório JPQL combina `:termo IS NULL` com `lower(... :termo ...)`; com termo nulo, o Hibernate envia um parâmetro binário não tipado para a expressão `lower`.

## Comportamento esperado

- Abrir Marketing sem texto lista mensagens normalmente.
- Busca por texto e filtro de público continuam funcionando.
- Busca nula ou em branco equivale a filtro de texto vazio.
- A solução não altera o schema nem grava dados.

## Critérios de validação

- Teste unitário confirma que termo nulo/em branco é enviado ao repositório como string vazia.
- Consulta de repositório com PostgreSQL confirma que texto vazio e texto preenchido não geram erro de tipo.
- Build e testes sem gravação em PostgreSQL passam.
