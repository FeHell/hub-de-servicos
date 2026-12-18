# Tarefas do monitor de serviços contratados

- [x] Revisar contratação, pagamentos, público, integração FCM e limites de multicast.
- [x] Persistir o município IBGE da oportunidade e o controle de execução, com migration e índices.
- [x] Implementar monitor genérico Spring Scheduling, reserva concorrente, vencimento e recuperação.
- [x] Preparar o push da oportunidade para trabalhadores elegíveis do mesmo município.
- [x] Enviar em lotes de até 500 tokens, processar resultados individuais, retentar falhas transitórias e preservar o histórico.
- [x] Testar seleção, reinício, concorrência, ambiente, autorização, lotes e falhas sem enviar push real.
- [x] Revisar e aplicar a migration local e validar inicialização com Hibernate.
- [x] Registrar funcionamento, evidências e limitações.

## Evidências e limites

Ver [validation.md](validation.md). Ficaram fora desta execução os envios reais, a concorrência com gravações em PostgreSQL e o recebimento em dispositivo físico.
