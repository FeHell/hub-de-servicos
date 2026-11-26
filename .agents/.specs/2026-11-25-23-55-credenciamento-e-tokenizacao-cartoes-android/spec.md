# Especificação — credenciamento e tokenização de cartões Android

## Objetivo

Melhorar a tela Android de credenciamento aprovado e tornar digitável a data de nascimento com calendário no ícone direito. Iniciar carteira de cartões Empresa integrada à tokenização Stone/Pagar.me, permitindo adicionar vários cartões.

## Requisitos funcionais

### Credenciamento e data

- Considerar aprovado quando `RecebedorCredenciamento.aprovado` for verdadeiro (`CRIADO` + status `ACTIVE`). Ocultar “Consultar andamento” e “Próxima etapa” apenas nesse caso.
- Permitir digitar a data no formato `dd/MM/aaaa`; manter o contrato em ISO `yyyy-MM-dd`.
- Abrir o calendário pelo ícone dentro do campo, alinhado à direita. Campo aceita cursor, edição e seleção de texto.
- Rejeitar data impossível ou futura, em qualquer método de entrada.

### Cartões da Empresa

- Exigir papel Empresa ativo no app e backend.
- Consultar os cartões da carteira do usuário autenticado e exibir metadados seguros devolvidos pelo Pagar.me, como bandeira e últimos quatro dígitos; indicar principal apenas se disponível no contrato da API.
- Permitir adicionar cartões repetidamente, sem limite artificial local.
- Tokenizar diretamente no Pagar.me pelo app com `publicKey` do ambiente atual. Enviar ao Hub apenas token; backend guarda cartão na carteira usando `secretKey` correspondente.
- Não aceitar customer ID do app. Associar usuário/aplicação/ambiente à carteira no backend.
- Em expiração ou falha, limpar campos sensíveis e permitir tentativa explícita com novo token.

## Regras de segurança e negócio

- PAN, CVV e validade não entram em DTOs do Hub, logs, analytics, banco local, saved state ou rascunhos.
- A carteira Hub persiste apenas IDs de cliente/cartão do provedor e metadados mínimos para associação e apresentação; dados sensíveis de cartão ficam na carteira do provedor.
- Token é temporário e de uso único. Não repetir cegamente criação de cartão após resultado incerto.
- Não implementar cobrança, recorrência, remoção, edição nem escolha manual de cartão principal nesta etapa.
- Não alterar fluxos de Trabalhador ou titular do credenciamento fora dos dois botões e data especificados.

## Escopo

Android: credenciamento, data, carteira, estado/model, rede e recursos. Backend: API autenticada para ambiente/chave pública, adição por token e consulta; cliente Pagar.me, controle de acesso e persistência mínima com Liquibase. Testes unitários e de API com integração externa simulada.

## Fora de escopo

Cobrança real, assinaturas, transações, gerenciamento de cartões já salvos (remoção/edição/principal), tokenização para Trabalhador e armazenamento de PAN/CVV no Hub.

## Critérios de aceitação

- Em aprovado, os dois botões indicados não são renderizados.
- Digitação e calendário atualizam o mesmo valor; serialização permanece ISO.
- Empresa consulta e adiciona vários cartões; a lista reflete resposta confirmada do provedor.
- PAN/CVV nunca passam pelo Hub nem persistem em armazenamento/logs.
- Backend confirma papel e identidade do titular e isola carteiras por usuário e ambiente.
