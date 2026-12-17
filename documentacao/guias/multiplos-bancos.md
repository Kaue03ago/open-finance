# Selecionar bancos

Esta versão permite cadastrar várias conexões locais. Faturas e extrato individual usam um banco por vez; as áreas Extrato consolidado e Todos os cartões permitem escolher um, vários ou todos. É para uso pessoal: não há usuários ou isolamento entre pessoas. Quem acessa a instância pode consultar as conexões cadastradas.

## Configurar uma vez

Na raiz OpenFinance, copie manualmente `connections.example.json` para `connections.local.json`, somente se ainda não existir esse arquivo. Preencha localmente os UUIDs dos itens:

```json
{
  "connections": [
    { "id": "santander", "name": "Meu Santander", "itemId": "UUID_DO_ITEM_SANTANDER" },
    { "id": "itau", "name": "Meu Itaú", "itemId": "UUID_DO_ITEM_ITAU" }
  ]
}
```

Os placeholders não são UUIDs válidos: substitua-os pelos identificadores reais antes de iniciar. Não compartilhe os IDs aqui. O arquivo local é ignorado pelo Git; o exemplo público não possui dados reais. A lista aceita de 1 a 100 conexões, IDs internos de até 64 letras/números/hífens, nomes de até 100 caracteres e itemIds UUID únicos. IDs internos também devem ser únicos.

Client ID, Client Secret e a opção PLUGGY_ALLOW_REAL_DATA continuam no .env existente. Todas as conexões precisam estar acessíveis a essa aplicação Pluggy. As conexões bancárias são autorizadas pelo fluxo do provedor; cadastrar o itemId aqui não concede autorização bancária.

Quando connections.local.json existe, ele define as conexões da API, e PLUGGY_ITEM_ID não é usado pela API HTTP. A CLI antiga continua usando PLUGGY_ITEM_ID. Sem o arquivo local, a API mantém compatibilidade e apresenta uma conexão chamada Minha conexão, identificador default, usando o item do .env. Um arquivo existente e inválido causa erro claro na inicialização; não há fallback silencioso.

Reinicie o backend após editar a lista. Alternar entre os bancos cadastrados no frontend não exige reinício ou edição do .env.

## Interface

Escolha Banco nos filtros de Faturas do cartão ou Extrato da conta. A troca mantém a seção aberta. No extrato, uma única conta aparece como identificação; com várias contas, é exibido um seletor. A tela descarta contas, cartões, faturas e relatórios anteriores, cancela consultas em andamento e carrega a seleção nova. O download usa a conexão da fatura e, durante sua geração, o seletor de banco fica desabilitado. Uma conexão indisponível não impede escolher outra.

## Rotas

GET /api/v1/connections retorna somente id e name, sem credenciais ou itemId. A listagem não consulta bancos nem certifica disponibilidade.

Use o prefixo `/api/v1/connections/{connectionId}` para:

- `/cards`
- `/cards/{cardId}/bills`
- `/accounts`
- `/accounts/{accountId}/statement?dateFrom=2026-11-01&dateTo=2026-11-30`
- `/bills/{billId}`
- `/bills/{billId}/transactions`
- `/bills/{billId}/export?format=xlsx`

Os relatórios e formatos permanecem iguais. Recursos de outra conexão retornam 404. As rotas antigas sem conexão funcionam quando há apenas uma conexão; com várias retornam 400 CONNECTION_REQUIRED para evitar seleção implícita de banco. /health continua independente.

## Teste offline

```bash
./backend/gradlew -p backend serve --args='--demo'
npm run dev --prefix frontend
```

Execute em terminais separados. Escolha Banco 1 ou Banco 2 na interface. O modo demo não lê .env nem connections.local.json e não acessa a Pluggy. Cada banco tem cartão, fatura e conta fictícios; o extrato tem lançamentos em novembro de 2026. Os IDs internos são demo-1 e demo-2.

Para seleção simultânea, consulte o [contrato do extrato consolidado](../api/extrato-consolidado.md) e o [guia de uso](uso.md#extrato-consolidado).

Em **Todos os cartões**, selecione os bancos e clique em **Consultar cartões**. Cada linha identifica o banco e o cartão. **Ver lançamentos no período** abre a prévia com o banco, cartão e datas selecionados. Na tela de detalhes, é possível escolher uma fatura fechada por vencimento. Para voltar à lista conjunta, clique novamente em **Todos os cartões** e consulte os bancos desejados. Veja o [contrato da listagem](../api/cartoes-unificados.md).
