# Configuração do HTML/CSS to Image

## Escopo

Permitir à administração da plataforma configurar o HCTI em Configurações do sistema e consultar o consumo sem gerar imagens. Preservar Stone, Firebase, os apps, os pagamentos e o monitor de serviços.

## Critérios de aceite

1. Reusar o contrato administrativo de serviços externos e a tabela `configuracao_sistema`. Registrar `HTML_CSS_TO_IMAGE` com ativação inicialmente falsa, API ID, API Key e cota opcional por ciclo para DEV e PROD. Nunca incluir credenciais reais na migration.
2. Manter `DEV_MODE` como único seletor global. A consulta administrativa pode indicar DEV ou PROD sem mudar o ambiente global ou recorrer a credenciais do outro ambiente. Exigir configuração ativa e completa para consultar.
3. Proteger o segredo com a criptografia existente. Deixar a API Key em branco mantém a chave salva. Respostas, auditoria e mensagens de erro não devem expor segredos. Apenas administradores da plataforma podem configurar e testar.
4. Testar a conexão e consultar créditos em uma única ação sob demanda. O backend faz somente `GET https://hcti.io/v1/usage` com Basic Auth e permissão `usage:read`, timeout e sem redirecionamento. Não enviar as credenciais pelo cliente nessa consulta.
5. Usar o período de cobrança vigente em UTC, incluindo término aberto. O [contrato REST](https://docs.htmlcsstoimage.com/management-api/usage/) omite o limite. Exibir consumo do provedor, cota informada pelo administrador e saldo estimado limitado a zero. Nunca assumir plano gratuito, somar séries ou usar um ciclo vencido. Distinguir consumo zero, ausência de período, cota ausente e falhas.
6. Identificar as duas seções de ambiente, exibir a situação da chave, preservar a edição após erro, evitar resultados obsoletos e orientar sobre permissões, cota compartilhada e correção de falhas. Permitir teclado e telas estreitas.
7. Configurar todos os parâmetros do HCTI pelo painel e banco, sem argumentos no Eclipse, conforme a [regra permanente do projeto](../../AGENTS.md).

## Contrato administrativo

Usar `GET` e `PUT /api/v1/admin/configuracoes/servicos/HTML_CSS_TO_IMAGE` com as chaves `hcti.{dev|prod}.{enabled|apiId|apiKey|creditLimit}`. O PUT aceita alterações parciais. Uma cota em branco remove a estimativa. Apenas o indicador de configuração da API Key é devolvido.

O botão chama `GET /api/v1/admin/configuracoes/servicos/HTML_CSS_TO_IMAGE/{ambiente}/creditos` com DEV ou PROD. A resposta inclui `inicio`, `fim`, `consumidos`, `cota` e `disponiveis`. Valores desconhecidos ficam nulos. Usar 409 para configuração inativa ou incompleta, 502 para rejeição ou resposta inválida do provedor e 503 para falha de conexão ou de leitura da configuração. A recusa de credenciais do provedor não deve invalidar a sessão do administrador.
