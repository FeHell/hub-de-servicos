# Plano de configuração do Firebase

1. Conferir o pacote do cliente Android no JSON e adicionar o arquivo ao módulo `app`.
2. Configurar o plugin Google Services e o SDK do FCM. Desativar a geração automática de tokens durante esta etapa.
3. Compilar a variante de debug e conferir os recursos gerados pelo plugin.
4. Adicionar o serviço `FIREBASE_ANDROID` ao catálogo e reutilizar o formulário de serviços externos para editar DEV e PROD. Validar os valores no backend e acrescentar o changeset que cadastra os quatro campos e os valores iniciais.
5. Implementar a permissão de notificações, o registro das instalações Android e o envio pelo backend. Validar a entrega em uma instalação de teste.
