# Especificação — máscaras do formulário de cartão

## Requisitos

- Exibir o número do cartão em grupos de quatro dígitos separados por espaço, aceitando no máximo 16 dígitos (ex.: `1234 5678 1234 5678`).
- Manter o documento com máscara dinâmica conforme a quantidade de dígitos: CPF (`000.000.000-00`) ou CNPJ (`00.000.000/0000-00`), no máximo 14 dígitos.
- Exibir validade como `MM/AA`, inserindo `/` após o mês e limitando a quatro dígitos.
- Remover espaços e pontuação antes da validação e do envio à API, preservando os valores numéricos esperados pelo backend.
- Preservar visibilidade do número digitado e manter CVV mascarado.
- Validar mês da validade entre `01` e `12`; validade inválida não deve chamar a ação de tokenização.
- Cobrir no componente renderizado digitação, colagem, edição no meio, exclusão, caracteres não numéricos, limites, transições CPF/CNPJ e normalização enviada à callback.

## Exemplos de aceite

| Campo | Entrada | Apresentação |
| --- | --- | --- |
| Cartão | `1234567812345678` | `1234 5678 1234 5678` |
| CPF | `12345678900` | `123.456.789-00` |
| CNPJ | `12345678000190` | `12.345.678/0001-90` |
| Validade | `1228` | `12/28` |

## Fora do escopo

- Validar bandeira ou checksums além da validação Luhn que já existe.
- Alterar API, payload, persistência, integração Pagar.me ou regras de aprovação do cartão.
- Atualizar versões de Kotlin/Gradle ou dependências.
