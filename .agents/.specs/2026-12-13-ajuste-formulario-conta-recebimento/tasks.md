# Tarefas — formulário da conta de recebimentos

- [x] Registrar erro e critérios de aceite após comparar validação backend e fluxo Android.
- [x] Implementar máscaras de documento, telefone, CEP e moeda com posição de cursor estável.
- [x] Normalizar o payload para o contrato backend (documentos, telefone, valores, CEP e UF).
- [x] Expor busca autenticada de municípios para a administração da plataforma.
- [x] Criar consulta ViaCEP e seletor pesquisável de município, sincronizando UF.
- [x] Criar seletor pesquisável de banco com catálogo Android e enviar somente código.
- [x] Posicionar tipo de telefone antes do campo em PF, PJ e representante.
- [x] Cobrir máscaras e interações essenciais em testes focados.
- [x] Executar build do painel e backend; revisar diff e critérios de aceite.

## Validação

O build do painel (`npm run build`) e do backend (`mvn -DskipTests package`) passaram. Os testes focados de máscara, renderização do `CampoTexto`, busca ViaCEP/municípios, seleção do código bancário e ordenação do tipo de telefone passaram: 5 arquivos, 18 testes. O teste de telefone no formulário de usuário também passou. No mesmo arquivo de testes de usuários, 3 cenários legados falharam porque procuram `#usuario-form-login`, campo atualmente comentado em `UsuarioFormulario.vue`; isso não está relacionado a esta alteração. O backend iniciou com perfil `local`, conectou ao `hub_de_servicos/public`, reportou Liquibase atualizado (41 changesets) e Hibernate inicializado com `ddl-auto: validate`; foi encerrado normalmente depois da verificação. Não houve migration pendente nem gravação de dados/schema nesta atividade. O envio real do cadastro à Pagar.me continua dependendo dos dados reais submetidos pelo administrador.
