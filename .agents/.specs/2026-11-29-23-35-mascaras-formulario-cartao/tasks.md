# Tasks — máscaras do formulário de cartão

- [x] Alterar limite da máscara e validação do PAN para 16 dígitos; preservar blocos de quatro e normalização.
- [x] Cobrir no `CartaoCreditoView` renderizado os exemplos de cartão, CPF, CNPJ e validade.
- [x] Cobrir transições CPF→CNPJ e CNPJ→CPF, incluindo preservação dos dígitos.
- [x] Cobrir colagem formatada e sem formatação, remoção/edição intermediária e entrada contendo letras.
- [x] Cobrir limites de 16, 14 e 4 dígitos e rejeição de mês inválido sem disparar a callback.
- [x] Cobrir callback com PAN/documento apenas numéricos e validade `MM/AA`, preservando a conversão do cliente Android para `exp_month`/`exp_year`.
- [x] Executar `:app:connectedDebugAndroidTest` no Pixel 8 Pro API 35 emulador. Uma suíte/um teste passou sem falhas.
- [x] Executar `:app:testDebugUnitTest`: 39 testes, 0 falhas, 0 erros, 1 integração opcional ignorada por depender de `HUB_ANDROID_API_TESTE`.
- [x] Executar `:app:compileDebugKotlin`; compilação concluída.

O detalhamento dos critérios está em [validation.md](validation.md). A suíte instrumentada usa o framework de testes fornecido pelo SDK Android; nenhuma dependência externa foi adicionada.
