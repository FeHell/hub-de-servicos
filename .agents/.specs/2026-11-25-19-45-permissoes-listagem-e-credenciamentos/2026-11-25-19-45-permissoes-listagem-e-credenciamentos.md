# Permissões na pesquisa de usuários e gestão de credenciamentos

Solicitação: `2026-11-25-19-45-permissoes-listagem-e-credenciamentos`  
Criado em: 25/11/2026 19:45 — America/Sao_Paulo (UTC−03:00)  
Estado: **implementação realizada; validação automatizada parcialmente pendente**.

## Objetivo

Resolver a inconsistência que oculta permissões de alguns usuários, inclusive recém-criados após atribuição de perfil, e acrescentar uma tela administrativa de credenciamentos em **Cadastros** para pesquisar, editar, excluir e submeter à Stone os registros elegíveis.

## Escopo e regras

- Rastrear a listagem de permissões entre a gravação do perfil, a resposta de `/api/v1/admin/usuarios`, a atualização da página e a coluna da tabela. Corrigir a origem comprovada e apresentar permissões efetivas atuais, sem inventar acessos no frontend.
- Criar tela paginada de credenciamentos não excluídos, com filtros de nome do cliente e telefone, formulário completo e ações de editar/excluir/submeter.
- Proteger a tela e os endpoints com `PLATAFORMA_ADMINISTRAR`; realizar operações em nome do titular, mantendo autoria administrativa na auditoria.
- Preservar criptografia de dados, versionamento, confirmações e histórico de integração já existentes.
- Conforme confirmado pelo usuário, submissão à Stone permanece limitada aos casos elegíveis já suportados (Pessoa Física/trabalhador). Pessoa Jurídica pode ser consultada/editada, mas não será adicionada à integração.

## Estratégia e arquivos afetados

No frontend, os pontos de entrada incluem `src/app/router/menu.ts`, a listagem de usuários, e um novo módulo `src/modules/credenciamento/` com página, formulário, serviços e contratos. No backend, a proposta afeta `AdministracaoCredenciamentoController`, `CredenciamentoService`, `RecebedorStoneService`, `CredenciamentoRepository` e os contratos do módulo; os serviços/consultas administrativos de usuário só serão alterados se a análise confirmar que ali está a causa.

Como os dados pessoais do credenciamento estão criptografados, o plano propõe filtrar nome e telefone no backend após descriptografia controlada dos registros não excluídos, e devolver à tabela apenas um resumo. Nenhum índice com PII em texto claro está previsto. As mutações mantêm o titular do registro separado do administrador que atua.

## Riscos e impactos

- A causa da inconsistência da lista ainda precisa ser reproduzida e localizada; a correção não deve mascarar lacunas com dados presumidos no cliente.
- Filtrar dados criptografados pode exigir descriptografar cada registro ativo e ter custo proporcional ao volume. Se for necessária mudança estrutural para pesquisa eficiente, o plano deverá ser revisto antes de implementá-la.
- A nova tela permite acesso administrativo a dados pessoais e operações externas; autorização, `no-store`, auditoria, ambiente explícito e regras de tentativa serão mantidos.
- Edições concorrentes com o titular devem resultar em conflito por versão, sem sobrescrever alterações silenciosamente.

## Critérios de aceitação

- Permissões de um novo usuário com perfil ativo aparecem após criação/atribuição e em consultas posteriores.
- A tela lista todos os credenciamentos não excluídos, filtra por nome e telefone, e permite editar, excluir e submeter os elegíveis.
- Pessoa Jurídica não recebe ação de submissão; cadastro individual de trabalhador só pode ser enviado quando permitido pelo estado atual.
- Apenas administradores de plataforma acessam o conteúdo e as ações; as regras de criptografia, concorrência, confirmação e histórico permanecem preservadas.

## Resultado e validação

O diagnóstico confirmou que a consulta administrativa limitava permissões de plataforma aos usuários vinculados à aplicação administrativa. A atribuição de papel no fluxo público podia existir sem esse vínculo. A consulta foi corrigida para ler permissões ativas diretamente do catálogo e do usuário.

Foram implementados a pesquisa/edição administrativa de credenciamentos, as rotas protegidas, filtros, controle de versão, exclusão com preservação de histórico e submissão Stone dentro da elegibilidade atual.

- `npm run build`: passou.
- Teste de menu atualizado: 2 testes passaram.
- `mvn -DskipTests package`: passou e compilou os testes.
- Testes backend isolados de compatibilidade/valores: 9 passaram.
- A suíte frontend completa mantém três falhas em testes de usuário que dependem do campo de login atualmente comentado. A suíte backend sem PostgreSQL não concluiu devido à falha de anexação do agente Byte Buddy pelo Mockito.
- Testes PostgreSQL foram omitidos conforme instrução do usuário. A nova regressão PostgreSQL está compilada, mas não executada. Não houve integração real com a Stone.

A sequência e o estado de cada tarefa estão em [tasks.md](tasks.md); a estratégia e os riscos observados estão em [plan.md](plan.md), e os requisitos aprovados permanecem em [spec.md](spec.md).
