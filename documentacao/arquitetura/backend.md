# Backend Kotlin

Local: `backend/`. Build: Gradle Kotlin DSL; runtime: Java 21.

| Arquivo ou diretório em src/main/kotlin/br/com/openfinance | Responsabilidade |
| --- | --- |
| api/Server.kt | Servidor HTTP local, rotas, respostas e erros. Ponto de entrada da API: ServerKt. |
| api/ConnectionRegistry.kt | Configuração local, resolução da conexão e fixtures multi-banco. |
| api/ConsolidatedStatement.kt | Validação da seleção, consultas por banco, isolamento de falhas e resumos por moeda. |
| api/BillingService.kt | Validação do item, contas/cartões, paginação e relatórios de faturas/extrato. |
| api/AccountStatement.kt | Período, entradas, saídas, pendências e resumos do extrato. |
| api/ExcelExport.kt | Arquivo XLSX com Apache POI. |
| api/BillingDemoTransport.kt | Fixtures offline do servidor de demonstração. |
| pluggy/ | Autenticação, transporte HTTP, retentativas e adaptador do provedor. |
| Config.kt | Leitura da configuração local e variáveis do ambiente. |
| Main.kt | CLI original de sandbox, diferente do servidor HTTP. |

Testes ficam em `backend/src/test/kotlin`. Resultados do build ficam em `backend/build`.

## Regras principais

Faturas usam o vínculo billId; não são estimadas pelo mês da compra. A visão completa permanece no JSON. O XLSX usa lançamentos POSTED e exclui pagamentos identificados da própria fatura, mantendo estornos. Totais usam BigDecimal; diferenças são informadas sem inventar ajustes.

Compras estrangeiras usam o valor convertido do provedor quando a moeda da conta corresponde à fatura. Sem conversão, a consulta retorna amount null e avisos; a exportação é bloqueada se uma linha exportável estiver sem conversão. As exportações XLSX atuais aceitam BRL. A prévia exporta pendentes selecionados, excluindo pagamentos; os extratos exportam confirmados, com saídas negativas.

O extrato percorre transações disponíveis e filtra localmente o intervalo inclusivo. Resumos consideram somente POSTED; PENDING e status desconhecidos ficam separados. Entradas e saídas têm valores positivos; o fluxo líquido é entradas menos saídas, não saldo inicial/final.

## HTTP

Escuta em 127.0.0.1:8080. Há proteção de Host/origem e respostas no-store. Sem autenticação de usuários, o serviço destina-se ao uso local. A referência completa está em [rotas](../api/rotas.md).

### Cartões unificados

`UnifiedCards` valida a seleção, resolve os IDs antes das consultas e chama `BillingService.cards()` sequencialmente por banco. Retorna cartões com `connectionId` e `connectionName`, status por banco e resultado completo/parcial/falha. Reutiliza a validação de escopo existente; não consulta nem soma faturas nessa listagem. Consulte o [contrato](../api/cartoes-unificados.md).

A lista unificada de cartões não agrega gastos. ConsolidatedStatement resolve IDs antes das consultas e omite integralmente um banco se alguma de suas contas falhar. JSON pode retornar resultado parcial; a exportação exige resultado completo. A API é de leitura (GET), não um CRUD completo: não cria nem altera recursos bancários. Consulte [regras financeiras](regras-financeiras.md).
