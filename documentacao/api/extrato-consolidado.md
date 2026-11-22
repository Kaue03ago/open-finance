# Extrato consolidado

## Requisição

```text
GET /api/v1/statements?connectionIds=santander,itau&dateFrom=2026-11-01&dateTo=2026-11-30
```

- connectionIds: de 1 a 100 identificadores internos cadastrados, separados por vírgula, sem repetições. Não envie itemIds.
- dateFrom e dateTo: datas YYYY-MM-DD, intervalo inclusivo e início menor ou igual ao fim.
- Todos os parâmetros são obrigatórios. Parâmetros repetidos ou extras são recusados.
- Uma conexão desconhecida retorna 404 antes de consultar qualquer banco. Lista inválida retorna 400 INVALID_QUERY; período inválido retorna 400 INVALID_PERIOD.

Para consultar todos os bancos, obtenha os IDs em GET /api/v1/connections e envie todos. Não há palavra especial all. Para apenas um banco, envie um único ID.

## Resposta

| Campo | Conteúdo |
| --- | --- |
| status | COMPLETE, PARTIAL ou FAILED. |
| partial | true quando ao menos um banco falhou, inclusive se todos falharam. |
| period | Intervalo efetivamente consultado. |
| fetchedAt | Instante de montagem do relatório; não é a data de sincronização bancária. |
| connections | Bancos selecionados, situação, quantidade de contas e summaryByCurrency de cada banco. |
| summaryByCurrency | Totais dos bancos bem-sucedidos, separados por moeda. |
| dailySummary | Totais confirmados agrupados por dia e moeda. |
| inflows, outflows | Movimentos POSTED separados por direção. |
| pending, unclassified | Pendências e status não confirmados, fora dos totais. |
| warnings | Limitações de cobertura, conversão e resultados parciais. |

Cada lançamento contém connectionId, connectionName, accountId e accountName, além dos campos do extrato individual. A identidade de uma linha é composta por conexão, conta e id da transação. Linhas de contas diferentes não são deduplicadas por descrição, data ou valor.

Cada resumo monetário contém currency, inflowCount, outflowCount, transactionCount, inflowTotal, outflowTotal e netFlow. Os valores são calculados com BigDecimal. Falta de conversão em um lançamento confirmado mantém as contagens e torna null os totais afetados. Não há um total geral que misture moedas. Dias sem movimentos confirmados não aparecem no resumo diário.

## Falhas parciais

Uma consulta consolidada válida retorna HTTP 200 com o relatório, mesmo quando status é PARTIAL ou FAILED. O consumidor deve conferir status e partial, não somente HTTP.

Cada banco tem status SUCCESS, NO_ACCOUNTS ou FAILED. Se qualquer conta de um banco falhar, todos os dados daquele banco são excluídos do resultado: accountCount e summaryByCurrency ficam null, e error informa código e mensagem segura. Dados já obtidos de outras contas daquele banco não são apresentados como um resultado completo.

Se todos os bancos falharem, summaryByCurrency e listas de lançamentos ficam vazias; a interface mostra indisponibilidade, não um resumo financeiro com zeros. Uma conexão sem contas tem NO_ACCOUNTS, sem erro. Uma conta consultada com sucesso mas sem movimentos no período pode ter resumo zero na respectiva moeda.

COMPLETE significa que todas as conexões selecionadas foram consultadas sem falha; não garante que o provedor tenha fornecido todo o histórico bancário.

## Escopo

Inclui todas as contas BANK retornadas em cada conexão, sem cartões. Consulta as conexões sequencialmente para evitar uma rajada de chamadas ao provedor. Pode levar mais tempo com vários bancos e históricos extensos. A paginação e o filtro de período usam a implementação do extrato individual; não há sincronização bancária forçada ou cache.

Transferências entre contas próprias permanecem como entrada e saída. Os totais são movimentação bruta, não receitas, despesas, patrimônio ou lucro. A exportação XLSX está disponível em `/api/v1/statements/export` com os mesmos filtros; exige resultado completo e contas em BRL. As faturas e seus downloads continuam individuais.

## Demonstração

Com o backend em --demo:

```bash
curl --fail 'http://127.0.0.1:8080/api/v1/statements?connectionIds=demo-1,demo-2&dateFrom=2026-11-01&dateTo=2026-11-30'
```

A fixture tem entrada total de 3000 BRL, saída de 50 BRL e fluxo líquido de 2950 BRL para os dois bancos. São dados fictícios. A demonstração não lê .env nem connections.local.json.
