# Tarefas — permissões na listagem e gestão de credenciamentos

- [x] Reproduzir a divergência pela consulta: `permissoesDaPlataforma` dependia do vínculo à aplicação administrativa, ausente para usuários que escolheram perfil no fluxo público.
- [x] Adicionar teste de regressão que cria usuário e seleciona Empresa/Trabalhador antes de consultar a lista; teste PostgreSQL compilado, não executado conforme restrição do usuário.
- [x] Corrigir a consulta de permissões efetivas sem inferência no cliente e sem alterar o contrato da API.
- [x] Definir DTOs e endpoints administrativos de pesquisa paginada, detalhe, edição, exclusão e submissão elegível.
- [x] Implementar autorização administrativa, titular/ator distintos, auditoria, `no-store`, descriptografia contextual, filtros e exclusão lógica/física conforme histórico.
- [x] Reutilizar versão, confirmação de alterações submetidas e regras de tentativas Stone; manter intactos os endpoints do titular.
- [ ] Cobrir em testes backend autorização negada, operações, concorrência, histórico e submissão simulada. A regressão de permissões foi adicionada; cobertura das demais regras permanece pendente.
- [x] Criar contratos e serviços TypeScript para os endpoints administrativos.
- [x] Adicionar rota e item Credenciamento sob `PLATAFORMA_ADMINISTRAR`.
- [x] Criar pesquisa responsiva com filtros, estados, paginação, resumo e ações.
- [x] Criar formulário PF/PJ com dados existentes, validação do contrato, envio e conflitos de versão.
- [x] Criar confirmações de exclusão e submissão com ambiente visível, sem exibir credenciais; PJ não possui ação de envio.
- [ ] Cobrir frontend com testes de busca, filtros, paginação, estados, formulário e ações. Cobertura dedicada da nova tela permanece pendente.
- [ ] Executar todos os testes pertinentes. Builds passaram; testes PostgreSQL não foram executados conforme instrução. Testes não PostgreSQL foram tentados e tiveram falha ambiental do Mockito/Byte Buddy; a suíte frontend registrou três falhas preexistentes no formulário de usuários.
- [x] Conferir critérios, diff e documentos, registrando limitações de validação.

## Validação realizada

- `npm run build` (frontend): sucesso.
- `npx vitest run src/components/navigation/MenuLateral.test.ts`: 2 testes passaram.
- `npm test` (frontend): 51 passaram e 4 falharam antes da atualização do fixture do menu; a falha do menu foi corrigida e validada isoladamente. Permanecem três falhas em `UsuarioFormulario.test.ts`, que tentam localizar `#usuario-form-login`, atualmente comentado no componente.
- `mvn -DskipTests package` (backend): sucesso; compilou código principal e testes, sem executá-los.
- `mvn -Dtest=ContratosCompatibilidadeTest,ValoresImutaveisTest test` (backend): 9 testes passaram.
- `mvn -Dtest='!**/*PostgresTest' test` (backend): 72 testes iniciados, mas execução falhou em 45 erros quando Mockito não conseguiu anexar o agente Byte Buddy à JVM. Nenhuma classe `*PostgresTest` foi executada.
- Nenhum teste que grava no PostgreSQL foi executado. Nenhuma chamada real à Stone foi feita.
