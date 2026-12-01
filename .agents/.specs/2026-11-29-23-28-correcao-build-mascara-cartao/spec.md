# Especificação — correção do build da máscara de validade do cartão

## Problema

O Android Studio reporta `Return type mismatch: expected 'String', actual 'CharSequence'` em `MascaraCartao.kt`, impedindo a compilação do Android.

## Resultado esperado

- `MascaraCartao.validade` retorna `String` em todos os ramos.
- A entrada continua aceitando até quatro dígitos e apresentando validade como `MM/AA`.
- A compilação Kotlin do app Android conclui sem esse erro.

## Fora do escopo

- Alterar as regras de máscara de CPF/CNPJ ou a interface dos campos.
- Atualizar a versão do Kotlin, Android Studio ou bibliotecas.
- Alterar ou reformatar mudanças preexistentes no fluxo de cartões.
- Registrar dados sensíveis do cartão em logs.
