# Cartões unificados

`GET /api/v1/cards/unified?connectionIds=demo-1,demo-2`

Aceita somente `connectionIds`: de 1 a 100 IDs internos cadastrados, separados por vírgula e sem repetição. Para todos os bancos, envie todos os IDs retornados por `GET /api/v1/connections`. Não existe valor especial `all`. Não envie itemId ou credenciais.

Resposta ilustrativa `200`:

```json
{
  "status": "COMPLETE",
  "partial": false,
  "fetchedAt": "2026-11-12T12:00:00Z",
  "connections": [
    {"id": "demo-1", "name": "Banco 1", "status": "SUCCESS", "cardCount": 1}
  ],
  "cards": [
    {"id": "card-1", "name": "Visa", "type": "CREDIT", "subtype": "CREDIT_CARD", "currency": "BRL", "balance": 100, "connectionId": "demo-1", "connectionName": "Banco 1"}
  ],
  "warnings": []
}
```

O exemplo de resposta corresponde à seleção de apenas `demo-1`. Os valores são fictícios.

Cada cartão preserva os campos da listagem individual e acrescenta sua origem. Use o par `connectionId`/`id` como identidade na interface. `balance` é o saldo informado do cartão, não necessariamente uma fatura. Não há soma de saldos, moedas ou vencimentos.

## Falhas e ausência de cartões

- `COMPLETE`: todos os bancos foram consultados; bancos sem cartões têm `NO_CARDS` e `cardCount: 0`.
- `PARTIAL`: algum banco falhou; somente cartões dos bancos consultados com sucesso são incluídos.
- `FAILED`: todos os bancos falharam; a lista vazia não significa ausência de cartões.
- Banco com falha: `status: FAILED`, `cardCount: null`, `error: {code, message}` com mensagem sanitizada.

Consultas válidas retornam HTTP 200 nesses três estados. Confira `status`, `partial` e `connections`, além do código HTTP. Seleção vazia, repetida ou parâmetros extras retornam `400 INVALID_QUERY`. ID desconhecido retorna `404 NOT_FOUND` antes de consultar qualquer banco.

## Faturas e planilha

Após escolher um cartão, use as rotas existentes:

1. `/api/v1/connections/{connectionId}/cards/{cardId}/bills`
2. `/api/v1/connections/{connectionId}/bills/{billId}/transactions`
3. `/api/v1/connections/{connectionId}/bills/{billId}/export?format=xlsx`

A consulta e o Excel continuam individuais por fatura. Não há exportação conjunta de cartões nesta etapa. Consultas são sob demanda e não persistem resultados em banco de dados.

## Intervalo na interface

A rota de listagem não aceita datas. Os campos da interface seguem para `/api/v1/connections/{connectionId}/cards/{cardId}/open-bill?dateFrom=…&dateTo=…` ao clicar em Ver lançamentos no período. Não há soma histórica de compras nem filtro do saldo da lista. Para uma fatura fechada, o usuário seleciona explicitamente o vencimento nos detalhes.
