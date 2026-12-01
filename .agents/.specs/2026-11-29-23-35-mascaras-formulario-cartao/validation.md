# Validação — máscaras do formulário de cartão

Validação realizada pelo teste instrumentado `MascarasCartaoInstrumentedTest` sobre os `EditText` criados pelo componente real `CartaoCreditoView`, no emulador Pixel 8 Pro API 35. O teste exercita `setText`/colagem, inserções e exclusões no `Editable`, limite dos campos, botão de envio e callback.

| Critério | Resultado | Evidência |
| --- | --- | --- |
| PAN `1234567812345678` → `1234 5678 1234 5678` | Passou | Assert no campo `Número do cartão` renderizado. |
| Apenas números e espaços da máscara; limite de 16 dígitos | Passou | Colagem com letras é filtrada; conteúdo com 18 dígitos fica em 16; teclado continua numérico. |
| Edição e exclusão intermediária no PAN | Passou | Exclui o quinto dígito e insere outro no meio; agrupamento é recomposto. |
| CPF `12345678900` → `123.456.789-00` | Passou | Assert no campo real de documento. |
| CPF → CNPJ a partir do 12º dígito, preservando sequência | Passou | Append do 12º dígito gera máscara CNPJ parcial sem perder dígitos. |
| CNPJ `12345678000190` → `12.345.678/0001-90` | Passou | Assert com entrada numérica e colada já formatada. |
| CNPJ → CPF após apagar até 11 dígitos | Passou | A exclusão do sufixo reativa a máscara CPF e conserva os 11 dígitos restantes. |
| Apenas números e limite de 14 dígitos em CPF/CNPJ | Passou | Colagem contendo letras e mais de 14 dígitos resulta em CNPJ de 14 dígitos. |
| Validade `1228` → `12/28`, barra também em entrada colada | Passou | Assert no campo real de validade. |
| Apenas números e limite de quatro dígitos na validade | Passou | Colagem com letras e seis dígitos resulta em `12/34`. |
| Apagar a barra e apagar dígito na validade | Passou | A barra é restaurada e o dígito excluído não reaparece. |
| Mês inválido `13` | Passou | Botão mantém o formulário, mostra erro e não chama callback. |
| Dados enviados pela callback do formulário | Passou | PAN e documento são apenas dígitos; validade chega como `12/28`. |
| Payload HTTP do cliente Android | Passou | `ApiAutenticacaoTest` envia PAN/documento formatados e confirma no JSON PAN/documento sem pontuação e `exp_month`/`exp_year` separados. |

## Execução

- `:app:connectedDebugAndroidTest`: 1 teste instrumentado passou, 0 falhas.
- `:app:testDebugUnitTest`: 39 testes, 0 falhas, 0 erros; 1 teste de integração opcional ignorado por falta da variável `HUB_ANDROID_API_TESTE`.
- `:app:compileDebugKotlin`: passou.
- Não foi adicionada dependência externa. O runner e as APIs de instrumentação vêm do SDK Android instalado.
