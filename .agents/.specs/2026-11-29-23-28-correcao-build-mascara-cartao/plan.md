# Plano — correção do build da máscara de validade do cartão

## Alteração proposta

Em `MascaraCartao.validade`, converter explicitamente o resultado `digitos` para `String` no ramo usado quando há menos de dois dígitos. Isso resolve a incompatibilidade entre os tipos retornados pelos dois ramos do `if`, sem mudar a máscara.

## Arquivo de código

- `hub-de-servicos-android/app/src/main/java/br/com/hubdeservicos/android/ui/MascaraCartao.kt`

## Verificação após aprovação

- Executar a tarefa Gradle de compilação Kotlin do módulo Android (`:app:compileDebugKotlin`).
- Confirmar que o erro de tipo em `MascaraCartao.kt` não ocorre.
- Não atualizar dependências com base apenas no aviso do Android Studio sobre formato binário; reavaliar isso separadamente apenas se restar erro após a compilação.

## Limites

- Não executar testes nesta correção.
- Não alterar outros arquivos de código ou o fluxo de cartões.
- Preservar mudanças existentes no working tree.

## Resultado

Executado após aprovação. `./gradlew :app:compileDebugKotlin` concluiu com `BUILD SUCCESSFUL`; a compilação Kotlin passou. Nenhum teste foi executado. O aviso de recursos Gradle obsoletos permanece, mas não impediu a compilação.
