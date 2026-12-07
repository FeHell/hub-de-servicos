# Plano

1. Remover o teste `:termo IS NULL` da consulta JPQL e tornar o parâmetro sempre uma string não nula.
2. Normalizar entrada ausente/em branco como `""`, que produz o padrão `%%` e lista qualquer mensagem.
3. Adicionar teste unitário do contrato entre service e repository e teste PostgreSQL opcional, restrito a SELECT.
4. Executar validação PostgreSQL somente com conexão em modo read-only, além dos testes/build locais.
