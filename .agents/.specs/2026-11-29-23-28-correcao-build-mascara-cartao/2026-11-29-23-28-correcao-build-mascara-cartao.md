# Correção do build da máscara de validade do cartão

O Android Studio não compila `MascaraCartao.kt`: `MascaraCartao.validade` declara retorno `String`, mas o ramo sem separador retorna um `CharSequence`. A correção proposta é converter esse ramo para `String`, mantendo o formato e o comportamento da máscara.

Esta atividade também registra o fluxo solicitado pelo usuário: revisar a task antes da execução e usar compilação Android para confirmar a correção após aprovação.

- [Especificação](spec.md)
- [Plano](plan.md)
- [Tasks](tasks.md)

**Estado:** concluído após aprovação. A compilação Kotlin do app Android passou.
