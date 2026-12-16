# Uso da interface

## Escolher banco

Selecione Banco nos filtros da seção Faturas do cartão ou Extrato da conta. A troca preserva a seção aberta. As opções vêm da configuração local. Ao trocar de banco, as seleções anteriores são descartadas. A configuração é explicada no [guia de múltiplos bancos](multiplos-bancos.md).

## Faturas

Selecione Faturas do cartão, escolha o cartão e o vencimento. Confira total informado, total exportável, diferença e avisos. A tabela principal corresponde aos lançamentos exportáveis. A seção de conferência completa inclui pagamentos e outros lançamentos vinculados.

Baixar Excel gera as colunas Item, Descrição, Data, Valor e Cor. Pagamentos identificados da fatura não entram. Estornos confirmados permanecem negativos. Se faltar conversão de moeda de uma linha exportável, resolva a limitação indicada no relatório antes do download.

## Extrato

Selecione Extrato da conta, escolha a conta, informe De e Até e clique Aplicar período. Os dois dias extremos estão incluídos. Para um dia, repita a data.

Confira entradas, saídas, resultado líquido, tabelas e resumo diário. Pendências e status desconhecidos não entram nos totais principais. Use Baixar Excel do extrato para exportar os confirmados do período.

## Atualização e conferência

Atualizar consulta novamente a API local; não força sincronização com o banco. A interface reflete os dados disponíveis no provedor. Confira o vencimento da fatura e o período aplicado antes de comparar valores. Valor indisponível indica ausência de informação segura, não zero.

## Extrato consolidado

Abra Extrato consolidado na navegação. Marque um banco, vários ou use Selecionar todos. Informe De e Até e clique Consultar. Alterar as caixas não dispara consulta automaticamente. A consulta inclui todas as contas bancárias dos bancos escolhidos.

A tela identifica os bancos e o período do resultado. Se editar os filtros sem consultar novamente, um aviso indica que o resultado ainda corresponde aos filtros anteriores. Entradas, saídas, fluxo líquido e resumo diário ficam separados por moeda. Cada lançamento mostra banco e conta de origem.

Confira Resumo por banco para saber quais foram consultados. O aviso de resultado parcial informa que os bancos com falha ficaram fora dos totais. Se todos falharem, a tela mostra indisponibilidade. Pendências e status desconhecidos permanecem separados. Transferências próprias ainda não são compensadas.

Extrato da conta continua disponível para uma conta específica. Faturas do cartão e download Excel continuam individuais.

## Todos os cartões

Abra **Todos os cartões**, marque um ou mais bancos (ou use **Selecionar todos**) e clique em **Consultar cartões**. A lista mostra banco, nome e saldo informado de cada cartão. Esse saldo não é necessariamente o total da fatura.

Informe o intervalo e use **Ver lançamentos no período** para abrir a prévia do cartão escolhido. Para uma fatura fechada, escolha explicitamente o vencimento na tela de detalhes. A exportação continua sendo de uma fatura de um cartão.

Falhas aparecem por banco e não impedem a consulta dos demais. Alterar os bancos marcados limpa o resultado anterior; consulte novamente para carregar a nova seleção. Ao retornar à lista conjunta, a seleção inicia com todos os bancos.

## Fatura em aberto

No seletor **Fatura · vencimento**, escolha **Em aberto · prévia**. A opção existe mesmo sem faturas fechadas; nesse caso, abre automaticamente. Mostra lançamentos PENDING sem billId recebidos da Pluggy e o subtotal disponível, excluindo pagamentos da visão principal. Compras e parcelas ainda podem estar ausentes e não há vencimento confirmado. Uma lista vazia não confirma fatura zerada. A prévia oferece **Baixar Excel da prévia**, com o intervalo já consultado; a exportação das faturas vinculadas permanece igual. Veja o [contrato e as limitações](../api/fatura-aberta.md).

Na prévia, ajuste **Início da prévia** e **Fim da prévia** e clique em **Aplicar intervalo**. O período efetivamente consultado aparece acima do subtotal, junto com a quantidade excluída. Sem fechamento informado, a sugestão inclui somente o último dia do mês anterior e o mês atual; ajuste o início caso o ciclo comece antes.

O Excel da prévia mantém as colunas Item, Descrição, Data, Valor e Cor. Inclui compras e estornos pendentes do período, excluindo pagamentos. Arquivo e aba identificam a prévia; o comentário no cabeçalho Valor registra o intervalo, subtotal, data da consulta e avisos. Exportação em BRL, bloqueada quando falta conversão. No frontend, o download usa o exportId do relatório exibido, sem consultar novamente o provedor. O backend mantém até 32 relatórios de cartão em memória por até 15 minutos; após expiração, reinício ou descarte por limite, atualize a consulta. As rotas diretas de exportação continuam consultando o provedor.

## Excel dos extratos

Após consultar **Extrato da conta** ou **Extrato consolidado**, clique em **Baixar Excel do extrato**. O download usa a seleção efetivamente consultada, não alterações ainda não aplicadas. A API consulta novamente o provedor, portanto pode haver atualização dos dados entre tela e arquivo. Entradas e saídas são positivas e ficam em tabelas separadas; somente confirmados entram no arquivo. No consolidado, resolva falhas de bancos antes de exportar. O formato segue Item, Descrição, Data, Valor e Cor, com a origem na Descrição.

### Período em Todos os cartões

Defina Início do período e Fim do período e use **Ver lançamentos no período** na linha do cartão. O intervalo segue para a consulta e para a exportação individual da prévia. A ação da lista sempre respeita o intervalo; para consultar uma fatura fechada, escolha explicitamente o vencimento na tela de detalhes. As datas não filtram os cartões nem seus saldos e não criam um total agregado de compras; a prévia continua limitada a pendentes sem vínculo.

Atualização de 01/12/2026: o Excel de extratos usa duas tabelas na mesma aba (Entradas em A:E e Saídas em G:K), com valores positivos. Fundo das entradas azul-claro 1 (#6FA8DC), saídas vermelho-claro 3 (#F4CCCC); Cor permanece vazia. Faturas e prévias de cartão mantêm suas regras de sinais. O filtro de tipo no extrato individual afeta os lançamentos exibidos; resumos e exportação continuam completos no período. O menu pode ser recolhido e expandido pelo botão no canto superior esquerdo.
