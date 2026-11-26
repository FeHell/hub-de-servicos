# Centralização das referências do agente

Solicitação: `2026-11-25-19-08-centralizacao-referencias-agentes`  
Criado em: 25/11/2026 19:08 — America/Sao_Paulo (UTC−03:00)  
Estado: **implementado e conferido**.

## Objetivo

Criar `.agents/` na raiz do projeto e centralizar nela o arquivo de instruções e o histórico de especificações. A pedido confirmado pelo usuário, foi mantido um `AGENTS.md` curto na raiz apontando para o arquivo completo, preservando a descoberta automática de instruções pelo Codex.

## Escopo e regras

- Transferir o conteúdo atual de `AGENTS.md` para `.agents/AGENTS.md` sem alterar suas convenções.
- Manter `AGENTS.md` na raiz como apontador para o arquivo centralizado.
- Transferir `.specs/` inteira para `.agents/.specs/`, mantendo os documentos históricos intactos.
- Ajustar links e referências nos README(s) e documentos afetados.
- Não alterar código de aplicação, nem modificar o conteúdo substantivo de instruções ou planejamentos.

## Estratégia e arquivos afetados

O conteúdo completo de instruções está em `.agents/AGENTS.md`; `AGENTS.md` na raiz é um apontador curto para manter a descoberta automática. A árvore `.specs/` foi movida integralmente para `.agents/.specs/`. Os READMEs e referências documentais afetadas foram atualizados.

## Sequência de atividades

1. Inventariar os arquivos e o estado atual.
2. Transferir as instruções completas e criar o apontador na raiz.
3. Transferir integralmente `.specs/` para `.agents/.specs/`.
4. Atualizar links e referências documentais.
5. Conferir conteúdo, caminhos, diff e ausência de perdas.

## Impactos e riscos

A localização usada para planos futuros mudou de `.specs/` para `.agents/.specs/`. O apontador raiz mantém a entrada de instruções. As buscas de referências foram concluídas sem encontrar caminhos operacionais antigos. Não houve impacto em execução, build ou banco de dados.

## Critérios de aceitação

- O conteúdo integral das instruções está em `.agents/AGENTS.md` e a raiz aponta para ele.
- Todo o histórico de `.specs/` foi preservado sob `.agents/.specs/`.
- README(s) e referências internas usam os caminhos atualizados.
- O diff contém apenas a reorganização documental aprovada.

## Documentos complementares

- [Especificação](spec.md)
- [Plano técnico](plan.md)
- [Lista de tarefas](tasks.md)

## Resultado e validação

O arquivo completo foi comparado com a versão original em `HEAD`; as diferenças são as atualizações previstas dos caminhos `.specs/` e uma quebra de linha final. Os quatro documentos históricos anteriores permanecem presentes, e `.specs/` deixou de existir na raiz. A busca por referências de uso antigo foi concluída. Não foram executados testes ou builds porque a mudança é exclusivamente documental.

**Implementação concluída conforme o planejamento aprovado.**
