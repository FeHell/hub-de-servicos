# Conecta Cheff para Android

App nativo em Kotlin. Esta primeira versão permite criar conta, entrar com e-mail e senha, consultar a conta conectada, restaurar a sessão após reabrir o app e sair. O cadastro confirma a senha localmente e chama o login existente para abrir a Home. Se o cadastro for concluído e o login automático falhar, o app volta para o login com o e-mail preenchido.

O app usa os endpoints de cadastro, login, renovação, identidade e logout em `/api/v1/app/autenticacao`. O access token fica em memória. Somente o refresh token é persistido, cifrado com uma chave do Android Keystore. As operações de sessão são serializadas para evitar rotações concorrentes no mesmo processo.

## Rodar no Android Studio

1. Inicie o [backend em desenvolvimento](../hub-de-servicos-backend/README.md#desenvolvimento-local) na porta 8080. O Liquibase deve ter aplicado o changeset `2-aplicacao-app-publica`. Confira as rotas móveis no [Swagger local](http://127.0.0.1:8080/swagger-ui/index.html).
2. No Android Studio, selecione **Open** e abra o diretório `hub-de-servicos-android`. Use JDK 17 para o toolchain e instale o Android SDK 35.
3. Selecione um emulador, por exemplo `Pixel_8_Pro_API_35`, e execute a variante `debug`. Ela usa `http://10.0.2.2:8080`, o endereço do Mac acessível pelo emulador.
4. Crie uma conta com um e-mail de teste e senha com pelo menos 12 caracteres e até 72 bytes em UTF-8. Confirme a senha e verifique que a Home abre após o cadastro. Force a parada do app, abra de novo e confira a saudação com o e-mail na Home. Toque em **Sair** e reabra para conferir que voltou ao login.

Para um aparelho conectado por USB com depuração habilitada, use `adb reverse tcp:8080 tcp:8080` e gere a variante debug com `./gradlew assembleDebug -PhubApiUrl=http://localhost:8080`. Instale o APK com `adb install -r app/build/outputs/apk/debug/app-debug.apk`. O HTTP local fica limitado à variante de debug e aos endereços de desenvolvimento. Configure `-PhubApiUrl=https://...` para um backend HTTPS.

## Firebase Cloud Messaging

O módulo `app` usa `app/google-services.json` para configurar o Firebase Cloud Messaging (FCM). O arquivo corresponde ao pacote `br.com.hubdeservicos.android`. Para trocar o projeto Firebase, registre esse mesmo pacote no projeto de destino e substitua o arquivo pelo download da configuração Android. As credenciais de envio pertencem ao backend.

A geração automática do token continua desativada no manifesto. Após login ou restauração de sessão, o app solicita um token FCM e registra a instalação autenticada com `PUT /api/v1/app/notificacoes/fcm`. A renovação de token usa o mesmo endpoint. Antes do logout, o app tenta desativar o vínculo com `DELETE` na mesma rota. O corpo contém somente `{"token":"..."}`; o token não é salvo em preferências nem exibido em logs.

No Android 13 ou posterior, o app solicita permissão de notificações ao entrar na Home. Se a permissão for negada, a instalação permanece registrada, mas o sistema não exibe a notificação. O app cria o canal **Atualizações do Conecta Cheff** e também apresenta mensagens recebidas enquanto está aberto. Para conferir o processamento do arquivo Firebase pelo Gradle, execute `./gradlew :app:processDebugGoogleServices`.

As notificações enviadas pelo painel passam a ser persistidas no backend por usuário e por instalação, consultáveis em `GET /api/v1/app/notificacoes` (com `PUT /api/v1/app/notificacoes/{id}/leitura` para marcar a leitura) quando aceitas pelo FCM.

Nas telas autenticadas, o botão de sino no topo (ao lado da logo e do título **Conecta Cheff**) abre a caixa de entrada numa gaveta lateral direita, com transição suave e as cores do tema do app. Ao abrir, o app busca as notificações do usuário logado e marca como lidas as não lidas da primeira página (20 itens) — a lista é exibida após essas tentativas, com estados de carregamento, vazia e erro com “Tentar novamente”. Não há contador no sino, gesto de arrastar nem “carregar mais” nesta etapa; feche a gaveta pelo fundo, pelo X ou pelo botão voltar.

## Build e testes

```sh
./gradlew assembleDebug testDebugUnitTest
```

APK gerado em `app/build/outputs/apk/debug/app-debug.apk`. Os testes JVM cobrem as chamadas HTTP de registro e desativação do token, além da restauração, rotação e revogação de sessão. O teste real de integração é opcional. Defina `HUB_ANDROID_API_TESTE` com a origem de uma instância dedicada a testes antes de executar `testDebugUnitTest`. Ele cria uma conta de teste e valida o fluxo completo com o backend.

A Home oferece seleção independente de Empresa e Trabalhador e mostra o município quando a localização aproximada é autorizada. O app identifica município e UF com o geocoder do Android e envia apenas esses nomes ao backend, que resolve o código do IBGE e o horário da observação. É possível atualizar a cidade na Home, e o acesso ao app continua disponível sem permissão. Use o backend com as migrations de preferências cadastrais aplicadas para testar a persistência dos papéis, da remuneração e do município.

Na Home, o papel Trabalhador habilita **Conta que vou receber**. O papel Empresa habilita **Cartão de crédito**. Com ambos os papéis, as duas opções ficam disponíveis. A navegação consulta os papéis efetivos antes de abrir as telas financeiras. A chamada principal e a seção de oportunidades da Home também mudam conforme os papéis efetivos: a empresa vê conteúdo voltado a anunciar oportunidades e encontrar trabalhadores; o trabalhador, conteúdo voltado a encontrar oportunidades e oferecer serviços; com os dois papéis, a Home apresenta as duas frentes. Sem nenhum papel, a Home mantém a chamada geral e a escolha em “Como você quer participar?”. O botão **Conta que vou receber** está temporariamente comentado na Home e não é exibido a princípio; a tela e as rotas continuam existindo no app.

Somente para o papel Empresa, a Home mostra o botão **Encontrar trabalhador**, que abre uma tela somente de front-end (nenhum dado é enviado ao backend) para montar um anúncio de vaga: é possível selecionar vários tipos de vaga entre as sugestões (Garçom, Cozinheira, Saladeira, entre outros) ou digitar um tipo personalizado. Os tipos de vaga **não alteram o valor** nem são obrigatórios: sem nenhuma vaga escolhida, o anúncio usa a mensagem **“A empresa [nome] está contratando”**, então o usuário não é impedido de fechar o negócio.

O total depende somente da divulgação escolhida. **Push notification** custa R$ 10,00 por envio: ao selecionar, aparece a lista de datas e horários de disparo, com a primeira data sugerida como agora; é possível adicionar quantas datas quiser e remover, e ao menos uma data deve existir quando o push está selecionado. **Banner no aplicativo** custa R$ 5,00 a cada 10 horas, com duração ajustável e escolha de uma data e horário de início (sugerida como agora, alterável). O total é recalculado na hora.

No pagamento, **Cartão de crédito** exibe o cartão já cadastrado próximo ao botão **Continuar para o pagamento**, com **Trocar cartão** para escolher outro da lista ou **Cadastrar outro cartão**, que abre a tela de cartões e retorna ao anúncio preservando o rascunho. **PIX** exibe um QR Code de demonstração gerado a partir do total, o código BR Code correspondente e o botão **Copiar código**. Ao confirmar, o app apenas informa que o pagamento ainda não está disponível nesta versão. O usuário escolhe explicitamente pessoa física ou jurídica. PF informa os dados da pessoa que receberá. PJ informa os dados da empresa e de um representante, com declarações explícitas de representação legal e qualificação no QSA. As duas modalidades usam os mesmos campos bancários.

**Salvar rascunho** persiste os campos preenchidos no Hub e permite retomar o formulário. **Verificar dados da conta** consulta a validação do backend e mostra campos pendentes. O tipo do telefone aparece com as opções **Celular** e **Telefone fixo** em PF, PJ e representante. O telefone de Meu Cadastro continua sendo uma sugestão quando o formulário PJ é aberto sem telefone da empresa.

No fluxo PF, **Enviar cadastro à Pagar.me** confirma o envio pelo backend depois da validação. **Consultar andamento** recupera o resultado se o envio ficou pendente e acompanha a análise quando o recebedor já existe. A confirmação de criação é distinta do estado **ativa** informado pela Pagar.me. O ambiente exibido vem do backend. No fluxo PJ, a validação continua servindo à prévia local.

Em **Dados bancários**, a pesquisa usa a lista local de instituições com código de três dígitos do [Banco Central do Brasil — Participantes do STR](https://dadosabertos.bcb.gov.br/dataset/lista-de-participantes-do-str), sob a [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). O arquivo `app/src/main/res/raw/catalogo_bancos.tsv` contém código, nome completo e nome reduzido. Para atualizar a lista, use as colunas `Número_Código`, `Nome_Extenso` e `Nome_Reduzido` do CSV oficial e filtre os códigos de três dígitos. O app envia o código como texto, preservando zeros à esquerda.

Em qualquer seção de endereço, sair do campo com um CEP válido consulta o ViaCEP. O seletor de cidade usa o mesmo catálogo do IBGE e o mesmo diálogo da Home. Escolher um município atualiza apenas o endereço da seção atual. O seletor mostra a cidade e a UF e preserva ambos no rascunho. O ponto de referência é preenchido pelo usuário e continua obrigatório, inclusive no endereço do representante. **Site ou perfil profissional** mantém a obrigatoriedade e a propriedade `siteUrl`. A aceitação de uma URL pública de perfil profissional no lugar de um site próprio depende de confirmação da Stone/Pagar.me.

A tela **Cartão de crédito** informa que o cadastro estará disponível em breve. A ação de adicionar fica desabilitada até a integração de tokenização. A interface está preparada para apresentar bandeira, quatro últimos dígitos e o indicador de cartão principal a partir dos dados da integração.
