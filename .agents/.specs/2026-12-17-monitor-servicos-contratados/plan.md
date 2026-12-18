# Plano de implementação

1. Usar servico_contratado como fila persistente. Adicionar reserva, tentativas, vínculo com o disparo e índice parcial em um novo changeset. Gravar o IBGE na oportunidade. Manter os dados legados sem atribuição geográfica presumida.
2. Usar @EnableScheduling e @Scheduled com configuração externa. Limitar concorrência e reservar somente quando houver executor disponível. Separar a reserva transacional da chamada externa.
3. Especializar o processamento por tipo de serviço. Para PUSH, verificar pagamento, ambiente, validade e público antes de entregar cada lote ao Firebase. Compartilhar o transporte multicast e as tabelas de histórico com Marketing.
4. Reutilizar o mesmo disparo nas recuperações. Manter o resultado individual das entregas e a próxima tentativa no banco. Cobrir relógio, reservas, público municipal, lotes, retomada, falhas e limite de tentativas com testes controlados.
5. Conferir o destino, validar o changelog, revisar a prévia e aplicar no PostgreSQL local autorizado. Validar a inicialização com Hibernate e o agendador desligado para evitar disparos reais.
