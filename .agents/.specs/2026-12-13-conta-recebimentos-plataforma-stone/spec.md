# Conta de recebimentos da plataforma Stone/Pagar.me

## Objetivo

Permitir que a administração cadastre, acompanhe, edite e desvincule uma conta de recebimentos da própria plataforma na seção **Configurações → Sistema → Stone / Pagar.me — Integração financeira**. Há uma conta independente por ambiente, DEV e PROD; a entrega prioriza DEV.

## Regras de negócio

- `DEV_MODE` continua sendo a única seleção global de ambiente. Em DEV, todos os serviços externos usam as configurações DEV; em PROD, todos usam PROD. Ações administrativas podem direcionar DEV ou PROD explicitamente sem alterar `DEV_MODE`.
- O cadastro da conta de recebimentos usa credenciais Stone/Pagar.me do ambiente que está sendo administrado e o endpoint V5 de recebedores já usado no fluxo do app.
- A conta de cada ambiente é uma entidade da plataforma, sem credenciamento ou usuário trabalhador fictício.
- Dados cadastrais e bancários persistidos devem ser criptografados no backend. Logs e respostas não devem expor credenciais nem dados sensíveis desnecessários.
- O painel mostra ambiente, situação local, status retornado pela Pagar.me e identificador do recebedor. A consulta de andamento atualiza o status junto ao provedor.
- `stone.<ambiente>.recipientMaster` só aponta para o recebedor daquele ambiente depois que a Pagar.me informa `ACTIVE`; se o status deixar de ser `ACTIVE`, a referência é limpa.
- A edição reusa a operação bancária já implementada para recebedor ativo. Titular e demais dados cadastrais ficam bloqueados após o envio; trocar o titular exige desvincular e cadastrar outro recebedor.
- Excluir remove a associação local, limpa a referência `recipientMaster` e apaga os dados sensíveis locais. A API pública V5 não documenta exclusão remota do recebedor; o painel deve explicar que o cadastro pode continuar na Pagar.me.
- Nunca alternar `DEV_MODE` para criar ou consultar a conta de outro ambiente.

## Escopo

- Painel administrativo: seção própria dentro do card Stone com entradas DEV e PROD, formulário, situação/aprovação, consulta, edição/alteração e exclusão local.
- Backend: endpoints administrativos, autenticação/autorização de plataforma, criptografia, persistência segregada por ambiente, chamadas Pagar.me e atualização da referência principal.
- PostgreSQL: tabela própria com uma conta ativa por ambiente e histórico lógico de desvinculações.
- Atualizar esta especificação, o plano e as tarefas durante a implementação.

## Fora do escopo

- Alterar o fluxo atual de credenciamento de trabalhadores.
- Executar pagamentos neste trabalho. A referência ficará pronta para uso por futuros fluxos de transação.
- Excluir o recebedor diretamente na Pagar.me, pois o endpoint público V5 de remoção não está disponível/documentado.
