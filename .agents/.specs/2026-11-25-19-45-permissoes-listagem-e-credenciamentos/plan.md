# Plano — permissões na listagem e gestão de credenciamentos

## Estratégia técnica

### Permissões

Rastrear a resposta de `/api/v1/admin/usuarios` desde a consulta agrupadora do backend até `UsuariosPesquisa.vue`, com atenção a concessões `PLATAFORMA_EMPRESA`/`PLATAFORMA_TRABALHADOR`, perfis de aplicação, criação de usuário, navegação de retorno e atualização da listagem. A API já declara `permissoes` efetivas e a pesquisa já pede dados novos com `cache: no-store`; portanto, a correção deve ser feita na camada comprovada como origem da divergência, sem adicionar permissões locais estimadas no frontend.

Preservar a semântica de acesso efetivo ativo. Acrescentar cenários de regressão que criem um usuário com perfil de negócio e confirmem a resposta da pesquisa imediatamente após a criação e em uma consulta subsequente. Verificar também que uma permissão removida/inativa não permaneça visível como efetiva.

### Gestão de credenciamentos

Adicionar um módulo Vue de pesquisa/edição ao grupo `Cadastros`. A tela usará componentes UI e serviços existentes, paginação, filtros de nome/telefone, resumo do estado da integração e uma confirmação antes de excluir ou iniciar uma submissão externa.

Estender o módulo backend `credenciamento` com endpoints administrativos protegidos por `PLATAFORMA_ADMINISTRAR` para pesquisa paginada, detalhe, atualização, exclusão e submissão em nome do titular. Reutilizar a descriptografia, validação, comparação, controle de versão, auditoria e fluxo de tentativas/estados já existentes. O envio externo deverá continuar isolado pela mesma estratégia transacional de `RecebedorStoneService`; a identidade administrativa deve ser auditada como ator, enquanto o titular permanece proprietário e contexto criptográfico dos dados.

Os campos usados na pesquisa e exibidos na lista vêm de `dados_protegidos`, hoje armazenado cifrado. A proposta inicial é ler somente cadastros não excluídos e descriptografar no serviço para filtrar e montar um DTO de resumo; aplicar paginação após o filtro para não expor conteúdo completo. Nenhum índice em texto claro será introduzido. O custo de descriptografar registros no servidor é um risco a medir com o volume real; se exigir mudança de schema ou índice derivado, atualizar o plano antes dessa mudança.

### Submissão Stone

Expor ação administrativa apenas quando modalidade, perfil e estado forem elegíveis no fluxo atual. A confirmação deve indicar o ambiente selecionado (`DEV` ou `PROD`) e o cadastro submetido. Reutilizar as mesmas salvaguardas de idempotência/reconciliação: uma tentativa externa inconclusiva não autoriza repetição automática. Pessoa Jurídica permanece em rascunho/edição, conforme decisão do usuário.

## Componentes e arquivos afetados

### Frontend

- `hub-de-servicos-front/src/app/router/menu.ts` — novo item de Cadastros e rotas internas.
- Novo módulo `hub-de-servicos-front/src/modules/credenciamento/` — contratos, cliente API, pesquisa, formulário de edição, confirmação e testes de interface.
- `hub-de-servicos-front/src/modules/usuarios/pages/UsuariosPesquisa.vue` e/ou `composables/usePesquisaUsuarios.ts` — correção após identificação do ponto de divergência.
- `hub-de-servicos-front/src/modules/usuarios` — eventual ajuste de contrato/atualização e teste da sincronização, se o diagnóstico apontar para esse fluxo.
- Componentes reutilizados: `BotaoBase`, `CabecalhoPagina`, `CampoTexto`, `CampoSelecao`, `DialogoBase`, `IconeBase`; cliente HTTP de `src/services` e tokens de `src/styles`.

### Backend

- `controller/administracao/AdministracaoCredenciamentoController.java`.
- `service/credenciamento/CredenciamentoService.java` e `RecebedorStoneService.java`.
- `repository/credenciamento/CredenciamentoRepository.java`.
- `dto/credenciamento/ContratosCredenciamento.java` ou contrato administrativo específico no pacote `dto.credenciamento`.
- `service/administracao/AdministracaoPlataformaService.java` e `repository/administracao/ConsultaUsuariosRepository.java`, somente se o diagnóstico das permissões apontar para esses componentes.
- Suítes existentes `controller/administracao/AdministracaoPostgresTest.java` e `service/credenciamento/PagarmeRecebedorTest.java`, além dos testes do frontend afetados.
- Liquibase apenas se a solução validada exigir alteração estrutural; nenhuma migração está prevista na proposta inicial.

## Dependências e impactos

- A pesquisa administrativa lê nome/telefone e demais dados do titular em conteúdo cifrado, ampliando o acesso operacional já reservado ao administrador de plataforma. Restringir todos os endpoints, usar `no-store` e limitar os campos da resposta de listagem.
- A submissão externa pode criar/atualizar um recebedor real na conta Stone configurada. A interface deve mostrar o ambiente antes da confirmação; testes devem simular o provedor.
- A edição administrativa precisa manter a criptografia contextualizada pelo ID do cadastro e ID do titular, sem reatribuir propriedade.
- O contrato existente para o titular não deve mudar.

## Riscos e mitigação

- **Causa da divergência de permissões não confirmada:** verificar dados em cada fronteira e reproduzir o caso de perfil recém-atribuído antes de escolher a camada; manter cenários de regressão.
- **Busca em dados cifrados custa CPU e escala linearmente:** não registrar dados sensíveis, filtrar registros não excluídos e avaliar o volume existente. Não criar índice legível de PII; se necessário, retornar com proposta de migração e impacto antes de implementar.
- **Ação administrativa altera cadastro de outra pessoa:** exigir `PLATAFORMA_ADMINISTRAR`, manter titular separado do ator e registrar ações em auditoria.
- **Concorrência com alterações do titular:** exigir ID/versão e retornar conflito para recarregar, reutilizando controle existente.
- **Reenvio indevido após resultado incerto:** aplicar as regras atuais de situação, tentativa e reconciliação, sem retry automático.
- **Mudança quebrar submissão do titular:** compartilhar lógica de domínio sem alterar rotas ou permissões já existentes e manter cobertura dos fluxos atuais.

## Decisões técnicas e premissas aprovadas para revisão

- Uma única solicitação inclui correção de permissões e gestão administrativa de credenciamentos.
- A nova opção segue as permissões das demais telas do grupo `Cadastros`: `PLATAFORMA_ADMINISTRAR`.
- A listagem filtra por nome e telefone; filtros adicionais ficam fora do escopo inicial.
- Submissão à Stone somente nos casos já elegíveis (Pessoa Física/trabalhador); Pessoa Jurídica não será incluída na integração nesta solicitação. O usuário confirmou essa limitação.
- Edição completa refere-se aos campos existentes do formulário. Confirmações, conflitos e limites definidos pelo estado da Stone continuam obrigatórios.
- Operações são feitas por administrador em nome do titular, com ator e proprietário distintos na auditoria e nos dados.
- Devido à cifragem atual, busca por nome/telefone será server-side usando os dados descriptografados apenas durante o processamento. Uma mudança de schema exige atualização deste plano e nova aprovação.

## Estratégia de implementação e validação

1. Reproduzir e localizar a origem da inconsistência da coluna de permissões sem alterar o contrato para mascarar lacunas.
2. Implementar a correção na camada responsável e cobrir criação com perfil, listagem atualizada, remoção e usuário sem permissão efetiva.
3. Definir contratos administrativos e implementar serviço/repositório/endpoints com autorização, auditoria, criptografia e concorrência.
4. Implementar telas e navegação do frontend reutilizando os componentes existentes.
5. Verificar cenários de autorização, busca, exclusão, atualização concorrente e envio mockado, além de build e suítes dos módulos afetados conforme as instruções do repositório.

## Execução e validação

A autorização do planejamento foi recebida em 25/11/2026. A análise localizou a divergência em `ConsultaUsuariosRepository`: a consulta combinava permissões de plataforma com vínculo à aplicação administrativa, embora os perfis escolhidos por novos usuários no fluxo público não criassem necessariamente esse vínculo. A correção agora consulta concessões ativas do usuário e aplicação diretamente.

Implementação realizada nos pontos previstos: `AdministracaoCredenciamentoController`, serviços e repositório do módulo de credenciamento, DTOs, rotas, cliente e páginas Vue. A edição usa a entidade existente e sua criptografia contextual. A lista descriptografa registros não excluídos para filtrar nome/telefone em memória; essa estratégia linear continua como risco de escala e não foi introduzido índice de PII.

O fluxo administrativo de submissão valida perfil Trabalhador ativo, modalidade Pessoa Física, ambiente, versão e tentativa; usa titular como proprietário/contexto de credenciais e administrador como ator de auditoria. A UI habilita ação com base no estado Stone e modalidade; a API também impõe as regras de elegibilidade.

Validação concluída:

- Frontend: build de produção passou. O teste de menu passou depois de incluir a rota da nova funcionalidade no fixture. A execução completa inicial registrou quatro falhas: uma do fixture (corrigida e verificada isoladamente) e três testes do formulário de usuário que esperam `#usuario-form-login`, atualmente comentado no componente existente.
- Backend: `mvn -DskipTests package` passou e compilou código e testes. A execução dos testes sem classes PostgreSQL falhou devido à impossibilidade do Mockito/Byte Buddy de anexar um agente à JVM. Nenhum teste PostgreSQL foi executado, conforme restrição informada pelo usuário.
- Os testes isolados `ContratosCompatibilidadeTest` e `ValoresImutaveisTest` passaram (9 testes).
- Os testes automatizados detalhados de CRUD/Stone ainda não foram adicionados, salvo a regressão de permissões; acompanhar em `tasks.md`.
