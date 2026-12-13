# Ajuste do formulário da conta de recebimentos

## Problema

O formulário administrativo permite digitar livremente a UF e o banco, apesar de a validação do credenciamento exigir UF em sigla válida e código bancário numérico com três dígitos. Isso causou as pendências `pessoaFisica.endereco.uf` e `contaBancaria.banco` ao enviar o recebedor à Pagar.me. O formulário também não aplica as máscaras que já existem no fluxo Android e posiciona o tipo de telefone depois do número.

## Requisitos

- CPF, CNPJ/documento, telefone e valores monetários devem ter máscara de entrada compatível com o Android.
- O tipo de telefone deve aparecer imediatamente antes do respectivo campo de telefone em PF, PJ e representante.
- A consulta do CEP deve usar ViaCEP, validar o CEP, preencher logradouro/bairro/complemento sem sobrescrever alterações digitadas durante a consulta e apresentar estados de busca, sucesso, ausência e indisponibilidade.
- A cidade deve poder ser pesquisada e escolhida em uma lista de municípios válidos, mantendo cidade e UF sincronizadas. Um CEP válido pode preencher esses dados, seguindo o Android.
- O banco deve ser escolhido em um seletor pesquisável baseado no catálogo usado pelo Android e enviar somente seu código de três dígitos.
- O payload deve enviar documento sem pontuação, telefone normalizado com DDI `+55`, UF em maiúsculas, CEP sem pontuação e valores monetários em decimal base 10, preservando o contrato do backend.
- Não alterar schema nem credenciais Pagar.me; a correção ocorre na captura e normalização do formulário.

## Critérios de aceite

- UF deixa de ser texto livre e sai sempre como uma sigla brasileira válida em maiúsculas, sincronizada com a cidade escolhida/retornada por ViaCEP.
- Banco só pode ser enviado após seleção de um item do catálogo; o backend recebe o código (por exemplo, `001`), nunca nome ou texto de busca.
- Máscaras aceitam digitação/colagem e preservam os valores esperados no payload backend.
- Busca ViaCEP e município seguem os padrões identificados em `CredenciamentoView` e `ViaCep` Android.
- Tipo do telefone precede o campo em cada modalidade.
- Build do painel e backend passam; testes focados das máscaras/seletores passam quando disponíveis.

## Escopo

Formulário de conta de recebimentos da plataforma no painel administrativo e endpoint administrativo somente leitura para busca de municípios, protegido pela autorização de plataforma existente.
