# Tarefas

- [x] Adicionar configurações secretas de credencial Firebase para DEV e PROD e migration Liquibase.
- [x] Validar o JSON de conta de serviço e o `project_id` no backend.
- [x] Descriptografar a credencial apenas durante a inicialização Firebase Admin.
- [x] Criar seleção segura de arquivo JSON no formulário Firebase da área Sistema.
- [x] Garantir que consultas, logs e auditoria não revelem valores secretos.
- [x] Documentar configuração e operação.
- [x] Validar changelog e prévia SQL; aplicar migration no banco local autorizado sem executar a migration pendente de SMS.
- [x] Salvar a credencial anexada em DEV pela configuração administrativa, criptografada.
- [x] Compilar backend e frontend; validar inicialização e estado `configurada` sem revelar a chave.

## Resultado

Concluído em 2026-12-07. A credencial DEV foi salva pelo painel em `configuracao_sistema`, usando a criptografia existente. A verificação de banco confirmou o prefixo cifrado sem ler o valor; o painel mostrou `Credencial configurada`. A inicialização local do backend e os builds do backend e frontend foram validados. O envio real ao FCM permanece fora deste escopo.
