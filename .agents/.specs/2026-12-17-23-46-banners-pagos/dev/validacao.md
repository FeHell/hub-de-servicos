# Banners pagos em DEV em 18/12/2026

Horários de Brasília. PostgreSQL local `hub_de_servicos`, schema `public`. Integração HCTI e monitor ativos no ambiente global DEV. O backend e o emulador permaneceram no ambiente existente. Sem alteração no relógio, na agenda, nas chaves ou no pagamento.

## Pagamento e imagem

O pagamento de cartão da oportunidade `97281420…` já estava confirmado quando a validação começou. Os horários vieram dos registros do pedido, da oportunidade e do serviço contratado. Não se repetiu a compra nem se enviou um segundo pedido de imagem ao HCTI.

| Horário | Evidência |
| --- | --- |
| 07h45min15s | Criação do pagamento de cartão em DEV. |
| 07h45min17s | Status do pedido `paid` e pagamento `PAGO`. O recebedor corresponde à conta da plataforma de DEV. Oportunidade criada junto à confirmação. |
| 07h45min22s | Monitor marcou a solicitação de geração. |
| 07h45min23s | Primeira tentativa concluída com `EXECUTADO` e `BANNER_PRONTO`. |
| 07h54 às 17h54 | Período de exibição contratado para 18/12. |
| 19/12 às 09h | Início da jornada de trabalho das vagas. Não há horário de término informado. |

A URL persistida no domínio do HCTI retornou HTTP 200, `image/png`, 1056 × 564 pixels, 69.359 bytes. A arte destaca Auxiliar de cozinha e indica mais duas vagas. A contratação também contém Garçom e Pizzaiolo. O SHA-256 do PNG é `61d95e23d920a26ced4231e8b9f0004c1052c794d6b9e5ca2c4eb54636157cc1`.

![Imagem gerada pelo HCTI](banner-hcti.png)

## Home do Android

O teste usou o emulador API 35, a atividade principal, autenticação, API local e download HTTPS reais. A compilação isolada preservou o código do aplicativo. Foram alterados apenas o identificador de instalação e a aplicação do plugin Google Services na cópia de teste, para preservar a sessão e o cadastro de notificações do app instalado. O usuário sintético foi criado via API, sem município cadastrado e separado do anunciante.

- Antes da vigência, a consulta autenticada excluiu a oportunidade. A [Home com o banner padrão](home-antes.png) foi registrada antes das 07h54. A localização foi mantida desativada para testar a independência do município.
- Às 07h54min04s, a tela que permaneceu aberta desde antes do início ainda mostrava o banner padrão, conforme a regra sem consulta periódica. Na reentrada, às 07h54min12s, o espaço passou a exibir um anúncio com o botão **Ver vagas e jornadas**.
- A consulta autenticada retornou a oportunidade uma única vez. O download HTTPS pelo cliente Android produziu o mesmo SHA-256 do PNG original. A [Home do trabalhador](home-trabalhador.png) voltou a apresentar a mesma imagem após uma nova entrada.
- O [perfil duplo](home-perfil-duplo.png) também recebeu o anúncio uma vez. Ao tocar na imagem, a janela mostrou as três funções, a data de 19/12/2026 e o início às 09h, sem dados de cobrança. Ao fechar, a Home conservou o anúncio. Na primeira sequência, uma leitura da interface durante o fechamento e uma captura com a gaveta de notificações aberta foram inconclusivas. A repetição com a tela desobstruída confirmou a abertura e o retorno.
- A consulta SQL de seleção da Home foi executada em modo de leitura com a oportunidade real. Retornou uma ocorrência para outro usuário e nenhuma para o próprio anunciante. O teste da exclusão do anunciante foi feito na consulta de seleção, sem acessar a conta da empresa.
- Após as reentradas, o serviço continuou com uma tentativa e a mesma data de solicitação. Não houve nova geração. O teste não mediu o saldo de créditos da organização.
- Os quatro testes instrumentados da sessão de validação passaram. Abrangeram o período anterior, a janela ativa, o perfil duplo e a retirada de papéis com retorno HTTP 403. A sessão foi encerrada e os dois pacotes temporários removidos do emulador. A conta sintética Equipe de Teste permanece na base local sem papéis atribuídos.
- Este ciclo externo cobriu cartão em DEV. A expiração às 17h54 e uma contratação Pix não foram acompanhadas ao vivo neste teste. As verificações anteriores com dados controlados estão no [relatório inicial](../validation.md). Não houve alteração de código da aplicação ou de schema nesta etapa.
