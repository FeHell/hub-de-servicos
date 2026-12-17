# Spec: reorganização da Home e de Meu cadastro (Android)

## Objetivo

Concentrar em **Meu cadastro** a edição dos dados, a escolha de papéis, o cartão de crédito e a localização da vaga, deixando na Home apenas a chamada principal e o botão-cartão **Encontrar trabalhador** para o perfil Empresa, sem alterar o fluxo de anúncio em três etapas.

## Requisitos

- A Home exibe **Encontrar trabalhador** somente quando o perfil efetivo permite `Tela.ENCONTRAR_TRABALHADOR` (papel Empresa) e o apresenta como cartão destacado com ícone, seta e descrição curta.
- A Home mantém o acesso **Meu cadastro** (`Tela.PERFIL`), necessário para editar dados, escolher papéis e sair; o botão **Sair** não aparece mais na Home.
- **Meu cadastro** reúne:
  - aviso de pendências cadastrais sem botão duplicado;
  - a seleção de papéis “Como você quer participar?” reutilizando exatamente `PreferenciasHomeView`;
  - dados pessoais, endereço de cobrança, documento e remuneração;
  - seção **Anúncios e pagamentos** para Empresa, com **Cartão de crédito**, **Anexar localização da vaga** e resumo do endereço salvo;
  - o botão **Sair** ao final, preservando o diálogo de confirmação existente e o estado desabilitado durante o carregamento.
- A seleção de papéis feita em **Meu cadastro** permanece em `Tela.PERFIL`.
- Cartão e localização abertos pelo cadastro retornam para `Tela.PERFIL` com o rótulo **Voltar ao cadastro**; quando abertos pelo anúncio, preservam o retorno ao fluxo de pagamento.
- O fluxo do anúncio em três etapas, jornadas, sugestões de push/banner e botão **Concluir** permanecem intactos.
- Usar Kotlin, Views nativas, `Estado`/`AutenticacaoModel`, recursos de string e acessibilidade (rótulos, descrições, área de toque e estados desabilitados).

## Decisões

- `PreferenciasHomeView` não foi alterado para preservar o layout atual de escolha entre Empresa e Trabalhador.
- `Estado` ganhou `retornoLocalizacao`, espelhando `retornoCartao`, para devolver o usuário à tela de origem.
- O salvamento da localização limpa `carregando` ao concluir, evitando que o cadastro fique bloqueado após a confirmação.
