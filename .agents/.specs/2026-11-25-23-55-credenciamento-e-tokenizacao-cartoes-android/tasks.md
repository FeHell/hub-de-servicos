# Tarefas — credenciamento e tokenização de cartões Android

- [x] Confirmar comportamento atual para aprovado/não aprovado e identificar pontos de renderização das ações.
- [x] Ocultar “Consultar andamento” em `SituacaoCredenciamentoView` para recebedor aprovado.
- [x] Ocultar “Próxima etapa” em `CredenciamentoView` para credenciamento aprovado, mantendo as demais ações.
- [x] Tornar data digitável em `dd/MM/aaaa` e manter rascunho/JSON em ISO com validação estrita de datas inválidas/futuras.
- [x] Adicionar ícone de calendário à direita dentro do campo e manter edição textual.
- [x] Testar conversão de datas digitadas, inválidas e futuras; os controles visuais não têm suíte instrumentada disponível.
- [x] Definir endpoints autenticados e DTO para chave pública/ambiente, listar cartões e adicionar token.
- [x] Usar configuração Stone já cadastrada por ambiente sem expor secret key ao app.
- [x] Criar cliente Pagar.me V5 para customer/cartões usando token temporário; Hub não recebe PAN/CVV.
- [x] Implementar entidades, repositórios e migration Liquibase para usuário/aplicação/ambiente.
- [x] Validar perfil Empresa e vincular acesso à identidade autenticada da aplicação.
- [x] Implementar tokenização Android direta no Pagar.me e postagem do token à API Hub.
- [x] Criar formulário com validação básica, estados de carregamento/erro, limpeza dos campos e feedback.
- [x] Consultar e renderizar cartões seguros, permitir adições repetidas e atualizar lista após sucesso.
- [ ] Criar testes mockados de integração/serviço Pagar.me para autorização, dados, múltiplos cartões e erros.
- [x] Executar build e testes JVM Android permitidos; build backend executado sem testes. PostgreSQL não foi usado.
- [ ] Validar migration em PostgreSQL isolado e testar backend com provedor simulado; pendente pela restrição vigente para não gravar no PostgreSQL e por testes mockados ainda não implementados.
- [x] Revisar migration, logs/fluxo sensível e sincronizar estes documentos.
