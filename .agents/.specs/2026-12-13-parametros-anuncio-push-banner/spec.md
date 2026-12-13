# Parâmetros de preço do anúncio no sistema

## Contexto

A tela Android `Encontrar trabalhador` mantém no app os valores usados no resumo da divulgação: R$ 10,00 por data de push, R$ 5,00 por período de banner, 10 horas por período e até 12 períodos. O total e a duração são calculados localmente. A própria tela declara ser um protótipo: ainda não envia o anúncio ao backend.

## Requisitos

- Administradores da plataforma podem consultar e alterar o preço por data de push, o preço por período do banner, as horas por período e o limite de períodos do banner na página “Configurações do sistema”.
- Os dois campos de preço exibem máscara monetária brasileira durante a digitação e continuam enviando números decimais para o backend.
- Os parâmetros são persistidos em `configuracao_sistema`, com valores padrão iguais aos atuais, sem criar tabela paralela.
- O backend valida os valores: preços decimais não negativos com até duas casas; período entre 1 e 168 horas; limite entre 1 e 48 períodos.
- O app Android autenticado consulta os parâmetros do backend ao abrir “Encontrar trabalhador”; os preços e a duração exibidos e o total usam os valores recebidos.
- Se o carregamento falhar, o app informa que os valores não puderam ser carregados e não apresenta nem calcula preços com uma tabela local desatualizada.
- Respostas de configuração não devem ser armazenadas em cache.
- `DEV_MODE` continua sendo o seletor global de integrações. Estes parâmetros de negócio são únicos, independentes de credenciais DEV/PROD.
- O fluxo de anúncio e pagamento permanece protótipo: esta atividade não cria nem envia anúncio, cobrança ou pagamento.

## Critérios de aceite

- A seção administrativa mostra os quatro valores carregados do backend, permite salvar alterações e apresenta estados de carregamento, sucesso e falha.
- Os campos de preço exibem `R$` e separadores brasileiros; colagem e edição permanecem numéricas, e o payload continua usando decimal em reais.
- Os defaults persistidos são `10.00`, `5.00`, `10` e `12`.
- Valores fora dos limites são rejeitados pelo backend.
- O app recebe os valores pela API autenticada; o resumo mostra preço e duração coerentes e respeita o limite remoto de períodos.
- A ausência/indisponibilidade da API não faz o app recorrer silenciosamente aos valores fixos anteriores.
- Migration validada, aplicada somente em `hub_de_servicos/public`, e backend inicializado com `ddl-auto: validate`.
- Builds do backend, front e Android concluídos; nenhuma alegação de teste funcional visual será feita sem execução em UI real.
