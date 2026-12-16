> Arquivo histórico, preservado em 29/11/2026. Não usar como guia atual. Preços, versões, marcos pendentes e afirmações de escopo refletem a fase inicial e podem estar superados. Consulte [a integração atual](../integracoes/pluggy.md).

> Registro histórico da integração. Comandos atuais estão no [guia de execução](../guias/execucao-local.md). Planos, preços e cobertura citados devem ser reconfirmados no provedor.

# Validação do provedor — 01/11/2026

## Acesso e preço

O [quickstart](https://docs.pluggy.ai/en/docs/quickstart) orienta cadastro e criação de aplicação no Dashboard e informa que novas aplicações têm acesso a conectores sandbox. A [página do produto](https://www.pluggy.ai/produtos/pluggy-api) anuncia sandbox gratuito e disponível no cadastro.

A [página de preços](https://www.pluggy.ai/precos) publica Dados a partir de R$ 2.500/mês, até 500 conexões ativas, e teste de produção por 15 dias sem cartão. Também informa acesso pessoal gratuito via conector MeuPluggy, que lê dados previamente conectados no portal Meu Pluggy; são até cinco conexões ativas por titular, sem SLA/contrato e sem categorização automática. O fluxo do portal é diferente do onboarding comercial.

Conclusão: Pluggy serve à prova de conceito de sandbox. Para produção pessoal, investigar primeiro MeuPluggy; não presumir necessidade do plano comercial. Elegibilidade da conta concreta, limites de requisições e disponibilidade dos bancos escolhidos ainda precisam ser confirmados no cadastro/fornecedor. Nenhum plano foi contratado e o teste de produção não foi ativado por este projeto.

## Contratos consultados antes da implementação

| Função | Contrato | Fonte oficial |
| --- | --- | --- |
| Autenticar | `POST /auth`, corpo `clientId` e `clientSecret`, retorno `apiKey`; cabeçalho `X-API-KEY` nas leituras | [Quickstart](https://docs.pluggy.ai/en/docs/quickstart) |
| Validar sandbox e estado | `GET /items/{id}`, `connector.isSandbox`, `status`, `executionStatus` | [Retrieve Item](https://docs.pluggy.ai/en/reference/items/items-retrieve) |
| Listar contas | `GET /accounts?itemId=…`, envelope `page`, `totalPages`, `results` | [Accounts](https://docs.pluggy.ai/en/reference/account/accounts-list) |
| Ler transações | `GET /v2/transactions?accountId=…`; `next` é query opaca, termina em `null` | [Transactions por cursor](https://docs.pluggy.ai/en/reference/transaction/transactions-list-by-cursor) |
| Modelos de dados | Campos e enumerações validados na especificação pública | [OpenAPI](https://docs.pluggy.ai/openapi/pluggy-api.json) |

O [guia de conceitos](https://v2.docs.pluggy.ai/en/reference/basic-concepts) informa descontinuação de `GET /transactions` em 31/12/2026; por isso o projeto usa `/v2/transactions`. A referência de contas lista somente `itemId` e `type` como filtros, embora o guia geral documente `page` nos endpoints anteriores à v2. O adaptador pede páginas adicionais apenas se `totalPages` exigir e rejeita páginas repetidas. Esse comportamento deverá ser confirmado com o sandbox autenticado.

Segundo o [guia de sandbox](https://docs.pluggy.ai/en/docs/guides/sandbox), o host é compartilhado com produção, os dados são sintéticos e podem mudar, e itens sem atualização por mais de 30 dias podem ser removidos. Não existe um host separado usado por este projeto. Não foi encontrado, nas páginas consultadas, um número garantido de requisições gratuitas de sandbox aplicável a esta conta.

## API de faturas — 02/11/2026

- [Listar faturas](https://docs.pluggy.ai/en/reference/bill/bills-list): `GET /bills?accountId=…`, paginação `page`/`pageSize`; identificador `id`, vencimento `dueDate`, fechamento `billClosingDate`, valor `totalAmount` e moeda `totalAmountCurrencyCode`. O vínculo com o cartão vem do escopo da consulta, pois `accountId` pode não aparecer no objeto retornado.
- [Transações e metadados de cartão](https://docs.pluggy.ai/en/docs/products/transactions): `creditCardMetadata.billId` identifica a fatura quando disponibilizado por Open Finance. `installmentNumber` e `totalInstallments` descrevem parcelas. Não presumir disponibilidade desses campos em todos os conectores.
- A referência de `/v2/transactions` não documenta filtro `billId`; o serviço percorre os cursores do cartão e filtra pelo vínculo exato. Não estima fatura por mês. Valores de crédito são negativos na visão de fatura, débitos positivos.
- A comparação de totais é informativa: encargos e pagamentos podem estar em estruturas próprias da fatura. Esta versão exporta lançamentos retornados, sem fabricar linhas de ajuste.
- Exportação com [Apache POI 6.0.0](https://poi.apache.org/download.html), usando células de texto, data e número conforme o [guia oficial](https://poi.apache.org/components/spreadsheet/quick-guide.html). Serviço HTTP local usa o JDK; não há Spring ou infraestrutura adicional.
- Testes locais não validam acesso real, cobertura do conector Santander nem compatibilidade de credenciais emitidas especificamente no Meu Pluggy.

### Exportar despesas sem pagamentos da fatura

A [referência de transações](https://docs.pluggy.ai/en/reference/transaction/transactions-retrieve) distingue `operationType=PAGAMENTO_FATURA` de compras (`PAGAMENTO`), estornos (`ESTORNO`) e outros tipos. O exportador exclui pagamentos identificados e exporta somente `POSTED`, mantendo estornos e demais créditos confirmados. Quando falta classificação específica, usa uma lista pequena de descrições exatas de pagamento em movimentos `CREDIT`, com aviso explícito; não trata qualquer crédito como pagamento.

A [entidade de fatura](https://docs.pluggy.ai/en/docs/products/credit-card-bills) tem `totalAmount`, além de estruturas próprias para encargos e pagamentos. O total não representa necessariamente um lançamento individual. Divergências entre a soma exportada e esse total permanecem visíveis; a aplicação não inventa compras nem linhas de ajuste para fechar o valor. O JSON mantém tanto a visão integral quanto a visão exportável.

### Dependências da CLI original

O backend foi migrado para Kotlin/JVM a pedido do usuário. Kotlin 2.4.21, Gradle Wrapper 9.3.0 e JDK 21, conforme a [matriz do Kotlin](https://kotlinlang.org/docs/gradle-configure-project.html) e a [compatibilidade do Gradle](https://docs.gradle.org/current/userguide/compatibility.html). A distribuição do Wrapper tem checksum SHA-256 fixado. JSON usa [kotlinx.serialization 1.11.0](https://kotlinlang.org/docs/serialization-get-started.html); testes usam [JUnit 6.1.3](https://docs.junit.org/6.1.3/overview.html). Versões diretas estão em `build.gradle.kts`. HTTP usa o JDK e o leitor local de `.env` não requer biblioteca adicional. Arquivos npm/TypeScript e suas dependências foram removidos.

## Critério para concluir o Marco 1

O usuário já criou a aplicação e o item fictício, conferindo contas e transações no Dashboard. Falta validar a extração local autenticada com `.\gradlew.bat -q run` após preencher `.env`. Registrar apenas o sucesso, a contagem de contas/transações e eventuais diferenças de contrato; não copiar credenciais ou respostas brutas para logs ou commits.
