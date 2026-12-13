# Plano — conta de recebimentos da plataforma

1. Registrar em `.agents/AGENTS.md` que `DEV_MODE` seleciona conjuntamente todas as integrações externas e não pode ser alterado para operações direcionadas a DEV/PROD.
2. Acrescentar leitura explícita de configurações Stone por ambiente e reutilizar autenticação, validação e cliente Pagar.me existentes.
3. Criar entidade, repositório, migration Liquibase, serviço e contratos administrativos para as contas da plataforma, com dados protegidos e remoção lógica segura.
4. Atualizar `stone.<ambiente>.recipientMaster` após cadastro confirmado e limpar a chave ao desvincular.
5. Criar a seção e o formulário DEV/PROD dentro do formulário Stone do painel, exibindo situação, aprovação, consulta, edição/alteração e desvinculação.
6. Remover dos logs o payload completo de criação de recebedor, que inclui documentos e dados bancários.
7. Validar compilação do backend e build do painel; validar migration/changelog sem aplicar no banco sem autorização específica para esta nova migration.

## Decisões

- Uma conta ativa por ambiente. A troca ocorre desvinculando a atual e cadastrando a nova; o histórico lógico não mantém dados pessoais após exclusão.
- O formulário reaproveita o contrato `DadosBean` já aceito pelo serviço de recebedores, incluindo PF/PJ, representante e dados bancários.
- Cadastro pode chamar diretamente a Pagar.me no ambiente selecionado; ambiguidade de rede deve ser reconciliada pela referência única `code` antes de permitir duplicação.
- A alteração de conta bancária de recebedor aprovado usa a operação existente do cliente; titular e outros dados já preenchidos ficam bloqueados conforme a API V5.
- `recipientMaster` só é preenchido para status `ACTIVE`; se o recebedor deixar de estar ativo, a referência daquele ambiente é removida.
- A remoção é apenas local/desvinculação; sua limitação deve ser explicada em confirmação e resultado.
