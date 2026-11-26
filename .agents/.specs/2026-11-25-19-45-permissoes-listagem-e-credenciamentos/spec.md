# Especificação — permissões na listagem e gestão de credenciamentos

## Objetivo

Corrigir de forma consistente a apresentação das permissões na pesquisa de usuários, inclusive após criação e definição de perfil, e acrescentar ao Hub administrativo uma tela para consultar e gerir credenciamentos existentes.

## Requisitos funcionais

### Pesquisa de usuários

- A coluna **Permissões** deve apresentar as permissões efetivas retornadas pelo backend para cada usuário.
- Uma atribuição de perfil válida deve refletir as permissões correspondentes na listagem, inclusive para contas recém-criadas e após voltar do formulário de edição.
- A listagem deve refletir o estado atual ao ser carregada novamente; não pode depender de dados antigos mantidos na tela.
- O rótulo “Nenhuma efetiva” permanece apenas quando não houver permissão efetiva.

### Credenciamentos

- Adicionar **Credenciamento** ao grupo **Cadastros** do frontend administrativo.
- Listar todos os credenciamentos não excluídos, com paginação e filtros por nome do cliente e telefone.
- Permitir abrir e editar os dados completos do credenciamento em formulário, cobrindo os campos existentes de Pessoa Física e Pessoa Jurídica.
- Permitir submeter à Stone os registros elegíveis pelo fluxo já suportado pelo backend.
- Permitir excluir um credenciamento e removê-lo da listagem após a confirmação.
- Exibir estado de carregamento, falha, lista vazia e confirmação de exclusão.

## Regras de negócio e segurança

- A listagem de permissões mostra acessos efetivos ativos, derivados das concessões de plataforma e de perfis de aplicação; não apresenta permissões inativas como acesso efetivo.
- A tela administrativa de credenciamentos requer `PLATAFORMA_ADMINISTRAR` no frontend e autorização equivalente no backend.
- O administrador opera sobre o credenciamento em nome de seu titular. As alterações, exclusões e submissões mantêm o titular como dono do cadastro e registram o administrador como ator da operação.
- Somente credenciamentos não excluídos são listados. A exclusão respeita a preservação de histórico externo já definida pelo backend.
- Atualizações usam o ID e a versão do cadastro para detectar concorrência e respeitam confirmações e limites exigidos pelo estado da integração Stone.
- A submissão fica disponível somente para as modalidades e situações já suportadas pela integração atual: cadastro individual de trabalhador. Pessoa Jurídica permanece editável, mas sem submissão à Stone.
- Dados pessoais são descriptografados somente no backend, em rotas administrativas autorizadas; respostas sensíveis usam `Cache-Control: no-store`, e valores pessoais não são gravados em logs.

## Requisitos não funcionais

- Preservar contratos existentes do app e o comportamento atual de criação, edição, exclusão e integração Stone do titular.
- Reutilizar componentes, cliente HTTP, tokens visuais, validação, acessibilidade e layout responsivo existentes no frontend.
- Organizar a nova funcionalidade por módulo e manter regras de negócio no serviço backend, não no controller ou no componente.
- Não alterar schemas, payloads existentes nem configuração da Stone sem necessidade técnica demonstrada e aprovação.

## Escopo

- Diagnóstico e correção ponta a ponta da listagem de permissões no frontend e no endpoint administrativo existente.
- Nova tela administrativa de credenciamentos no frontend.
- Extensão dos contratos/endpoints administrativos existentes para listar, consultar, editar, excluir e submeter registros elegíveis em nome do titular.
- Validação automatizada das regras críticas, incluindo permissões após criação/atribuição de perfil e proteção dos fluxos Stone.

## Fora de escopo

- Implementar submissão de Pessoa Jurídica à Stone.
- Criar novos credenciamentos pela tela administrativa.
- Alterar o formulário de credenciamento do titular ou as regras e contratos existentes de integração da Stone.
- Remover ou alterar histórico de tentativas, diagnósticos ou auditoria existente.

## Critérios de aceitação

- Um usuário recém-criado com perfil ativo e permissões correspondentes apresenta essas permissões efetivas na listagem após o retorno à pesquisa e após recarregar a página.
- Alterações posteriores de perfil são refletidas depois de uma nova consulta, sem a listagem manter dados obsoletos.
- Usuários sem permissões efetivas continuam com a indicação “Nenhuma efetiva”; acessos inativos não são apresentados como efetivos.
- A tela Credenciamento lista todos os registros não excluídos, filtra por nome e telefone, abre formulário completo e apresenta falha/vazio/carregamento.
- Administrador consegue salvar edição com controle de versão, excluir com confirmação e submeter registros elegíveis pela Stone.
- Cadastros excluídos não aparecem na listagem; histórico de integração e regras de concorrência permanecem preservados.
- Usuários sem `PLATAFORMA_ADMINISTRAR` não conseguem acessar os dados ou executar ações administrativas por chamada direta à API.
- A autorização, os payloads e o fluxo normal de submissão pelo titular continuam compatíveis.
