# Proposta e escopo

OpenFinance é uma aplicação pessoal para consultar dados financeiros disponibilizados pela Pluggy, conferir faturas e auxiliar na elaboração do balanço financeiro em planilha.

O MVP funciona localmente, sob demanda, com baixo custo de infraestrutura. Um único repositório contém frontend e backend. Não há banco de dados próprio, hospedagem contratada, execução contínua nem agente de IA integrado nesta versão.

## Disponível

- Consulta de cartões e faturas da conexão configurada.
- Lançamentos por fatura, totais, diferenças e avisos.
- Exportação XLSX com Item, Descrição, Data, Valor e Cor.
- Extrato de contas bancárias por intervalo inclusivo, com entradas, saídas e resumo diário.
- Extrato consolidado por período, com totais por moeda, origem dos lançamentos e falhas parciais.
- Interface web escura com seletores, filtros e download.

## Limites

Podem ser configuradas várias conexões locais, com seleção individual e extrato consolidado de um, vários ou todos os bancos no frontend. Não há cadastro de bancos pela interface, investimentos, autenticação de usuários ou movimentação financeira. A atualização no frontend consulta os dados existentes no provedor; não solicita nova sincronização bancária.

Os dados não são garantia de cobertura histórica integral. Saldo da conta, total de fatura, soma exportada e fluxo líquido do período são conceitos distintos. Confira os avisos retornados antes de utilizar a informação no balanço.

## Escopo atual para a entrega acadêmica

O produto oferece consulta e exportação de faturas vinculadas, prévias por período e extratos individuais/consolidados. A visão de cartões de vários bancos é uma listagem com acesso aos detalhes individuais, não uma fatura conjunta nem um histórico agregado de compras.

As conexões são cadastradas manualmente em configuração privada. O frontend tem seletor de banco dentro de cada seção individual. O backend é uma API de consulta; não realiza transferências, pagamentos, contratação de investimentos nem alterações em contas bancárias.

A entrega pode ser demonstrada integralmente com fixtures, seguindo o [roteiro de avaliação](../guias/avaliacao-end-to-end.md). A simulação mostra comportamento do sistema, não certifica a cobertura de uma instituição real. A proposta de baixo custo refere-se à execução local sob demanda; acesso comercial ao provedor é uma condição externa.
