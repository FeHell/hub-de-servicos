# Plano — remover fluxo de SMS

1. Retirar estado, controles, strings e chamadas de confirmação do app; manter edição direta do telefone.
2. Remover endpoints e serviço de confirmação, provedor/resolver SMS, DTOs, configuração Infobip e rotas de segurança associadas.
3. Simplificar contratos de perfil/admin removendo situação de verificação e pendência correspondente; manter pendência de telefone ausente.
4. Remover apresentação da situação telefônica na interface administrativa de usuários.
5. Remover entidade/repositório de desafios, marca temporal de verificação e chamada de invalidação ligada aos desafios.
6. Adicionar migration Liquibase que exclui a configuração/propriedades Infobip, tabela de desafios e coluna/constraint de verificação; incluir no changelog master sem editar migrations já aplicáveis.
7. Remover/ajustar fixtures e testes que referenciam os contratos removidos; não executar testes por padrão nesta solicitação.
8. Revisar referências residuais a SMS, Infobip, desafios e confirmação, executar somente `git diff --check` e registrar que a migration não foi aplicada.

## Segurança de persistência

O código JPA deixará de mapear `telefone_verificado_em` e `usuario_desafio_telefone`. A migration é necessária para limpar o schema e a configuração persistida. Não executar Liquibase nem qualquer validação que grave no PostgreSQL; a inicialização com o banco só poderá ser confirmada depois de aplicar a migration no banco/schema usado pelo backend.
