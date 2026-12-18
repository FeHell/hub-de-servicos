# Vigência e avisos de banners na Home

- Conferir os horários salvos para cada período pago em cartão e Pix. Mostrar início, fim e duração em Brasília no detalhe administrativo. Preservar o horário do trabalho separadamente da veiculação.
- Investigar a perda da imagem antes da hora. Respeitar confirmação de pagamento, ambiente da plataforma, início inclusivo, fim exclusivo, cancelamentos, perfil trabalhador e exclusão do anunciante. A Home deve manter o banner quando a notificação for lida.
- Criar aviso individual no sininho, sem duplicar em novas visitas, rotações e dispositivos. Diferenciar exibição na Home de leitura da caixa de entrada. Manter a entrega confirmada por FCM como requisito dos pushes. Não enviar push para criar um aviso de banner.
- Analisar atualização por eventos no Android e documentar alternativas. O pedido de comparação não liga um serviço de atualização remota.

## Público e primeira visualização confirmados em 18/12/2026

O trabalhador pode ver as oportunidades de outros usuários, inclusive quando também possui perfil de empresa. A conta contratante fica excluída da exibição e do aviso no sininho da própria oportunidade.

O aviso é criado uma única vez por usuário e oportunidade, na primeira exibição real da imagem na Home, sem exigir instalação FCM. A pré-carga e a rotação para um item já registrado não criam novos avisos. O histórico de avisos fica disponível depois do fim da veiculação. O registro de leitura segue o comportamento da gaveta e não decide a vigência.

O app chama `PUT /api/v1/app/home/banners/{id}/visualizacao` com sessão autenticada. O servidor revalida a elegibilidade, monta o texto com vagas e a primeira jornada e grava uma única vez. Se a gravação falhar, uma nova entrada permite outra tentativa. A aplicação não interpreta a confirmação de entrega do push como visualização do banner.

Na retomada da mesma sessão, a imagem ainda vigente permanece durante a revalidação. A resposta mais recente determina a lista e a falha de consulta retorna ao conteúdo padrão. A troca de usuário descarta o conteúdo.

[Resultados](validation.md) · [Análise das opções](alternativas.md) · [Tarefas](tasks.md)
