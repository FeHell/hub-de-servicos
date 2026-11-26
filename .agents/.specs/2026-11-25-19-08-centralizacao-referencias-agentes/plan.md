# Plano — centralização das referências do agente

## Estratégia técnica

Usar movimentações de arquivos preservando o conteúdo e o histórico Git: criar `.agents/AGENTS.md` a partir do `AGENTS.md` atual e deixar na raiz um apontador breve para manter a descoberta automática das instruções. Mover a árvore `.specs/` inteira para `.agents/.specs/`, sem selecionar ou descartar planejamentos. Ajustar links e menções nos READMEs e nos documentos cujo caminho referenciado muda.

## Arquitetura e componentes envolvidos

Não há alteração de arquitetura da aplicação. A mudança é documental e de organização do repositório:

- Instruções do projeto: `AGENTS.md` (raiz) e novo `.agents/AGENTS.md`.
- Histórico de planejamento: `.specs/**` para `.agents/.specs/**`.
- Índice e instruções de planejamento: `README.md` e `hub-de-servicos-backend/README.md`.
- Menções a caminho nos documentos existentes de planejamento, inclusive o plano Java de 24/11/2026.

## Dependências e impacto

- O Codex continua encontrando instruções no arquivo de raiz; o arquivo completo passa a ter endereço centralizado em `.agents/AGENTS.md`.
- A convenção de novos planejamentos passa a usar `.agents/.specs/aaaa-mm-dd-hh-mm-breve-descricao/`.
- Leitores do README e dos documentos anteriores precisam encontrar os links atualizados.
- O conteúdo das regras e decisões anteriores permanece inalterado; somente referências de caminho são ajustadas quando necessário.

## Riscos e mitigação

- **Perda de histórico na movimentação:** conferir a lista e a quantidade de arquivos antes e depois, além do conteúdo dos documentos.
- **Referências quebradas:** buscar menções a `AGENTS.md` e `.specs/` em arquivos versionados e conferir links após a atualização.
- **Instruções deixarem de ser carregadas automaticamente:** manter o `AGENTS.md` de raiz como apontador explícito, decisão confirmada pelo usuário.
- **Conflito de identificador de planejamento:** identificador desta solicitação reservado como `2026-11-25-19-08-centralizacao-referencias-agentes`; não havia pasta com esse nome ao planejar.

## Decisões técnicas

- Nome do documento completo: `.agents/AGENTS.md` (capitalização convencional `AGENTS.md`).
- O arquivo-raiz `AGENTS.md` será mantido como apontador, conforme escolha do usuário.
- A pasta histórica será relocada como `.agents/.specs/`, preservando nomes e estrutura dos diretórios internos.
- Não criar uma nova regra de ignore para `.agents/`; o diretório deverá permanecer versionável como documentação do projeto.

## Implementação e validação

**Executado após aprovação explícita.** O conteúdo completo foi transferido para `.agents/AGENTS.md`, com apenas as referências operacionais de `.specs/` atualizadas para `.agents/.specs/`; o `AGENTS.md` da raiz agora aponta para o documento central. Os quatro documentos históricos existentes foram preservados em `.agents/.specs/`, e os README(s) e a referência de identificador no planejamento Java foram atualizados.

Validação: o inventário mostrou quatro documentos históricos antes e quatro depois; `.specs/` não existe mais na raiz. A comparação com `HEAD:AGENTS.md` indicou apenas as quatro substituições de caminho esperadas e a inclusão de newline final. As buscas não encontraram referências operacionais remanescentes ao caminho antigo. Não foram executados builds ou testes, pois não há código executável afetado.
