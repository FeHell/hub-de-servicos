# Credenciamento e tokenização de cartões Android

Solicitação: `2026-11-25-23-55-credenciamento-e-tokenizacao-cartoes-android`  
Criado em: 25/11/2026 23:55 — America/Sao_Paulo (UTC−03:00)  
Estado: **aprovado; execução realizada com validações parciais**.

## Objetivo

Na tela Android `CredenciamentoView`, ocultar “Consultar andamento” e “Próxima etapa” após aprovação; permitir digitar a data de nascimento com calendário acionado por um ícone à direita no próprio campo; iniciar a carteira de cartões de crédito para perfil Empresa, aceitando vários cartões por tokenização Stone/Pagar.me.

## Escopo e regras

- Aprovado significa `RecebedorCredenciamento.aprovado` (`CRIADO` e `ACTIVE` confirmado). Ocultar somente os dois botões solicitados.
- Data digitável em `dd/MM/aaaa`, persistida/enviada como `yyyy-MM-dd`. O ícone abre o seletor e o toque/texto normal continua permitindo edição.
- Usuários Empresa podem visualizar e adicionar sucessivos cartões; o app não impõe limite artificial a N cartões.
- Tokenizar no Android com `publicKey` Pagar.me do ambiente atual; enviar ao Hub somente o token temporário. O backend guarda o cartão na carteira Pagar.me com a `secretKey` do mesmo ambiente.
- PAN, CVV e validade não podem ser enviados ao Hub, armazenados ou registrados em logs. A listagem apresenta apenas metadados seguros (por exemplo, bandeira e últimos quatro dígitos).
- Não inclui cobrança, assinatura, remoção, atualização ou seleção manual do cartão principal.

## Estratégia e arquivos

Android: `CredenciamentoView.kt`, `SituacaoCredenciamentoView.kt`, `CartaoCreditoView.kt`, `AutenticacaoModel.kt`, `MainActivity.kt`, APIs móveis, helper de data e recursos. Backend: controller/DTO/service/repository/entities do módulo de app/cartões; reutilização de `ConfiguracoesExternasService` e credenciais Pagar.me existentes; migration Liquibase para usuário/aplicação/ambiente. Foi confirmado na documentação que tokens usam prefixo `token_` e que sandbox e produção usam `https://api.pagar.me/core/v5`, selecionados pelas chaves. O Hub não guarda o token temporário.

## Riscos e impactos

- Token Pagar.me expira em 60 segundos e é de uso único; criar o cartão imediatamente e não repetir automaticamente uma operação de resultado incerto.
- Customer precisa estar isolado por usuário e ambiente. Não aceitar customer ID fornecido pelo app. Evitar usar email como chave automática: a Pagar.me documenta email como único/forte.
- Alteração envolve backend e migration, embora a tela já exista no Android. Testes que gravam no PostgreSQL precisam de instância isolada confirmada.
- Não foi encontrada suíte de interface Android instrumentada; o planejamento usa os testes JVM disponíveis para regras e extrai lógica pura testável onde necessário.

## Critérios de aceitação

- Os dois botões desaparecem em estado aprovado.
- A data aceita digitação e calendário pelo ícone, validando data real e mantendo JSON ISO.
- Perfil Empresa pode carregar a carteira e adicionar vários cartões; a tela atualiza após sucesso.
- Dados de cartão vão direto do app à tokenização Pagar.me; Hub recebe somente token e não conserva PAN/CVV.
- Backend autentica perfil Empresa, associa a carteira à identidade do usuário e ambiente e não permite acesso cruzado.

## Referências Pagar.me

O endpoint V5 de token exige `public_key` em `appId`, não aceita autorização e recomenda que PAN/CVV não trafeguem pelo servidor do lojista; token é efêmero e de uso único: [Criar token](https://docs.pagar.me/reference/criar-token-cart%C3%A3o-1), [Tokenização](https://docs.pagar.me/reference/tokeniza%C3%A7%C3%A3o-1). O endpoint de carteira aceita token para criar cartão: [Criar cartão](https://docs.pagar.me/reference/criar-cart%C3%A3o). Email é identificador único/forte no customer: [Criar cliente](https://docs.pagar.me/reference/criar-cliente-1), [Carteira de clientes](https://docs.pagar.me/docs/carteira-de-clientes).

Detalhes, sequência e validações estão em [spec.md](spec.md), [plan.md](plan.md) e [tasks.md](tasks.md).

O usuário aprovou este planejamento em 26/11/2026. O resultado, as validações executadas e as pendências constam em `tasks.md`.
