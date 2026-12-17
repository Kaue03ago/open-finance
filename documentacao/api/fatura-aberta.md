# Prévia da fatura em aberto

`GET /api/v1/connections/{connectionId}/cards/{cardId}/open-bill`

Valida o cartão dentro da conexão e consulta todas as páginas de transações disponíveis. Seleciona somente `PENDING` sem `creditCardMetadata.billId`. Filtra também pela data do lançamento dentro de um período inclusivo; não atribui vencimento oficial.

A Pluggy documenta que faturas podem só aparecer após fechamento ou vencimento, dependendo da instituição. Transações recentes podem chegar pendentes sem vínculo; algumas compras e parcelas só chegam quando a fatura é disponibilizada. Fontes: [considerações](https://v1.docs.pluggy.ai/docs/considerations-faq) e [ciclo de parcelas](https://docs.pluggy.ai/en/docs/products/credit-card-installments).

## Resposta

- `card`: identificação e moeda do cartão.
- `bill: null` e `isOpenPreview: true`: não representa fatura oficial emitida.
- `transactions`: todos os pendentes sem vínculo, incluindo pagamentos para conferência.
- `previewTransactions`: mesmos lançamentos, excluindo pagamentos identificados pelas regras existentes.
- `previewTotal`: subtotal dos lançamentos dessa prévia; `null` quando falta conversão. Lista vazia resulta em subtotal zero dos dados disponíveis, sem afirmar ausência de gastos.
- `excludedPaymentCount`: pagamentos retirados da visão principal.
- `unclassifiedTransactionCount`: lançamentos sem billId de status diferente de PENDING, que não foram atribuídos à prévia.
- `currency`, `fetchedAt`, `warnings`: moeda, instante da consulta e limitações.

Compras são positivas e estornos negativos. Conversões usam apenas valores fornecidos pelo provedor, assim como nas faturas vinculadas. O saldo do cartão não substitui o total da fatura. Não há garantia de que todos os pendentes pertençam a um único vencimento.

Use `/open-bill/export?dateFrom=YYYY-MM-DD&dateTo=YYYY-MM-DD` no mesmo prefixo do cartão para baixar a prévia em XLSX. As rotas existentes de faturas vinculadas e Excel continuam com as regras anteriores. A consulta não força sincronização bancária e não persiste dados.

Erros seguem o padrão das consultas individuais: cartão fora da conexão retorna 404; falhas de coleta ou consentimento não são convertidas em lista vazia. Aceita opcionalmente o par dateFrom/dateTo, validado como no extrato. Par incompleto, invertido ou parâmetros extras retornam 400 INVALID_PERIOD.

## Intervalo da prévia

Exemplo: `GET /api/v1/connections/{connectionId}/cards/{cardId}/open-bill?dateFrom=2026-10-29&dateTo=2026-11-28`.

Sem datas, usa o dia posterior ao fechamento mais recente disponível e estima o próximo fechamento adicionando um mês. Só utiliza fechamentos cujo próximo ciclo estimado ainda alcance a data atual. Sem um fechamento recente, sugere o último dia do mês anterior até o último dia do mês atual (calendário de São Paulo). Em novembro de 2026: 31/10 a 30/11, excluindo parcelas datadas de dezembro.

O retorno inclui `period.dateFrom`, `period.dateTo`, `period.source` (USER, PREVIOUS_CLOSING_ESTIMATE ou CALENDAR_ESTIMATE) e `excludedOutsidePeriodCount`. Totais e listas usam o mesmo filtro. A data vem do lançamento do provedor, sem mudar o dia pelo fuso. Datas sugeridas não comprovam o ciclo: ajuste na interface para incluir, por exemplo, 29/10 quando necessário. Fechamentos podem variar; adicionar um mês é uma estimativa. O filtro não elimina outras limitações da prévia.

O Excel da prévia mantém as colunas Item, Descrição, Data, Valor e Cor. Inclui compras e estornos pendentes do período, excluindo pagamentos. Arquivo e aba identificam a prévia; o comentário no cabeçalho Valor registra o intervalo, subtotal, data da consulta e avisos. Exportação em BRL, bloqueada quando falta conversão. No frontend, o download usa o exportId do relatório exibido, sem consultar novamente o provedor. O backend mantém até 32 relatórios de cartão em memória por até 15 minutos; após expiração, reinício ou descarte por limite, atualize a consulta. As rotas diretas de exportação continuam consultando o provedor.
