# Persistência das contratações de serviços e da oportunidade de trabalho

> A [especificação do monitor de serviços contratados](../2026-12-17-monitor-servicos-contratados/spec.md) complementa esta etapa com o município IBGE da oportunidade e a execução automática de PUSH. As exclusões de agendamento abaixo descrevem apenas a etapa inicial.

## Objetivo

Centralizar a oportunidade de trabalho da empresa empregadora e registrar individualmente cada serviço contratado (cada envio de push pago e cada período de banner pago), vinculando-os ao pagamento que os confirmou. O Android passa a coletar a jornada de trabalho no formulário de anúncio, separada dos horários de disparo de push, e o botão "Continuar para o pagamento" passa a exibir "Concluir". No cartão, a contratação persiste quando o backend reconhece o pagamento como `PAGO`. No PIX, a oportunidade é criada já na geração do QR Code, com os serviços `PENDENTE`, e a confirmação posterior (consulta ou webhook da Pagar.me) os promove para `PAGO`. O front administrativo (`hub-de-servicos-front`) ganha, no menu Marketing, uma pesquisa paginada de oportunidades e uma tela de detalhe com todas as informações persistidas do fluxo, incluindo o estorno administrativo de pagamentos `PAGO`.

## Regras de negócio

### Jornada de trabalho

1. A jornada é obrigatória: o anúncio exige ao menos uma jornada válida. O limite é de 31 jornadas por oportunidade.
2. Há duas modalidades, mutuamente exclusivas no formulário:
   - `DATA_ESPECIFICA`: data (obrigatória), horário de início (obrigatório) e horário de término (opcional). Exibe apenas esses campos.
   - `INTERVALO_DATAS`: data de início, data de término, horário de início e horário de término (todos obrigatórios). Exibe apenas esses campos. Os mesmos horários valem para todos os dias do intervalo.
3. Datas e horários seguem o fuso fixo `America/Sao_Paulo`, mesma convenção já usada por push e banner. O app valida usando essa zona, não o fuso do aparelho. O backend não aceita fuso enviado pelo cliente.
4. Validações no app e no backend:
   - campos obrigatórios conforme a modalidade e ausência de campos da outra modalidade;
   - data de término do intervalo maior ou igual à data de início;
   - horário de término diferente do horário de início (durações iguais são rejeitadas);
   - término menor que o início significa término no dia seguinte (jornada noturna, inclusive na data específica). Ex.: 22:00 às 02:00 termina no dia seguinte;
   - início (data de início + horário de início em `America/Sao_Paulo`) não pode ser anterior ao instante atual do backend, truncado ao minuto; no intervalo, valida-se o início do intervalo;
   - jornada idêntica a outra da mesma oportunidade (mesma modalidade, datas e horários) é rejeitada; sobreposições parciais são permitidas;
   - máximo de 31 jornadas.
5. A jornada de trabalho é independente das datas/horários de disparo das notificações (`datasPush`) e do início do banner. O formulário de push continua coletando seus próprios horários.
6. Não há cálculo de duração total, custo ou disponibilidade da jornada nesta atividade.

### Oportunidade de trabalho

7. Cada pagamento confirmado gera uma única oportunidade nova (não há reaproveitamento entre contratações).
8. A oportunidade pertence à empresa (`id_usuario`), à aplicação (`id_aplicacao`) e guarda um snapshot próprio de:
   - vagas selecionadas e vagas personalizadas no momento da contratação;
   - localização da vaga copiada do perfil da empresa no momento da confirmação (latitude, longitude e rótulo, quando presentes);
   - jornadas contratadas.
9. A oportunidade é a fonte única para push, banner e a futura leitura no menu lateral; os serviços contratados apenas a referenciam, sem duplicar vagas, localização ou jornadas por canal.

### Serviços contratados

10. Cada push pago gera um registro `PUSH` próprio, um para cada data/hora de push. O agendamento é a data/hora de push convertida de `America/Sao_Paulo` para instante; o término fica nulo.
11. Cada período de banner pago gera um registro `BANNER` próprio, com:
    - `inicio_em` = início do banner + (número do período − 1) × horas por período;
    - `fim_em` = `inicio_em` + horas por período;
    - horas por período obtidas do snapshot do pagamento (`horasPorPeriodoBanner`), não da configuração atual.
12. Cada registro de serviço contém: empresa (`id_usuario`), oportunidade, tipo (`PUSH`/`BANNER`), sequência determinística, agendamento (`inicio_em`/`fim_em`), valor individual em centavos, referência ao pagamento e situação do pagamento, situação de execução, data de criação e atualização.
13. O valor individual é copiado do snapshot do pagamento (`precoPushPorDataCentavos` ou `precoBannerPorPeriodoCentavos`). A soma dos serviços deve corresponder ao total pago. O backend recalcula e valida o total, como já faz hoje.
14. Sequência: pushes ordenados por data/hora (1..N) e períodos de banner numerados de 1 a N.
15. Situação do pagamento no registro: `PAGO` na criação por cartão; `PENDENTE` na criação antecipada do PIX (geração do QR Code), promovida para `PAGO` quando o backend reconhece o pagamento. O estorno administrativo grava `ESTORNADO` no pagamento e nos serviços. O domínio e a constraint do banco admitem `PENDENTE`, `PAGO` e `ESTORNADO` (migration `servico-contratado-pagamento-pendente.xml`).
16. Situação de execução inicial: `PENDENTE` em todos os serviços. `AGENDADO`, `EXECUTADO` e `CANCELADO` ficam modelados para atividades futuras.
17. Os dados de vagas e localização são copiados no momento da contratação e não mudam se o perfil da empresa for alterado depois.

### Pagamento e persistência

18. No cartão, a contratação é persistida somente quando o backend reconhece o pagamento como `PAGO`. No PIX, a oportunidade (vagas, jornadas, localização e serviços) é persistida já na geração do QR Code, na mesma transação do registro do pagamento, com os serviços `PENDENTE` — o PIX pode ser salvo e a tela fechada, e a notificação posterior do provedor apenas atualiza a situação. Cada nova geração de PIX cria a sua oportunidade; um pagamento PIX que não é confirmado (`EXPIRADO`, `CANCELADO`, `RECUSADO`, `ERRO`) mantém os serviços `PENDENTE`, visíveis no histórico administrativo, e nunca os promove a `PAGO`.
19. A atualização do pagamento para `PAGO` e a confirmação dos serviços ocorrem na mesma transação: se a oportunidade já existe (PIX antecipado), os serviços `PENDENTE` são promovidos a `PAGO`; se ainda não existe (cartão, ou PIX anterior a esta regra confirmado depois), oportunidade, vagas, jornadas e serviços são gravados já como `PAGO`. Se a gravação falhar, a transação é desfeita e o pagamento não é dado como concluído localmente; consulta posterior ou reenvio de webhook repete a confirmação e a gravação. Um pagamento confirmado pelo provedor não é perdido por falha local. Snapshot legado sem jornadas continua sem materializar oportunidade.
20. A operação é idempotente: repetição da consulta ou do webhook depois de persistida não cria nova oportunidade nem novos serviços. A proteção usa bloqueio por usuário, verificação de serviços já existentes pelo pagamento e índices únicos no banco.
21. O conteúdo do pedido (incluindo jornadas) continua sendo validado no app e no backend e participa do hash canônico de idempotência e do snapshot `dados_anuncio` de `pagamento_anuncio` e `pagamento_anuncio_pix`. Reuso da chave de idempotência com jornadas diferentes é rejeitado como hoje.
22. Pagamentos `PAGO` anteriores a esta atividade não possuem jornadas no snapshot e não são migrados nem geram contratação retroativa.
23. Push e banner continuam sendo o objeto pago; a contratação não dispara push, não cria agendador/job, não publica banner e não altera preços nem regras de monetização.

### Interface Android

24. A seção "Jornada de trabalho" aparece depois de "Tipo de vaga" e antes de "Divulgação da vaga", com lista das jornadas adicionadas, botão para adicionar (até 31) e remover.
25. O formulário de jornada exibe apenas os campos da modalidade escolhida. A mensagem de dica e o bloqueio do botão refletem a falta de jornada ou jornada inválida.
26. O texto do botão principal passa de "Continuar para o pagamento" para "Concluir", mantendo visual, posição e comportamento.
27. O rascunho local guarda as jornadas e as envia nos pedidos de cartão e PIX.
28. Em push e banner, o app sempre sugere data e horário 10 minutos no futuro (fuso `America/Sao_Paulo`, segundos e frações zerados):
    - ao ativar push ou banner sem valor escolhido, o primeiro valor sugerido é agora + 10 minutos;
    - ao adicionar uma nova data de push, o seletor abre sugerindo agora + 10 minutos;
    - ao abrir o seletor de início do banner com valor já escolhido, preserva a escolha atual; sem escolha, sugere agora + 10 minutos.
    A sugestão evita divergência de relógio e erros de "data no passado" no backend, mas não substitui nem relaxa a validação atual, que continua exigindo data/hora futura truncada ao minuto. Escolhas já existentes do usuário não são sobrescritas.

### Organização da tela "Encontrar trabalhador"

- A tela Android é um fluxo de três etapas, com progresso visível e acessível: **Trabalho**, **Divulgação** e **Pagamento**.
- **Trabalho** reúne categorias/vagas e a jornada de trabalho. A empresa pode revisar e remover jornadas; avançar exige ao menos uma jornada válida.
- **Divulgação** contém somente push e banner, seus horários, duração e valores. Avançar exige ao menos um canal selecionado e os dados obrigatórios daquele canal.
- **Pagamento** apresenta resumo conciso do anúncio, endereço/documento cadastral usado na cobrança, escolha de cartão ou PIX e o formulário/QR apropriado. O botão final é **Concluir** e só habilita quando os requisitos do método de pagamento estiverem atendidos.
- Cada etapa mostra apenas seus próprios campos. Há ações Voltar/Continuar, e a etapa atual é preservada ao abrir Meu Cadastro ou a tela de cartões e ao retornar.
- O rascunho completo (vagas, jornadas, divulgação, método e dados de pagamento já permitidos) permanece no estado existente; trocar de etapa não cria uma chamada de pagamento. Na etapa Pagamento, selecionar PIX cria a cobrança automaticamente quando jornada, divulgação, documento e endereço estiverem válidos; no cartão, a cobrança continua sendo solicitada em **Concluir**.
- O resumo do total e o estado pendente/erro do pagamento permanecem visíveis na etapa Pagamento; não duplicar um formulário completo em uma única tela longa.
- A navegação entre etapas segue acessível por TalkBack, com foco e rótulos compreensíveis; mudanças de etapa anunciam título/progresso e não dependem apenas de cor.
- O modal de adicionar jornada usa título centralizado em negrito, espaçamento interno confortável, cartões de seleção para modalidade (sem radio button) e um switch para o horário final opcional.
- A mudança de etapa desliza a concluída para a esquerda e a próxima entra pela direita; ao voltar, a direção se inverte. Se animações estiverem desativadas no Android, a troca ocorre sem animação.
- Antes de concluir, permitir alternar entre PIX e cartão quantas vezes for necessário. Cada toque explícito em PIX com os dados válidos gera uma nova chave e uma nova cobrança, mesmo quando já há um QR exibido. Ao sair da tentativa, remover o QR, o código e a referência anteriores da tela. Consultar pagamento e repetir o transporte da mesma requisição preservam a tentativa original.
- Ao criar outro PIX ou enviar uma cobrança no cartão, tentar cancelar em segundo plano o PIX anterior do mesmo usuário, aplicação e ambiente. Se a tentativa falhar ou ficar inconclusiva, deixar a Pagar.me expirá-lo. Preservar a confirmação de pagamentos, inclusive por webhook, e a proteção contra cobranças duplicadas de cartão já submetidas.
- Ao selecionar PIX na etapa Pagamento, criar a cobrança automaticamente se os dados obrigatórios estiverem válidos e exibir o QR assim que o backend retornar a cobrança. O app carrega a imagem por endpoint autenticado do backend, que consulta a Pagar.me com a credencial do ambiente global ativo; o app não baixa a imagem diretamente do provedor. O endpoint verifica o dono/aplicação da cobrança, retorna a imagem sem cache e nunca expõe a chave secreta. Se a imagem falhar, manter o código copia e cola e informar a falha. Se nenhum dado de QR estiver disponível ainda, mostrar estado explícito de processamento. Se faltarem dados, manter PIX selecionado e indicar as pendências sem chamar o backend; ao tocar novamente em PIX depois de corrigir os dados, tentar gerar a cobrança.

### Interface administrativa (`hub-de-servicos-front`)

29. O grupo de menu "Marketing" ganha o submenu "Oportunidades de trabalho". A tela inicial da entrada é a pesquisa paginada; o detalhe é rota interna da mesma entrada, com retorno preservando filtros e página.
30. A pesquisa segue o modelo paginado de `Cadastro/Usuários`: filtros aplicados refletidos na query string, página de tamanho 20, busca com proteção contra respostas fora de ordem, estados de carregamento/erro/vazio, botão "Limpar filtros", contagem total e paginação anterior/próxima.
31. Filtros da pesquisa:
    - empresa: texto livre que busca nome, login ou e-mail da empresa;
    - vaga: texto livre que busca no rótulo das vagas da oportunidade;
    - tipo de serviço: `PUSH` ou `BANNER`;
    - situação de execução: `PENDENTE`, `AGENDADO`, `EXECUTADO` ou `CANCELADO`;
    - modalidade da jornada: `DATA_ESPECIFICA` ou `INTERVALO_DATAS`;
    - período de criação: data inicial e data final (ambas opcionais, inclusivas, interpretadas em `America/Sao_Paulo`).
    Período com data inicial maior que a final é rejeitado no backend e no formulário.
32. A listagem exibe as informações mais relevantes da oportunidade: data da contratação, empresa, vagas, resumo da jornada (quantidade e modalidades), resumo dos serviços (quantidades de push e banner), valor total, situação de execução e ação "Detalhar".
33. A tela de detalhe exibe todas as informações persistidas do fluxo, sem expor segredos:
    - oportunidade: identificador, datas de criação/atualização, empresa (nome, login, e-mail e telefone), aplicação;
    - vagas (rótulo e se personalizada);
    - localização copiada do perfil (latitude, longitude e rótulo), quando existente;
    - jornadas (modalidade, datas, horários e data de criação);
    - serviços individualmente (tipo, sequência, início/fim do agendamento, valor em centavos, situação do pagamento, situação de execução, criação/atualização);
    - pagamento completo: forma (`CARTAO`/`PIX`), identificador, ambiente, status, valor total, preços unitários de push e banner, recebedor da plataforma, mensagem, criação/atualização e dados específicos do cartão (customer, cartão, bandeira, últimos quatro, pedido e status no provedor) ou do PIX (pedidos/cobrança/transação, end-to-end, status no provedor, expiração, QR Code, URL do QR e último evento) — QR/código em seção recolhível.
    O JSON bruto `dados_anuncio` não é exibido, pois seus dados úteis já estão normalizados; documento de pagador PIX não é persistido nem exibido.
34. Apenas usuários com a permissão `PLATAFORMA_ADMINISTRAR` (mesma do menu Marketing) acessam a pesquisa e o detalhe. Acesso negado redireciona/mostra erro como nas demais telas administrativas.
35. O front consome endpoints administrativos dedicados, paginados e sem cache; não reutiliza os endpoints autenticados do app Android. Datas/horas são exibidas em `America/Sao_Paulo` e valores em reais no padrão brasileiro, sem novas dependências no front.
36. Testes unitários do front (Vitest) cobrem filtros/URL/paginação, estados da pesquisa e renderização do detalhe; o backend cobre paginação, filtros, ordenação, isolamento de permissão e contrato do detalhe.
37. O detalhe administrativo oferece **Estornar pagamento** somente quando o pagamento está `PAGO`. A ação pede confirmação em diálogo acessível, chama o backend e só reflete o sucesso após a resposta; falha do provedor mantém o pagamento `PAGO` e exibe erro recuperável no diálogo.
38. O estorno administrativo executa `DELETE /charges/{id}` da Pagar.me Core v5 (o estorno é o cancelamento de uma cobrança paga; sem `amount`, vale o total). Para o PIX usa a cobrança persistida (consultando o pedido se necessário); para o cartão, consulta o pedido para obter a cobrança. Só é considerado concluído quando o provedor retorna a cobrança cancelada/transação `refunded` ou `pending_refund`. Em seguida, pagamento e serviços são marcados `ESTORNADO` localmente. O ambiente é sempre o global `DEV_MODE`: se o ambiente do pagamento divergir do global ou da conta ativa, o estorno é recusado (409) sem chamar o provedor e sem trocar o modo global.

## Modelo de dados

Nova migration Liquibase `anuncio/oportunidade-servicos-contratados.xml`, incluída no `db.changelog-master.xml` após a migration PIX. Todas as tabelas em `hub_de_servicos/public`. A migration `anuncio/servico-contratado-pagamento-pendente.xml`, incluída em seguida no changelog master, amplia a constraint `ck_servico_contratado_situacao_pagamento` para aceitar `PENDENTE` além de `PAGO` e `ESTORNADO`.

### `oportunidade_trabalho`

| Coluna | Tipo | Regras |
| --- | --- | --- |
| `id` | UUID | PK |
| `id_usuario` | UUID | NOT NULL, FK `usuario(id)` |
| `id_aplicacao` | UUID | NOT NULL, FK `aplicacao(id)` |
| `localizacao_latitude` | NUMERIC(9,6) | NULL |
| `localizacao_longitude` | NUMERIC(9,6) | NULL |
| `localizacao_rotulo` | VARCHAR(200) | NULL |
| `criado_em` | TIMESTAMPTZ | NOT NULL |
| `atualizado_em` | TIMESTAMPTZ | NOT NULL |

- Check `ck_oportunidade_trabalho_localizacao`: latitude e longitude ambas nulas ou ambas preenchidas, com faixas válidas (`-90..90` e `-180..180`).
- Unique `uk_oportunidade_trabalho_id_usuario (id, id_usuario)` para a FK composta dos serviços.
- Índice `ix_oportunidade_trabalho_usuario_criado (id_usuario, criado_em DESC)`.

### `oportunidade_vaga`

| Coluna | Tipo | Regras |
| --- | --- | --- |
| `id` | UUID | PK |
| `id_oportunidade` | UUID | NOT NULL, FK `oportunidade_trabalho(id)` |
| `rotulo` | VARCHAR(40) | NOT NULL, normalizado (trim e espaços colapsados) |
| `personalizada` | BOOLEAN | NOT NULL |
| `ordem` | SMALLINT | NOT NULL, `>= 0` |

- Unique `uk_oportunidade_vaga_rotulo (id_oportunidade, rotulo)`; o backend também rejeita duplicidade sem diferenciar maiúsculas/minúsculas.

### `oportunidade_jornada`

| Coluna | Tipo | Regras |
| --- | --- | --- |
| `id` | UUID | PK |
| `id_oportunidade` | UUID | NOT NULL, FK `oportunidade_trabalho(id)` |
| `modalidade` | VARCHAR(20) | NOT NULL, `DATA_ESPECIFICA` ou `INTERVALO_DATAS` |
| `data_inicio` | DATE | NOT NULL (data específica ou início do intervalo) |
| `data_fim` | DATE | NULL apenas em `DATA_ESPECIFICA`; em intervalo, NOT NULL e `>= data_inicio` |
| `hora_inicio` | TIME | NOT NULL |
| `hora_fim` | TIME | NULL permitido apenas em `DATA_ESPECIFICA`; quando presente, diferente de `hora_inicio` |
| `chave_jornada` | CHAR(64) | NOT NULL; SHA-256 da representação canônica usada para unicidade |
| `criado_em` | TIMESTAMPTZ | NOT NULL |

- Checks:
  - `ck_oportunidade_jornada_modalidade`: coerência entre modalidade, `data_fim` e `hora_fim` obrigatório no intervalo;
  - `ck_oportunidade_jornada_horario`: `hora_fim IS NULL OR hora_fim <> hora_inicio`.
- Unique `uk_oportunidade_jornada_chave (id_oportunidade, chave_jornada)` — rejeita duplicata exata e funciona no PostgreSQL 12 local (sem `NULLS NOT DISTINCT`).

### `servico_contratado`

| Coluna | Tipo | Regras |
| --- | --- | --- |
| `id` | UUID | PK |
| `id_oportunidade` | UUID | NOT NULL |
| `id_usuario` | UUID | NOT NULL (empresa) |
| `tipo_servico` | VARCHAR(20) | NOT NULL, `PUSH` ou `BANNER` |
| `sequencia` | SMALLINT | NOT NULL, `>= 1` |
| `id_pagamento_anuncio` | UUID | NULL, FK `pagamento_anuncio(id)` |
| `id_pagamento_anuncio_pix` | UUID | NULL, FK `pagamento_anuncio_pix(id)` |
| `valor_centavos` | BIGINT | NOT NULL, `> 0` |
| `situacao_pagamento` | VARCHAR(24) | NOT NULL; `PENDENTE` (PIX na geração do QR Code), `PAGO` ou `ESTORNADO` |
| `situacao_execucao` | VARCHAR(20) | NOT NULL, `PENDENTE`/`AGENDADO`/`EXECUTADO`/`CANCELADO` |
| `inicio_em` | TIMESTAMPTZ | NOT NULL (push ou início do período do banner) |
| `fim_em` | TIMESTAMPTZ | NULL para `PUSH`; NOT NULL e maior que `inicio_em` para `BANNER` |
| `criado_em` | TIMESTAMPTZ | NOT NULL |
| `atualizado_em` | TIMESTAMPTZ | NOT NULL |

- FK composta `fk_servico_contratado_oportunidade_usuario (id_oportunidade, id_usuario)` para `oportunidade_trabalho(id, id_usuario)`, garantindo que a empresa do serviço é a mesma da oportunidade.
- Check `ck_servico_contratado_pagamento_unico`: exatamente uma das duas FKs de pagamento preenchida.
- Check `ck_servico_contratado_agendamento`: coerência entre tipo de serviço e `fim_em`.
- Índices únicos parciais para idempotência:
  - `ux_servico_contratado_pagamento_cartao (id_pagamento_anuncio, tipo_servico, sequencia) WHERE id_pagamento_anuncio IS NOT NULL`;
  - `ux_servico_contratado_pagamento_pix (id_pagamento_anuncio_pix, tipo_servico, sequencia) WHERE id_pagamento_anuncio_pix IS NOT NULL`.
- Índices `ix_servico_contratado_oportunidade (id_oportunidade)` e `ix_servico_contratado_usuario_criado (id_usuario, criado_em DESC)`.

## Contrato da API

### Pedido de pagamento (cartão e PIX)

`POST /api/v1/app/anuncios/pagamentos` e `POST /api/v1/app/anuncios/pagamentos/pix` passam a receber, além dos campos atuais, `jornadas`:

```json
{
  "jornadas": [
    {
      "modalidade": "DATA_ESPECIFICA",
      "dataInicio": "2026-12-20",
      "dataFim": null,
      "horaInicio": "18:00",
      "horaFim": "23:00"
    },
    {
      "modalidade": "INTERVALO_DATAS",
      "dataInicio": "2026-12-22",
      "dataFim": "2026-12-26",
      "horaInicio": "18:00",
      "horaFim": "02:00"
    }
  ]
}
```

- `jornadas` é obrigatório, com 1 a 31 itens, sem `null`.
- `DATA_ESPECIFICA`: `dataInicio` e `horaInicio` obrigatórios; `dataFim` deve ser nulo; `horaFim` opcional.
- `INTERVALO_DATAS`: `dataInicio`, `dataFim`, `horaInicio` e `horaFim` obrigatórios; `dataFim >= dataInicio`; `horaFim != horaInicio`.
- Respostas atuais de criação/consulta de pagamento permanecem inalteradas.

### Leitura da oportunidade

- `GET /api/v1/app/oportunidades`: lista as oportunidades da empresa autenticada e da aplicação do token, mais recentes primeiro, com `id`, `criadoEm`, `vagas`, `localizacaoRotulo` e `quantidadeServicos`.
- `GET /api/v1/app/oportunidades/{id}`: detalhe com `id`, `criadoEm`, `atualizadoEm`, `vagas` (`rotulo`, `personalizada`), `localizacao` (`latitude`, `longitude`, `rotulo` ou nulo), `jornadas` (`modalidade`, `dataInicio`, `dataFim`, `horaInicio`, `horaFim`), `servicos` (`id`, `tipoServico`, `sequencia`, `inicioEm`, `fimEm`, `valorCentavos`, `situacaoPagamento`, `situacaoExecucao`, pagamento com forma `CARTAO`/`PIX`, `id` e status, e `criadoEm`).
- Acesso restrito a contas `EMPRESA`; oportunidade de outro usuário ou aplicação retorna 404.
- O app Android não consome esses endpoints nesta atividade (menu lateral fora do escopo).

### API administrativa (`hub-de-servicos-front`)

- `GET /api/v1/admin/marketing/oportunidades`: pesquisa paginada, restrita a `PLATAFORMA_ADMINISTRAR`, com `Cache-Control: no-store`.
  - Parâmetros: `pagina` (padrão 0), `tamanho` (padrão 20, 1 a 100), `empresa` (texto), `vaga` (texto), `tipoServico` (`PUSH`/`BANNER`), `situacaoExecucao`, `modalidade`, `criadoDe` (`YYYY-MM-DD`) e `criadoAte` (`YYYY-MM-DD`).
  - Ordenação: `criadoEm` decrescente, com `id` como desempate.
  - Resposta `PaginaBean` com itens: `id`, `criadoEm`, `empresa` (`id`, `nome`, `login`, `email`), `vagas` (rótulos), `quantidadeJornadas`, `modalidadesJornada`, `quantidadePush`, `quantidadeBanner`, `valorTotalCentavos` e `situacaoExecucao` agregada (`PENDENTE`, `AGENDADO`, `EXECUTADO`, `CANCELADO` ou `MISTA` quando houver serviços em situações diferentes).
  - Datas `criadoDe`/`criadoAte` são inclusivas em `America/Sao_Paulo` (início do dia até o fim do dia) e convertidas para instantes na consulta. Período inválido retorna 400.
- `GET /api/v1/admin/marketing/oportunidades/{id}`: detalhe completo, com `Cache-Control: no-store` e 404 se não existir, contendo:
  - `id`, `criadoEm`, `atualizadoEm`;
  - `empresa` (`id`, `nome`, `login`, `email`, `telefone`);
  - `aplicacao` (`id`, `slug`, `nome`);
  - `vagas` (`rotulo`, `personalizada`);
  - `localizacao` (`latitude`, `longitude`, `rotulo`) ou nulo;
  - `jornadas` (`id`, `modalidade`, `dataInicio`, `dataFim`, `horaInicio`, `horaFim`, `criadoEm`);
  - `servicos` (`id`, `tipoServico`, `sequencia`, `inicioEm`, `fimEm`, `valorCentavos`, `situacaoPagamento`, `situacaoExecucao`, `criadoEm`, `atualizadoEm`);
  - `pagamento`: `forma`, `id`, `ambiente`, `status`, `valorCentavos`, `precoPushCentavos`, `precoBannerCentavos`, `idRecebedorPlataforma`, `mensagem`, `criadoEm`, `atualizadoEm`, `cartao` (dados persistidos do cartão e pedido) ou `pix` (dados persistidos do PIX, QR Code, URL e último evento).
- `POST /api/v1/admin/marketing/oportunidades/{id}/estorno`: restrito a `PLATAFORMA_ADMINISTRAR`, com `Cache-Control: no-store`. Estorna o pagamento vinculado quando ele está `PAGO` (409 nos demais casos, inclusive divergência do ambiente global `DEV_MODE`; 502 se o provedor não confirmar) e retorna o detalhe atualizado, com pagamento e serviços `ESTORNADO`. Inexistente retorna 404.

## Critérios de aceite

- Migration criada, incluída no changelog master, validada e aplicada somente em `hub_de_servicos/public`; backend inicia com `ddl-auto=validate` e Liquibase habilitado (ou desabilitado somente na validação posterior, conforme AGENTS.md).
- Entidades, repositórios, enums e mapeamento explícito correspondem ao schema, e o teste de mapeamento é atualizado.
- Validação da jornada idêntica no app e no backend, com mensagens claras e bloqueio do botão "Concluir".
- Formulário modal exibe somente os campos da modalidade escolhida, com término opcional apenas na data específica e lista de até 31 jornadas.
- Rascunho, payload de cartão e payload PIX incluem jornadas; hash e snapshot incluem jornadas de forma canônica.
- Pagamento `PAGO` por cartão e por PIX persiste uma oportunidade, suas vagas, jornadas e um serviço por push pago e por período de banner pago, com valores e agendamentos corretos.
- A geração do QR Code PIX já persiste a oportunidade com os serviços `PENDENTE`; a confirmação posterior os promove a `PAGO` sem duplicar registros, inclusive na repetição do webhook.
- Pagamento não aprovado não cria registros (no cartão); falha de gravação desfaz a confirmação local; repetição não duplica.
- Estorno administrativo só é oferecido/executado para pagamento `PAGO`, confirma o estorno no provedor e marca pagamento e serviços como `ESTORNADO`; divergência de ambiente global recusa sem chamar o provedor.
- Oportunidade lida por lista e detalhe respeita usuário, aplicação e papel `EMPRESA`.
- Endpoints administrativos paginam, filtram, ordenam e detalham as oportunidades persistidas, restritos a `PLATAFORMA_ADMINISTRAR`, sem cache e sem misturar com os endpoints do app.
- No front, "Marketing" exibe o submenu "Oportunidades de trabalho"; a pesquisa aplica os filtros na URL, pagina no modelo de `Usuários`, mostra as colunas acordadas e abre o detalhe com todas as seções persistidas, preservando filtros ao voltar.
- Botão exibe "Concluir" sem mudança de visual, posição ou comportamento.
- Builds, testes unitários, testes de integração PostgreSQL e testes do front aplicáveis executados e registrados em `validation.md`.

## Decisões confirmadas com o responsável

- Intervalo de datas com os mesmos horários para todos os dias.
- Datas/horários no passado bloqueados no app e no backend.
- Fuso fixo `America/Sao_Paulo`.
- Término menor que o início termina no dia seguinte; horários iguais rejeitados.
- Persistência na confirmação do pagamento, na mesma transação. No PIX, a oportunidade é criada já na geração do QR Code com serviços `PENDENTE`, promovidos na confirmação pelo webhook/consulta.
- Estorno administrativo de pagamento `PAGO` no detalhe da oportunidade, com confirmação no provedor Pagar.me e espelho local `ESTORNADO`, sempre no ambiente global `DEV_MODE`.
- Um registro de serviço por período de banner e por data de push.
- Uma oportunidade nova por contratação.
- Várias jornadas por oportunidade, até 31; duplicata exata rejeitada; ao menos uma obrigatória.
- Término obrigatório no intervalo e opcional na data específica.
- Vagas e localização copiadas para a oportunidade.
- Serviço referencia o pagamento por cartão ou PIX com duas FKs e constraint de exclusividade.
- Situações de execução: `PENDENTE`, `AGENDADO`, `EXECUTADO`, `CANCELADO`; inicial `PENDENTE`.
- Endpoints de lista e detalhe da oportunidade incluídos; menu lateral do app Android fora do escopo.
- Seção de jornada depois das vagas e antes da divulgação.
- Push e banner sempre sugeridos para 10 minutos no futuro em `America/Sao_Paulo`, sem alterar a validação do backend nem sobrescrever escolhas existentes.
- Front administrativo: submenu "Oportunidades de trabalho" em Marketing, iniciando pela pesquisa paginada no modelo de `Cadastro/Usuários`.
- Filtros administrativos: empresa, vaga, tipo de serviço, situação de execução, modalidade da jornada e período de criação.
- Colunas da listagem administrativa: data da contratação, empresa, vagas, resumo da jornada, resumo dos serviços, valor total, situação de execução e ação de detalhar.
- Detalhe administrativo com todos os dados persistidos do fluxo, incluindo dados do pagamento e QR/código PIX em seção recolhível, sem exibir o JSON bruto `dados_anuncio`.

## Fora desta etapa

- Disparo efetivo de push, agendador/scheduler, publicação de banner e qualquer execução dos serviços.
- Menu lateral do app Android e qualquer tela Android de leitura das oportunidades.
- Edição, exclusão ou cancelamento de oportunidades/serviços na tela administrativa (somente pesquisa, detalhe e o estorno de pagamento da regra 37).
- Novos canais, novos serviços, alteração de preços ou novas regras de monetização.
- Backfill de pagamentos antigos sem jornadas.
- Notificação, e-mail ou comprovante de contratação.
