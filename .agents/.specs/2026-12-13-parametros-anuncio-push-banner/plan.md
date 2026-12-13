# Plano — parâmetros de preço do anúncio

1. Criar a especificação e registrar critérios de validação.
2. Adicionar quatro configurações padrão à tabela já existente via Liquibase e incluir a migration no changelog master.
3. Implementar DTO e endpoints administrativo GET/PUT, validação dos limites e registro de auditoria.
4. Implementar endpoint autenticado do app para consultar os mesmos parâmetros sem cache.
5. Criar uma seção própria na página “Configurações do sistema” para editar e salvar os quatro campos.
6. Integrar a consulta ao fluxo Android, remover preços fixos e usar os parâmetros remotos em descrições, duração, limite e totais.
7. Validar migration e destino PostgreSQL local autorizado; executar builds do backend, front e Android; revisar o diff e atualizar as tarefas.
