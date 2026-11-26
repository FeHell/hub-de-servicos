# Especificação — centralização das referências do agente

## Objetivo

Centralizar as instruções permanentes do projeto e os documentos de planejamento sob `.agents/`, mantendo a descoberta automática das instruções pelo Codex e preservando o histórico existente.

## Requisitos funcionais

- Criar `.agents/` na raiz do projeto.
- Mover o conteúdo integral do atual `AGENTS.md` para `.agents/AGENTS.md`.
- Manter um `AGENTS.md` curto na raiz que direcione para `.agents/AGENTS.md`, conforme preferência confirmada pelo usuário.
- Mover a pasta `.specs/` existente, incluindo todos os planejamentos, para `.agents/.specs/`.
- Atualizar referências documentais aos caminhos antigos em README e nos documentos movidos, preservando o conteúdo e o histórico dos planejamentos.
- Apresentar `.agents/` como referência das atividades do projeto.

## Requisitos não funcionais e regras

- Não alterar as convenções e exceções registradas no conteúdo atual de `AGENTS.md`.
- Não perder, reescrever ou sobrescrever nenhum dos quatro documentos já existentes em `.specs/`.
- Manter os links e caminhos de leitura compreensíveis após a movimentação.
- Não introduzir dependências nem alterar código de aplicação.
- Preservar a compatibilidade com a descoberta de instruções pelo arquivo `AGENTS.md` na raiz.

## Escopo

- Criar `.agents/AGENTS.md` e o apontador `AGENTS.md` da raiz.
- Relocar `.specs/` para `.agents/.specs/`.
- Atualizar os README(s) que apontam para `AGENTS.md` ou `.specs/` e referências internas diretamente afetadas.

## Fora de escopo

- Alterar regras de desenvolvimento, convenções técnicas ou os conteúdos substantivos dos planejamentos existentes.
- Alterar código de frontend, backend ou Android.
- Executar testes, builds ou migrações de banco, pois não há código de aplicação afetado.

## Critérios de aceitação

- `.agents/AGENTS.md` contém integralmente as instruções atualmente existentes em `AGENTS.md`.
- O `AGENTS.md` da raiz aponta de forma clara para `.agents/AGENTS.md` e não duplica nem contradiz as instruções completas.
- Todo o histórico antes localizado em `.specs/` existe em `.agents/.specs/` sem perda de arquivos ou conteúdo.
- Os README(s) e referências internas apontam para os novos caminhos.
- O repositório não conserva uma segunda cópia ativa do histórico em `.specs/` na raiz.
