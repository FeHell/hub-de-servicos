# Como atualizar banners sem polling no Android

## Proposta

Combinar um aviso silencioso do Firebase, consulta autenticada quando a Home estiver ativa, revalidação por eventos e um temporizador local pontual enquanto a tela estiver visível. O PostgreSQL e o relógio do backend continuam decidindo o que pode ser exibido.

### Exemplo da contratação de 18/12

- Às 08h06, a consulta da Home poderia devolver o primeiro anúncio vigente e apenas o instante da próxima mudança, 08h09, para o segundo.
- Se a mesma tela continuar aberta às 08h09, um único temporizador em memória solicita a lista atualizada. A programação usa o intervalo entre o horário do servidor e a próxima mudança, medido com o relógio monotônico do Android. Se não houver próxima mudança conhecida, não se arma outro temporizador.
- Se uma contratação for confirmada depois da última consulta, o monitor avisa os usuários elegíveis quando a imagem estiver pronta e a vigência começar. Uma geração atrasada também gera o aviso se ainda houver tempo restante. Estornos e cancelamentos podem invalidar a lista antes da expiração.
- O app remove os itens localmente às 17h54 e 18h09, mesmo sem rede. A jornada de 19/12 às 09h pertence ao conteúdo das vagas.
- Ao retomar o app ou recuperar a conexão, a Home reconcilia a lista se necessário. Sem conectividade ou com o app suspenso, nenhuma das opções garante entrega no segundo exato.

## Alternativas avaliadas

| Mecanismo | Aplicação e limite | Recomendação |
| --- | --- | --- |
| FCM data-only com consulta | Um aviso curto de alteração permite que o backend autorize novamente e trate cancelamentos. [Prioridade normal](https://firebase.google.com/docs/cloud-messaging/android/message-priority) pode atrasar no Doze. Uso silencioso repetido em prioridade alta pode perder prioridade. | Canal principal para mudanças desconhecidas. Ao chegar com a Home ativa, atualizar. Em segundo plano, registrar pendência e revalidar na retomada. |
| FCM com URL e metadados | Reduz uma consulta, mas o payload tem [limite de 4.096 bytes](https://firebase.google.com/docs/cloud-messaging/customize-messages/set-message-type). O PNG ainda precisa ser baixado. Mensagens atrasadas podem trazer um anúncio revogado ou da conta anterior. | Evitar como fonte de verdade. Excluir conteúdo privado e credenciais. |
| AlarmManager | Exige conhecer o horário antes do evento. [Alarmes exatos](https://developer.android.com/develop/background-work/services/alarms/schedule) têm restrições de acesso e o alarme não assegura uma rede disponível. | Não solicitar acesso especial para publicidade. Usar temporizador da tela para inícios conhecidos. |
| WorkManager one-time | Uma execução com atraso tem horário mínimo. [Trabalho expedited](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) está sujeito a cotas e atrasos. | Reservar para uma sincronização única que realmente precise continuar em segundo plano. Evitar agendar um trabalho por anúncio. |
| Reconciliação por eventos | Login, retorno à Home e [reconexão](https://developer.android.com/reference/android/net/ConnectivityManager.NetworkCallback) recuperam avisos perdidos. Renovação do token deve atualizar o registro do dispositivo. O município não segmenta banners. | Complemento essencial. Após boot, revalidar no próximo acesso. Limpar o estado ao trocar a conta e refazer a consulta quando mudar o perfil. |
| WebSocket ou MQTT próprio | Baixa latência em primeiro plano, com gestão de conexões, autenticação, reconexão e infraestrutura. [Doze suspende acesso à rede](https://developer.android.com/training/monitoring-device-state/doze-standby). | Custo injustificado para este caso. Reavaliar se houver mais funcionalidades em tempo real. |
| Remote Config ou listener RTDB | [Remote Config em tempo real](https://firebase.google.com/docs/remote-config/real-time) acompanha configurações enquanto o app está em primeiro plano. O [Realtime Database](https://firebase.google.com/docs/database/android/read-and-write) permite observar uma versão publicada, mas implica manter outra fonte de eventos e regras de acesso. | Evitar duplicar a agenda no Firebase. RTDB pode servir como sinal de versão se a plataforma já o adotar por outra necessidade. |

## Integração futura no Hub

1. Separar geração de imagem e aviso de início. O processador atual marca o banner preparado assim que o HCTI confirma, possivelmente antes da vigência. Reservar cada mudança em uma fila persistente pelo serviço, versão e tipo de evento, com exclusão de duplicatas. Usar o monitor do Spring já existente.
2. Selecionar instalações ativas do ambiente e aplicação corretos, de trabalhadores e perfis duplos, exceto a empresa anunciante. Manter a segmentação por município dos pushes comerciais separada. Usar os lotes existentes e a credencial Firebase do ambiente global.
3. Enviar um evento de sincronização contendo apenas tipo e versão. Usar uma [chave de agrupamento](https://firebase.google.com/docs/cloud-messaging/customize-messages/collapsible-message-types) comum para mudanças na lista, pois basta receber a última. Limitar o [TTL](https://firebase.google.com/docs/cloud-messaging/customize-messages/setting-message-lifespan) à utilidade do evento. Nunca criar um segundo aviso na gaveta por causa do ping.
4. Reconhecer o evento no começo de `HubFirebaseMessagingService.onMessageReceived`, antes da checagem de permissão de notificações visíveis. Hoje o método retorna cedo sem a permissão ou sem título/conteúdo. Manter o processamento curto, conforme o [ciclo de recebimento](https://firebase.google.com/docs/cloud-messaging/android/receive).
5. Consolidar sinais simultâneos em uma única atualização. Se houver mudança durante a consulta, guardar só a versão mais recente. Descartar resultados de outra sessão ou conta. Atualizar os itens por identificador e URL, conservando o item atual se ainda for elegível. Não gerar a arte na Home.
6. Medir atraso de ativação, atualizações repetidas, primeira exibição e leitura individual. Validar aparelho físico, Doze, perda de rede, token renovado, troca de conta, envio tardio e estorno.

Estas opções foram analisadas nesta etapa. O disparo silencioso e o temporizador de início ficam para implementação posterior.
