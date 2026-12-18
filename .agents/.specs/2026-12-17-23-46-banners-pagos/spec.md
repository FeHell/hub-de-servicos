# Banners de oportunidades
- Apenas cartão ou PIX confirmado e persistido como PAGO no pagamento e na contratação entra na fila de geração. Um único criativo HCTI por oportunidade, reutilizado pelos períodos. Sem cobrança nova, POST na Home ou transação durante a rede.
- Monitor existente e credenciais HCTI do ambiente global. Reserva concorrente e marca de envio persistida. Falhas identificáveis, retentativa automática segura, reprocessamento manual restrito ao administrador para erros definitivos ou ambíguos. Sem expor chaves, dados bancários ou detalhes de pagamento.
- API autenticada do app, da mesma aplicação e ambiente. Vigência do serviço em [início,fim), pagamento atual confirmado, execução preparada, sem cancelamento nem estorno. Manter períodos contíguos, nunca cobrir lacunas. Hora do servidor, jornadas no horário de São Paulo.
- Público confirmado pelo usuário em 17/12. Todos os trabalhadores, incluindo perfil duplo, em qualquer município, exceto a própria empresa. Rotação automática local com setas, detalhes locais ao toque, sem polling. Remover vencidos com a Home aberta. Falha ou lista vazia conserva a apresentação original.
- Arte móvel com paleta gastronômica, ícones vetoriais, vagas e jornadas reais. Resumir excesso na imagem, preservando todas as funções e jornadas nos detalhes. Sem destino de empresa ou dados de contato.
- Sem novas credenciais ou argumentos da IDE. A primeira validação usou integrações simuladas. Em 18/12, o usuário autorizou a validação externa em DEV e o consumo de créditos HCTI necessários. Usar o pagamento DEV já confirmado para evitar nova cobrança. Não enviar notificações nem alterar a seleção de ambiente.

## Comportamento entregue
- O monitor prepara uma imagem por oportunidade a partir da primeira janela de banner paga e não cancelada. Aproveita a mesma URL em todos os períodos da oportunidade. O servidor une períodos consecutivos, preservando lacunas.
- A Home obtém a hora do servidor, os limites da janela e os detalhes de cada oportunidade em `GET /api/v1/app/home/banners`. Usa o relógio monotônico para retirar anúncios expirados. Novos anúncios, cancelamentos e estornos posteriores à resposta aparecem na próxima entrada.
- A arte de 352 × 188 em escala 3 usa até três funções curtas ou destaca uma função longa, a primeira jornada de trabalho e contadores para os itens adicionais. Os detalhes mostram a lista completa.
- A rotação local usa 8 segundos como padrão de interface. Pausa enquanto o diálogo estiver aberto. As setas permitem navegação manual, inclusive com animações desativadas ou exploração por toque.
- A consulta de consumo usa `usage:read`. A criação utiliza `images:create` na chave do ambiente global e requer o monitor e o serviço ativos. O painel permite reprocessar uma falha, se ainda houver período válido ou futuro e pagamento confirmado. O aviso orienta a verificar o histórico do provedor antes de gastar outro crédito.

[Validação e prévias](validation.md) · [Arquivos alterados](arquivos.md)

[Validação externa em DEV com imagem real](dev/validacao.md)
