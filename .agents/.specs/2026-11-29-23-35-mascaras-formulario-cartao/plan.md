# Plano — máscaras do formulário de cartão

## Alterações propostas

1. Ajustar formatter/watcher para PAN, mantendo apenas dígitos, aplicando espaços a cada quatro dígitos e limitando a 16 dígitos. O cursor deverá continuar utilizável durante digitação, exclusão e colagem.
2. Aplicar a máscara ao campo PAN no `CartaoCreditoView`; no envio, continuar normalizando o valor para dígitos antes da validação Luhn e da chamada à API.
3. Revisar a máscara atual do documento para CPF/CNPJ e manter o valor enviado sem pontuação.
4. Revisar a máscara atual de validade para garantir o separador `/` em `MM/AA` e manter o valor no formato que o cliente Android converte para `exp_month` e `exp_year`.
5. Criar teste de instrumentação sem dependências adicionais, instanciando o `CartaoCreditoView` e editando seus `EditText` reais para verificar as máscaras, limites, validação do mês e callback.
6. Executar o teste de instrumentação em emulador e compilar o módulo Android após a implementação.

## Arquivos previstos

- `hub-de-servicos-android/app/src/main/java/br/com/hubdeservicos/android/ui/MascaraCartao.kt`
- `hub-de-servicos-android/app/src/main/java/br/com/hubdeservicos/android/ui/CartaoCreditoView.kt`
- `hub-de-servicos-android/app/src/androidTest/java/br/com/hubdeservicos/android/ui/MascarasCartaoInstrumentedTest.kt`
- `hub-de-servicos-android/app/build.gradle`

## Verificação

- Executar `:app:connectedDebugAndroidTest` em um emulador.
- Executar `:app:compileDebugKotlin`.
- Não registrar dados do cartão em logs.

**A execução depende da aprovação explícita do usuário.**

## Resultado

## Resultado e causa identificada

A execução anterior compilava, mas não tinha teste da interface e aceitava até 19 dígitos, divergindo do requisito de 16. Além disso, `context.entrada(InputType.TYPE_CLASS_NUMBER, ...)` configura o `DigitsKeyListener` padrão, cujo filtro remove espaços, pontos, hífens e barras quando o `TextWatcher` reescreve o valor. Por isso, a máscara estava ligada ao `EditText` real, mas os separadores inseridos eram descartados pelo próprio filtro nativo.

A correção mantém `DigitsKeyListener` com teclado numérico e libera somente os dígitos mais os separadores visuais específicos de cada campo. O watcher normaliza o conteúdo e reescreve a máscara. O teste instrumentado reproduziu a falha antes do ajuste e passou após a correção.

Após aprovação, `:app:connectedDebugAndroidTest` passou no Pixel 8 Pro API 35 emulador; `:app:testDebugUnitTest` passou com 39 testes (1 teste de integração opcional ignorado porque `HUB_ANDROID_API_TESTE` não estava definido); `:app:compileDebugKotlin` passou. Nenhuma dependência externa foi adicionada. Consulte [validation.md](validation.md) para o resultado de cada critério.
