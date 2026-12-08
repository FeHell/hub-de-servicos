# Logs dos disparos push

## Objetivo

Exibir no console do backend, inclusive no console do Eclipse, o andamento de cada disparo e de cada lote enviado ao Firebase Cloud Messaging.

## Requisitos

- Registrar início/fim do disparo e público selecionado.
- Para cada lote, registrar número do lote, quantidade de destinatários e resultado aceito/falha.
- Registrar casos sem destinatários e indisponibilidade de configuração Firebase.
- Em falhas de inicialização antes do FCM ou de envio no FCM, registrar classe da exceção, causa raiz, detalhe e stack trace para diagnóstico.
- Não registrar tokens FCM, título, conteúdo ou outros dados pessoais.
- Não alterar schema nem persistência.

## Critério de validação

- O backend compila e os eventos são emitidos em nível INFO/WARN, visíveis no console padrão do Spring Boot/Eclipse.
- Uma falha antes do FCM deixa a causa encadeada e o stack trace visíveis sem expor tokens nem conteúdo da mensagem.
