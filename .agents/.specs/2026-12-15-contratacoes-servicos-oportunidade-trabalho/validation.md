# Validação: contratações de serviços e oportunidade de trabalho

Status: **planejamento — nenhuma implementação executada**.

## Critérios e evidências previstas

| Critério | Resultado | Evidência prevista |
| --- | --- | --- |
| Validação única de jornada no backend | Pendente | Testes unitários do validador: modalidades, obrigatórios, término opcional na data específica, obrigatório no intervalo, `dataFim >= dataInicio`, `horaFim != horaInicio`, virada de meia-noite, passado em `America/Sao_Paulo`, duplicata exata, máximo 31. |
| Payload de cartão e PIX com jornadas | Pendente | Testes unitários dos serviços de pagamento e de contrato dos DTOs; hash/snapshot canônicos e rejeição de reuso de idempotência com conteúdo diferente. |
| Migration e mapeamento | Pendente | `liquibase validate`, revisão de `update-sql`, aplicação em `hub_de_servicos/public`, `MapeamentoPersistenciaTest` atualizado e backend iniciado com `ddl-auto=validate`. |
| Persistência só após `PAGO` | Pendente | Testes de integração PostgreSQL: cartão `PAGO` e PIX `PAGO` criam oportunidade/serviços; `PROCESSANDO`, `PENDENTE`, `RECUSADO`, `EXPIRADO`, `ERRO` não criam. |
| Atomicidade e falha | Pendente | Teste que força falha na gravação da contratação e confirma rollback do status do pagamento; nova tentativa posterior conclui sem duplicar. |
| Idempotência e não duplicidade | Pendente | Repetição de consulta/webhook e concorrência simbólica não criam segunda oportunidade nem serviços duplicados; constraints únicas verificadas. |
| Conteúdo dos serviços | Pendente | Teste com push em múltiplas datas e banner em múltiplos períodos: um `PUSH` por data, um `BANNER` por período, valores do snapshot, agendamentos coerentes, situação inicial `PAGO`/`PENDENTE`. |
| Cópia de vagas e localização | Pendente | Teste confirma snapshot independente de alteração posterior do perfil da empresa. |
| Endpoints de leitura | Pendente | Testes de integração: lista e detalhe restritos à empresa/app, 404 para outro usuário e para outro papel; formato do contrato. |
| Formulário Android | Pendente | Testes unitários de validação, rascunho, payload e strings; build `assembleDebug`; validação instrumentada/manual no emulador se o ambiente permitir. |
| Sugestão de +10 minutos em push/banner | Pendente | Teste unitário com relógio fixo em `America/Sao_Paulo`: ativação de push/banner e novos seletores sugerem agora + 10 min com segundos zerados; escolhas existentes são preservadas; backend continua aceitando somente data/hora futura. |
| Botão "Concluir" | Pendente | Teste/inspeção de string e tela confirmando texto "Concluir" com mesmo estilo, posição e comportamento do fluxo de pagamento. |
| Sem regressão de escopo | Pendente | Revisão confirmando ausência de scheduler/disparo/publicação/menu lateral/backfill e preservação dos preços e regras atuais. |

## Execução

Nada executado ainda. Este arquivo deverá ser atualizado ao final da implementação com comandos, contagens de testes, resultado da migration e limitações encontradas (por exemplo, disponibilidade do emulador Android ou do PostgreSQL de teste).

## Fora desta validação

- Disparo real de push, publicação real de banner e execução dos serviços contratados.
- Pagamento real em produção ou homologação.
- Teste visual do menu lateral, que não será implementado nesta atividade.
