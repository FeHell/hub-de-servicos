# Plano: reorganização da Home e de Meu cadastro (Android)

1. Reescrever `HomeView` removendo seleção de papéis, cartão, localização e pendências, mantendo o botão-cartão **Encontrar trabalhador** condicionado ao perfil Empresa e adicionando o acesso **Meu cadastro**.
2. Criar os drawables `ic_encontrar_trabalhador.xml` e `ic_avancar.xml` para o novo botão.
3. Atualizar `CadastroView` para incluir pendências sem ação, `PreferenciasHomeView`, seção **Anúncios e pagamentos** com cartão e localização, resumo do endereço salvo e botão de voltar ao final.
4. Adaptar `PendenciasCadastroView` com o parâmetro opcional `mostrarAcao`.
5. Adaptar `LocalizacaoVagaView` para receber rótulo de voltar configurável.
6. Atualizar `AutenticacaoModel` para preservar `Tela.PERFIL` ao selecionar papel, retornar do cartão/localização para `Tela.PERFIL` e limpar `carregando` ao salvar localização.
7. Atualizar `MainActivity` para a nova assinatura de `HomeView`, rótulos de retorno e passagem do retorno do mapa.
8. Adicionar strings, atualizar testes unitários e README; validar build e fluxo no emulador.
