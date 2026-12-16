# Rotas da API local OpenFinance

Base: `http://127.0.0.1:8080`

Inicie pelo IntelliJ executando a função `main` de `api/Server.kt` (`ServerKt`), com a raiz do projeto como diretório de trabalho. Alternativamente: `./backend/gradlew -p backend serve` no Git Bash. Para testar sem credenciais nem chamadas externas, use `./backend/gradlew -p backend serve --args='--demo'`.

Todas as rotas usam **GET**, sem corpo de requisição. Podem ser abertas no navegador ou chamadas pelo Postman/curl. Não envie credenciais Pluggy nas URLs: o backend faz a autenticação no provedor. O servidor local não possui autenticação de usuários e deve permanecer restrito à máquina local.

## Seleção de conexão

`GET /api/v1/connections` lista os bancos cadastrados (id e name). As rotas de contas, cartões e faturas abaixo já incluem o prefixo `/api/v1/connections/{connectionId}`. Substitua connectionId pelo identificador interno retornado na listagem. Os parâmetros e respostas são os mesmos. `/health` permanece independente.

As URLs sem connectionId nos exemplos legados funcionam somente com uma conexão. Com múltiplas conexões, retornam `400 CONNECTION_REQUIRED`. Na demonstração existem duas: demo-1 e demo-2. Por exemplo: `/api/v1/connections/demo-1/cards`.

Veja [configuração de múltiplos bancos](../guias/multiplos-bancos.md).

## Lista completa

| Método | Caminho | Retorno |
| --- | --- | --- |
| GET | `/api/v1/connections/{connectionId}/accounts/{accountId}/statement/export?dateFrom=2026-11-01&dateTo=2026-11-30` | Excel do extrato individual. |
| GET | `/api/v1/statements/export?connectionIds=banco-a,banco-b&dateFrom=2026-11-01&dateTo=2026-11-30` | Excel do extrato consolidado. |
| GET | `/api/v1/connections/{connectionId}/accounts` | Contas bancárias do item configurado. |
| GET | `/api/v1/connections/{connectionId}/accounts/{accountId}/statement?dateFrom=2026-10-01&dateTo=2026-10-31` | Extrato por período. |
| GET | `/api/v1/connections` | Lista pública de conexões cadastradas (id e name). |
| GET | `/api/v1/statements?connectionIds=banco-a,banco-b&dateFrom=2026-11-01&dateTo=2026-11-30` | Extrato consolidado de todas as contas dos bancos selecionados. |
| GET | `/api/v1/cards/unified?connectionIds=banco-a,banco-b` | Cartões dos bancos selecionados, com origem e status por banco. Veja [contrato](cartoes-unificados.md). |
| GET | `/health` | Estado do servidor local. |
| GET | `/api/v1/connections/{connectionId}/cards` | Lista de cartões do item configurado. |
| GET | `/api/v1/connections/{connectionId}/cards/{cardId}/open-bill/export?dateFrom=2026-10-31&dateTo=2026-11-30` | Excel da prévia no período (XLSX). |
| GET | `/api/v1/connections/{connectionId}/cards/{cardId}/open-bill` | Prévia dos lançamentos pendentes sem vínculo de fatura. Veja [limitações](fatura-aberta.md). |
| GET | `/api/v1/connections/{connectionId}/cards/{cardId}/bills` | Lista de faturas do cartão. |
| GET | `/api/v1/connections/{connectionId}/bills/{billId}` | Relatório da fatura com lançamentos e totais. |
| GET | `/api/v1/connections/{connectionId}/bills/{billId}/transactions` | Mesmo relatório da rota anterior. |
| GET | `/api/v1/connections/{connectionId}/bills/{billId}/export?format=xlsx` | Download da planilha Excel. |

Não existem rotas de criação, edição, exclusão, conexão bancária ou listagem de investimentos nesta versão. A raiz `/` retorna `404 NOT_FOUND`; não há página visual.

## 1. Verificar o servidor

```text
http://127.0.0.1:8080/health
```

Resposta `200`:

```json
{"status":"UP"}
```

Esse resultado não testa credenciais, acesso à Pluggy nem conexão bancária.

## 2. Listar cartões

```text
http://127.0.0.1:8080/api/v1/connections/{connectionId}/cards
```

Retorna um array com `id`, `name`, `currency` e `balance`. Copie o `id` do cartão desejado para o próximo passo. Uma lista vazia significa que não foram encontrados cartões no item consultado.

O saldo do cartão não deve ser confundido com o total de uma fatura específica. As rotas individuais consultam a conexão selecionada. A rota /api/v1/statements oferece o extrato consolidado, sem consolidar faturas.

## 3. Listar faturas do cartão

Substitua `CARD_ID` pelo `id` retornado na lista de cartões:

```text
http://127.0.0.1:8080/api/v1/connections/{connectionId}/cards/CARD_ID/bills
```

Retorna um array com `id`, `cardId`, `dueDate`, `totalAmount`, `currency` e, quando disponível, `closingDate`.

Selecione a fatura pelo vencimento e copie seu **`id`**, não o `cardId`. Não presuma que a primeira fatura da lista seja a mais recente. A lista contém as faturas disponibilizadas pelo provedor.

## 4. Consultar uma fatura e seus lançamentos

As duas URLs abaixo retornam o mesmo objeto completo, e não somente um array de transações:

```text
http://127.0.0.1:8080/api/v1/connections/{connectionId}/bills/BILL_ID
http://127.0.0.1:8080/api/v1/connections/{connectionId}/bills/BILL_ID/transactions
```

| Campo | Significado |
| --- | --- |
| `card`, `bill` | Cartão e fatura selecionados. |
| `fetchedAt` | Instante da consulta do relatório, não da última sincronização bancária. |
| `transactions` | Todos os lançamentos retornados com vínculo à fatura, inclusive pagamentos. |
| `transactionTotal`, `difference` | Soma integral e total da fatura menos essa soma. |
| `exportTransactions` | Lançamentos confirmados (`POSTED`) destinados à planilha, excluindo pagamentos identificados da fatura. |
| `exportTotal`, `exportDifference` | Soma exportável e total da fatura menos essa soma. |
| `excludedPaymentCount` | Quantidade de pagamentos retirados da exportação. |
| `excludedUnpostedCount` | Quantidade de outros lançamentos sem status confirmado, retirados da exportação. |
| `unlinkedTransactionCount` | Transações retornadas do cartão sem vínculo de fatura; não atribuídas por data. |
| `warnings` | Avisos para conferência. |

Cada lançamento contém `id`, `item`, `description`, `date`, `amount`, `currency`, `status`, `color`, `operationType`, `isBillPayment`, `paymentIdentification`, `originalAmount`, `originalCurrency` e `conversionMissing`.

`amount` usa a moeda da fatura: compras/débitos positivos e créditos/estornos negativos. `originalAmount` e `originalCurrency` preservam o valor e a moeda informados pelo provedor, inclusive sua convenção original de sinal. `description` contém informações de parcela quando disponíveis.

Para compras estrangeiras, usa-se `amountInAccountCurrency` do provedor somente se a moeda da conta corresponder à fatura. Sem conversão segura, `amount` fica `null`, `conversionMissing` fica `true` e os totais afetados ficam `null`. A consulta continua disponível com aviso; não há cotação calculada pela aplicação.

Os lançamentos são vinculados por identificador de fatura, não pelo mês da compra. `totalAmount` representa o total informado da fatura, não uma compra adicional. Diferenças de totais não são preenchidas com lançamentos artificiais.

## 5. Baixar a planilha

```text
http://127.0.0.1:8080/api/v1/connections/{connectionId}/bills/BILL_ID/export?format=xlsx
```

O navegador baixa `fatura-BILL_ID.xlsx`. O parâmetro `format=xlsx` é opcional: `/export` também gera XLSX. Outros formatos não são aceitos.

Colunas: **Item | Descrição | Data | Valor | Cor**. A data é uma célula de data, o valor é numérico em reais e Cor fica em branco. Pagamentos identificados da fatura e lançamentos não confirmados não entram; estornos confirmados permanecem negativos.

O cabeçalho Valor contém um comentário com totais, diferença e avisos. Uma diferença de totais não bloqueia o arquivo. Falta de conversão em qualquer lançamento exportável bloqueia o download, sem omitir silenciosamente a compra. A versão atual exporta somente faturas em BRL.

Cabeçalhos HTTP do download:

| Cabeçalho | Conteúdo |
| --- | --- |
| `Content-Type` | `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` |
| `Content-Disposition` | Anexo com nome do arquivo. |
| `X-Bill-Total` | Total informado da fatura. |
| `X-Export-Total` | Total dos lançamentos exportados. |
| `X-Reconciliation-Difference` | Total informado menos total exportado. |
| `X-Excluded-Payment-Count` | Pagamentos excluídos. |
| `X-Warning-Count` | Quantidade de avisos no relatório. |

## Exemplo completo no Git Bash — dados fictícios

Com o servidor iniciado em modo `--demo`, execute em outro terminal:

```bash
curl --fail http://127.0.0.1:8080/health
curl --fail http://127.0.0.1:8080/api/v1/connections/demo-1/cards
curl --fail http://127.0.0.1:8080/api/v1/connections/demo-1/cards/00000000-0000-4000-8000-000000000011/bills
curl --fail http://127.0.0.1:8080/api/v1/connections/demo-1/bills/00000000-0000-4000-8000-000000000012
curl --fail http://127.0.0.1:8080/api/v1/connections/demo-1/bills/00000000-0000-4000-8000-000000000012/transactions
mkdir -p output
curl --fail --output output/fatura-demo.xlsx 'http://127.0.0.1:8080/api/v1/connections/demo-1/bills/00000000-0000-4000-8000-000000000012/export?format=xlsx'
```

Para dados reais, use os IDs obtidos nas consultas locais. Não compartilhe credenciais ou respostas financeiras completas. Os IDs acima funcionam apenas na demonstração.

## Erros e restrições

Erros retornam JSON no formato:

```json
{"code":"NOT_FOUND","message":"Rota não encontrada."}
```

| HTTP | Código | Interpretação |
| --- | --- | --- |
| 400 | `CONNECTION_REQUIRED` | Rota individual sem conexão em instância com vários bancos. |
| 400 | `INVALID_PERIOD` | Datas inválidas, ausentes ou invertidas. |
| 400 | `INVALID_QUERY` | Parâmetros não suportados; somente a exportação aceita `format=xlsx`. |
| 403 | `REAL_DATA_DISABLED` | A configuração não habilitou leitura de item real. |
| 403 | `LOCAL_ONLY`, `ORIGIN_DENIED` | Host ou origem bloqueados pela proteção local. |
| 404 | `NOT_FOUND` | Rota, cartão ou fatura não encontrado no escopo configurado. |
| 405 | `METHOD_NOT_ALLOWED` | Método diferente de GET. |
| 409 | `ITEM_NOT_READY` | Coleta do item não terminou com sucesso. |
| 409 | `CONSENT_EXPIRED` | Consentimento informado está vencido. |
| 409 | `BILL_LINK_UNAVAILABLE` | Não foi possível identificar os lançamentos da fatura com segurança. |
| 409 | `INCOMPLETE_STATEMENT` | Extrato consolidado incompleto; exportação bloqueada. |
| 409 | `CURRENCY_MISMATCH` | Exportação sem conversão para algum lançamento exportável. |
| 422 | `UNSUPPORTED_CURRENCY` | Exportação fora de BRL. |
| 422 | `EXPORT_LIMIT` | Exportação excede 100 mil linhas. |
| 502 | Outros códigos do adaptador | Falha de acesso ao provedor, rede, contrato ou paginação; o código indica a causa. |
| 500 | `INTERNAL_ERROR` | Falha interna não prevista. |

Extratos individual/consolidado e suas exportações exigem dateFrom e dateTo. A prévia aberta e sua exportação aceitam o par opcional; sem ele sugerem um período. Listagem de cartões e faturas vinculadas não usam esse filtro. Não há paginação pública nem filtro itemId nas URLs. A paginação do provedor é percorrida internamente. As consultas não forçam atualização bancária. Respostas usam `Cache-Control: no-store`; evite consultas automáticas repetidas sem necessidade. Um futuro frontend em outra origem exigirá configuração específica: CORS externo está bloqueado.

## Extrato da conta bancária por período

Liste as contas em `http://127.0.0.1:8080/api/v1/connections/{connectionId}/accounts`. Use o `id` da conta, não o identificador do cartão ou da fatura:

```text
http://127.0.0.1:8080/api/v1/connections/{connectionId}/accounts/ACCOUNT_ID/statement?dateFrom=2026-10-01&dateTo=2026-10-31
```

Datas obrigatórias em YYYY-MM-DD, incluindo ambos os extremos. Para um único dia, repita a data. Datas inválidas, período invertido, parâmetros extras ou repetidos retornam `400 INVALID_PERIOD`.

Retorno: `account`, `currency`, `period`, `fetchedAt`, `summary`, `dailySummary`, `inflows`, `outflows`, `pending`, `unclassified` e `warnings`. `summary` e cada entrada diária contêm `inflowCount`, `inflowTotal`, `outflowCount`, `outflowTotal`, `netFlow` e `transactionCount`. Somente POSTED entra nesses resumos. Dias sem movimentos confirmados não aparecem em dailySummary. Status ausentes ou desconhecidos ficam em unclassified.

Valores de entrada e saída são positivos; netFlow = entradas menos saídas. Valores em outra moeda usam a conversão do provedor quando disponível; sem ela, o lançamento permanece visível, com amount null e conversionMissing true, e os totais afetados ficam null. Os valores originais são preservados. Os cálculos usam BigDecimal.

A data é o dia informado no timestamp do provedor, sem converter o fuso. A aplicação percorre os cursores disponíveis e filtra o período localmente; não força sincronização, não assegura cobertura histórica integral e não retorna resultado parcial em falhas de paginação. Movimentos duplicados ou de outra conta invalidam a resposta. Essa estratégia pode consultar mais dados que o período pedido.

O balance retornado em account é o saldo informado atualmente pelo provedor, não saldo inicial ou final do período. Transferências, aplicações, resgates e pagamentos de cartão permanecem como movimentações; não representam necessariamente receitas/despesas. Esta rota retorna JSON; acrescente /export ao caminho antes da query para obter o Excel do extrato.

## Extrato consolidado

A rota `GET /api/v1/statements` aceita `connectionIds` separados por vírgula, `dateFrom` e `dateTo`. Retorna totais por moeda, situação de cada banco e lançamentos com origem. Consulte o [contrato e exemplos completos](extrato-consolidado.md). As rotas individuais continuam disponíveis.

### Excel dos extratos

As rotas de extrato com `/export` retornam XLSX e aceitam os mesmos filtros obrigatórios das consultas JSON. Colunas: Item, Descrição, Data, Valor e Cor. Somente entradas e saídas confirmadas, em ordem de data; saídas positivas em tabela própria. A descrição identifica a conta e, no consolidado, o banco e o ID da conta. Pendentes e não classificados ficam fora; pagamentos de cartão e transferências permanecem. Sem compensação entre contas próprias.

Consolidado incompleto retorna `409 INCOMPLETE_STATEMENT`, sem arquivo. Contas fora de BRL retornam `422 UNSUPPORTED_CURRENCY`; valor confirmado sem conversão retorna `409 CURRENCY_MISMATCH`. Limite de 100 mil linhas. Extrato vazio válido gera somente cabeçalhos. O comentário em Valor registra período, instante da consulta e avisos.

Atualização de 01/12/2026: o Excel de extratos usa duas tabelas na mesma aba (Entradas em A:E e Saídas em G:K), com valores positivos. Fundo das entradas azul-claro 1 (#6FA8DC), saídas vermelho-claro 3 (#F4CCCC); Cor permanece vazia. Faturas e prévias de cartão mantêm suas regras de sinais. O filtro de tipo no extrato individual afeta os lançamentos exibidos; resumos e exportação continuam completos no período. O menu pode ser recolhido e expandido pelo botão no canto superior esquerdo.

### Exportação do relatório de cartão exibido

As consultas de fatura fechada e prévia retornam `exportId`. O frontend baixa `GET /api/v1/exports/{exportId}` (sem prefixo de conexão ou parâmetros), usando o relatório já consultado. Não há nova chamada à Pluggy neste download. As regras de exclusão de pagamentos, status e conversão continuam aplicadas; o arquivo corresponde à tabela exportável, não à tabela de auditoria.

Os relatórios ficam somente em memória, por até 15 minutos, limitados a 32 por processo. Expiração, descarte ou reinício retornam HTTP 410 `EXPORT_EXPIRED`; atualize a tela para obter outro identificador. As rotas diretas `/bills/{id}/export` e `/cards/{id}/open-bill/export` continuam disponíveis e realizam uma nova consulta. Exportações de extrato também continuam realizando nova consulta.
