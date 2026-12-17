# Validação: reorganização da Home e de Meu cadastro (Android)

Status: **concluída**.

## Evidências

- `./gradlew testDebugUnitTest assembleDebug`: sucesso; 81 testes executados, 0 falhas, 0 erros, 1 ignorado.
- `./gradlew compileDebugAndroidTestKotlin`: compilação dos testes instrumentados preservada.
- Testes adicionados/atualizados:
  - `HomePorPerfilTest`: permissão de **Encontrar trabalhador** e ações da Empresa por perfil.
  - `StringsAnuncioTest`: rótulos das ações reorganizadas e descrição curta da Home.
- Validação visual no emulador `emulator-5554`:
  - Home do perfil Empresa com botão-cartão **Encontrar trabalhador** com ícone e descrição e **Meu cadastro**; ausência de cartão, localização, seleção de papéis e **Sair** na Home.
  - Toque em **Encontrar trabalhador** abre a etapa 1 de 3 (**Trabalho**), preservando o fluxo em três etapas.
  - **Meu cadastro** exibe “Como você quer participar?” no layout existente, dados cadastrais e a seção **Anúncios e pagamentos** somente para Empresa.
  - Cartão aberto pelo cadastro exibe **Voltar ao cadastro** e retorna para `Tela.PERFIL`.
  - Localização aberta pelo cadastro exibe **Voltar ao cadastro**, retorna para `Tela.PERFIL` ao salvar (persistência confirmada no backend) e libera os controles após a conclusão.
  - Home do perfil Trabalhador não exibe **Encontrar trabalhador** nem a seção **Anúncios e pagamentos** no cadastro.
  - Alternar papéis em **Meu cadastro** permanece na própria tela e atualiza as seções exibidas.
  - **Sair** aparece ao final de **Meu cadastro**, abre o diálogo “Deseja realmente sair?” com a mensagem existente e, ao cancelar, mantém o usuário na tela de cadastro.
