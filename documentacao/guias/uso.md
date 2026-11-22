# Uso da interface

## Escolher banco

Selecione Banco na barra lateral. As opções vêm da configuração local. Ao trocar de banco, as seleções anteriores são descartadas. A configuração é explicada no [guia de múltiplos bancos](multiplos-bancos.md).

## Faturas

Selecione Faturas do cartão, escolha o cartão e o vencimento. Confira total informado, total exportável, diferença e avisos. A tabela principal corresponde aos lançamentos exportáveis. A seção de conferência completa inclui pagamentos e outros lançamentos vinculados.

Baixar Excel gera as colunas Item, Descrição, Data, Valor e Cor. Pagamentos identificados da fatura não entram. Estornos confirmados permanecem negativos. Se faltar conversão de moeda de uma linha exportável, resolva a limitação indicada no relatório antes do download.

## Extrato

Selecione Extrato da conta, escolha a conta, informe De e Até e clique Aplicar período. Os dois dias extremos estão incluídos. Para um dia, repita a data.

Confira entradas, saídas, resultado líquido, tabelas e resumo diário. Pendências e status desconhecidos não entram nos totais principais. A aplicação não gera Excel de extrato nesta etapa.

## Atualização e conferência

Atualizar consulta novamente a API local; não força sincronização com o banco. A interface reflete os dados disponíveis no provedor. Confira o vencimento da fatura e o período aplicado antes de comparar valores. Valor indisponível indica ausência de informação segura, não zero.

## Extrato consolidado

Abra Extrato consolidado na navegação. Marque um banco, vários ou use Selecionar todos. Informe De e Até e clique Consultar. Alterar as caixas não dispara consulta automaticamente. A consulta inclui todas as contas bancárias dos bancos escolhidos.

A tela identifica os bancos e o período do resultado. Se editar os filtros sem consultar novamente, um aviso indica que o resultado ainda corresponde aos filtros anteriores. Entradas, saídas, fluxo líquido e resumo diário ficam separados por moeda. Cada lançamento mostra banco e conta de origem.

Confira Resumo por banco para saber quais foram consultados. O aviso de resultado parcial informa que os bancos com falha ficaram fora dos totais. Se todos falharem, a tela mostra indisponibilidade. Pendências e status desconhecidos permanecem separados. Transferências próprias ainda não são compensadas.

Extrato da conta continua disponível para uma conta específica. Faturas do cartão e download Excel continuam individuais.

## Todos os cartões

Abra **Todos os cartões**, marque um ou mais bancos (ou use **Selecionar todos**) e clique em **Consultar cartões**. A lista mostra banco, nome e saldo informado de cada cartão. Esse saldo não é necessariamente o total da fatura.

Use **Ver faturas** para abrir o banco e cartão escolhidos no fluxo individual. Selecione o vencimento, confira os lançamentos e use **Baixar Excel**. A exportação continua sendo de uma fatura de um cartão.

Falhas aparecem por banco e não impedem a consulta dos demais. Alterar os bancos marcados limpa o resultado anterior; consulte novamente para carregar a nova seleção. Ao retornar à lista conjunta, a seleção inicia com todos os bancos.

## Fatura em aberto

No seletor **Fatura · vencimento**, escolha **Em aberto · prévia**. A opção existe mesmo sem faturas fechadas; nesse caso, abre automaticamente. Mostra lançamentos PENDING sem billId recebidos da Pluggy e o subtotal disponível, excluindo pagamentos da visão principal. Compras e parcelas ainda podem estar ausentes e não há vencimento confirmado. Uma lista vazia não confirma fatura zerada. A prévia oferece **Baixar Excel da prévia**, com o intervalo já consultado; a exportação das faturas vinculadas permanece igual. Veja o [contrato e as limitações](../api/fatura-aberta.md).

Na prévia, ajuste **Início da prévia** e **Fim da prévia** e clique em **Aplicar intervalo**. O período efetivamente consultado aparece acima do subtotal, junto com a quantidade excluída. Sem fechamento informado, a sugestão inclui somente o último dia do mês anterior e o mês atual; ajuste o início caso o ciclo comece antes.

O Excel da prévia mantém as colunas Item, Descrição, Data, Valor e Cor. Inclui compras e estornos pendentes do período, excluindo pagamentos. Arquivo e aba identificam a prévia; o comentário no cabeçalho Valor registra o intervalo, subtotal, data da consulta e avisos. Exportação em BRL, bloqueada quando falta conversão. O download consulta novamente o provedor com as datas do relatório exibido (edições ainda não aplicadas não alteram o download), portanto os dados podem mudar após a consulta da tela.

## Excel dos extratos

Após consultar **Extrato da conta** ou **Extrato consolidado**, clique em **Baixar Excel do extrato**. O download usa a seleção efetivamente consultada, não alterações ainda não aplicadas. A API consulta novamente o provedor, portanto pode haver atualização dos dados entre tela e arquivo. Entradas são positivas e saídas negativas; somente confirmados entram no arquivo. No consolidado, resolva falhas de bancos antes de exportar. O formato segue Item, Descrição, Data, Valor e Cor, com a origem na Descrição.
