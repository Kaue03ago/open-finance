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
