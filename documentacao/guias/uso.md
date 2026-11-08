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
