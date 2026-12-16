# Regras de interpretação dos dados

## Quatro consultas diferentes

| Consulta | Seleção | Sinais e totais |
| --- | --- | --- |
| Fatura vinculada | billId exato retornado pela Pluggy | Compras positivas, créditos/estornos negativos; total oficial pode diferir da soma exportável |
| Prévia aberta | PENDING sem billId dentro do intervalo | Subtotal provisório; exclui pagamentos da lista principal; não comprova vencimento |
| Extrato individual | Transações da conta dentro do intervalo | JSON separa magnitudes positivas; fluxo líquido = entradas menos saídas |
| Extrato consolidado | Todas as contas dos bancos selecionados | Totais por moeda; mantém origem e falhas por banco |

Períodos são inclusivos. A prévia sugere o dia após o fechamento recente disponível até um mês após esse fechamento; sem referência recente, sugere o último dia do mês anterior até o fim do mês atual, pelo calendário de São Paulo. É estimativa editável, não dado oficial. As datas do lançamento são usadas sem deslocar o dia por conversão de fuso.

## Excel

Todas as modalidades usam Item, Descrição, Data, Valor e Cor. Datas e valores são células tipadas; textos são gravados como texto para não executar fórmulas. Cor fica vazia para preenchimento posterior. Formato XLSX (não XLS legado), com cabeçalhos, filtro, primeira linha congelada e comentário em Valor contendo informações de conferência.

- Fatura: confirmados, excluindo pagamentos identificados, mantendo estornos.
- Prévia: pendentes selecionados, excluindo pagamentos; arquivo e aba identificam a prévia.
- Extratos: apenas confirmados; entradas e saídas positivas, em tabelas separadas. Pagamentos de cartão e transferências permanecem. Descrição registra origem da conta; no consolidado, banco, conta e seu ID.

Limite de 100 mil linhas e moeda BRL. Ausência de conversão em linha exportável bloqueia o arquivo. Não se soma BRL com outra moeda. Consolidado com falha em qualquer banco não gera Excel completo. Um resultado vazio válido gera cabeçalhos.

## Evitar interpretações incorretas

Saldo do cartão não é o total de uma fatura. Fluxo líquido não é patrimônio, saldo final nem lucro. Diferenças de fatura podem refletir encargos, pagamentos, saldo anterior ou cobertura incompleta; o projeto não cria linhas para forçar fechamento.

Não some indiscriminadamente as compras do cartão e o pagamento da fatura no extrato para calcular despesas: isso pode contar o mesmo gasto duas vezes. Transferências entre contas próprias também permanecem nos dois lados. A identificação automática dessas situações ainda não existe.

`null` significa valor indisponível, não zero. Uma conexão com erro é distinta de uma conexão consultada sem transações. No consolidado, se uma conta falhar, o banco é excluído integralmente do resultado, com sinalização de parcialidade. Consulte [contrato consolidado](../api/extrato-consolidado.md).

Cada exportação consulta novamente o provedor. Usa os filtros do relatório exibido, mas os dados podem ter sido atualizados desde a consulta. Não há histórico persistido para reproduzir exatamente uma consulta antiga.

Atualização de 01/12/2026: o Excel de extratos usa duas tabelas na mesma aba (Entradas em A:E e Saídas em G:K), com valores positivos. Fundo das entradas azul-claro 1 (#6FA8DC), saídas vermelho-claro 3 (#F4CCCC); Cor permanece vazia. Faturas e prévias de cartão mantêm suas regras de sinais. O filtro de tipo no extrato individual afeta os lançamentos exibidos; resumos e exportação continuam completos no período. O menu pode ser recolhido e expandido pelo botão no canto superior esquerdo.
