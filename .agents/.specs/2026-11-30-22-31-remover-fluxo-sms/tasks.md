# Tarefas — remover fluxo de SMS

- [x] Atualizar telefone diretamente no Android e remover a tela/estados de desafio SMS.
- [x] Remover configuração SMS/Infobip da área administrativa e dos contratos frontend.
- [x] Remover endpoints, serviço de confirmação, providers SMS e configuração Infobip no backend.
- [x] Remover estado de verificação telefônica dos contratos de perfil e administração.
- [x] Remover timestamp de verificação e entidade de desafio do modelo persistente.
- [x] Criar e incluir migration de remoção da configuração, desafios e metadado de verificação.
- [x] Ajustar/remover referências obsoletas em fixtures, documentação e testes existentes.
- [x] Fazer busca final por referências funcionais a SMS/Infobip/confirmação e revisar `git diff --check`.
- [x] Não executar testes/build nem ações contra PostgreSQL, conforme as restrições vigentes.
- [ ] Aplicar a migration no banco/schema autorizado e validar o schema e a inicialização do backend.

A última tarefa depende da aplicação da migration `remover-sms.xml` no banco PostgreSQL usado pelo backend. Não foi aplicada nesta atividade.
