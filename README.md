# OpenFinance | Gestão financeira pessoal

O OpenFinance é uma aplicação web que reúne cartões e contas de vários bancos para facilitar o fechamento do orçamento mensal. Você pode conferir compras por fatura, comparar entradas e saídas de um período e baixar os lançamentos em Excel para montar o balanço do mês.

O projeto roda sob demanda no computador do usuário. **Para experimentar, basta executar a [demonstração local](#demonstração-local)** com dois bancos fictícios. Ela dispensa conta na Pluggy e credenciais bancárias.

## Por que criei o OpenFinance

Além das minhas próprias finanças, também acompanho as contas de outras pessoas. Todo mês, eu precisava abrir vários aplicativos bancários, conferir as compras de cada cartão e transferir os valores para uma planilha. Quando os totais não batiam, precisava voltar aos aplicativos para descobrir de onde vinha a diferença.

Era uma tarefa importante, mas repetitiva, demorada e pouco prazerosa. Ao longo do tempo, procurei formas de automatizar esse trabalho. A planilha já funcionava bem para o meu balanço. O que mais me tomava tempo era reunir e organizar os dados até que estivessem prontos para usar.

Foi daí que surgiu o OpenFinance. Hoje consigo consultar faturas de diferentes cartões e meses, conferir os itens de cada uma e exportá-los no formato que uso na planilha. O maior ganho para mim é poder cruzar as movimentações de várias contas no mesmo período e identificar de qual banco veio cada lançamento, sem alternar entre aplicativos.

## O que a aplicação faz

| Tela | Como usar |
| --- | --- |
| **Faturas do cartão** | Escolha banco, cartão e vencimento. Confira compras, parcelas, estornos e a diferença entre o total do banco e o valor exportável. Para a fatura aberta, ajuste o intervalo da prévia. |
| **Todos os cartões** | Selecione um, vários ou todos os bancos. Veja os cartões por instituição e abra a prévia de um deles no período escolhido. |
| **Extrato da conta** | Escolha a conta e as datas. Filtre entradas ou saídas, pesquise lançamentos e acompanhe o fluxo líquido por dia. |
| **Extrato consolidado** | Compare os bancos selecionados no mesmo intervalo, com totais por moeda, resumo diário e identificação da conta de origem. |

### Da consulta à planilha

As exportações em Excel (`.xlsx`) seguem as colunas **Item, Descrição, Data, Valor e Cor**.

- **Faturas** — a planilha usa os lançamentos da tabela exportável exibida na tela. Compras confirmadas entram com valor positivo e estornos com valor negativo. O pagamento da própria fatura fica fora para evitar contar a despesa duas vezes.
- **Extratos** — a mesma aba traz duas tabelas lado a lado, com entradas em azul e saídas em vermelho. Os valores são positivos nas duas tabelas. O filtro de direção muda apenas a visualização. O arquivo inclui ambas as direções e, no consolidado, identifica a origem de cada movimento.

## Como funciona

O projeto reúne dois serviços no mesmo repositório. O navegador faz as consultas ao backend local, que acessa a Pluggy, organiza os lançamentos e gera as planilhas. No modo de demonstração, o backend usa dados fictícios no lugar das chamadas externas.

```text
Navegador → Frontend React (5173) → API Kotlin (8080) → Pluggy → Instituições financeiras
                                         └───────────→ Dados fictícios no modo demo
```

| Componente | Tecnologias e responsabilidades |
| --- | --- |
| [Backend](backend/) | Kotlin sobre JDK 21, servidor HTTP do JDK e Gradle com Kotlin DSL. Valida conexões, consulta a API, processa JSON com kotlinx.serialization e gera arquivos Excel com Apache POI. |
| [Frontend](frontend/) | React, TypeScript, CSS e Vite. Oferece seleção de bancos, filtros, gráficos, tabelas e downloads. O Vite encaminha as requisições de `/api` ao backend. |
| Testes e integração contínua | JUnit no backend, Vitest e Testing Library no frontend. O GitHub Actions executa builds e testes nas branches e após a integração de PRs na `main`. |

### O papel da Pluggy

A [Pluggy](https://docs.pluggy.ai/) é a plataforma que intermedeia o acesso aos dados financeiros. Depois que o titular autoriza uma conexão, a plataforma a identifica por um **Item ID**. Uma conexão pode reunir várias contas e cartões. Por isso, o usuário escolhe primeiro o banco e depois a conta ou o cartão.

O **Client ID** e o **Client Secret** identificam e autenticam a aplicação no backend. O Item ID indica qual conexão consultar. Conhecer esse identificador, por si só, não concede acesso aos dados. Todas as conexões cadastradas precisam estar autorizadas e acessíveis à mesma aplicação Pluggy.

A API local é de leitura. O projeto não movimenta dinheiro e dispensa banco de dados próprio e hospedagem. Para que a planilha de cartão corresponda ao que apareceu na tela, o servidor mantém até 32 relatórios em memória, disponíveis para download por até 15 minutos. Se o relatório expirar, atualize a consulta.

## Demonstração local

### Pré-requisitos

| O que instalar | Para que serve |
| --- | --- |
| Git | Clonar o repositório conforme o passo 1. Se você já baixou o código, pode pular a clonagem. |
| JDK 21 | Compilar e executar o backend Kotlin. Configure o JDK no `PATH` ou em `JAVA_HOME`. |
| Node.js 24 com npm | Instalar as dependências e iniciar o frontend React. |
| Navegador atualizado | Acessar a interface local e baixar os relatórios. |

Para conferir as versões instaladas, abra o terminal e execute os comandos abaixo.

```bash
git --version
java -version
javac -version
node --version
npm --version
```

Confira se `java` e `javac` indicam a versão 21 e se `node` indica a versão 24. Se algum comando não for reconhecido, confira a instalação e o `PATH`, depois reabra o terminal.

A primeira execução requer internet para baixar as dependências. Reserve as portas **8080** para a API e **5173** para a interface. O repositório inclui o Gradle Wrapper, e o npm instala o React e o Vite no próprio projeto. A demonstração dispensa banco de dados, conta na Pluggy e instalação global do Gradle.

### Conhecimentos recomendados

Para experimentar a aplicação, basta saber abrir dois terminais, navegar entre pastas com `cd` e executar comandos. No Windows, use Git Bash ou PowerShell. Para conferir os arquivos exportados, use um leitor de planilhas compatível com `.xlsx`, como Excel ou LibreOffice Calc.

Para explorar ou modificar o código, ajuda conhecer Kotlin, TypeScript, React e o funcionamento de APIs HTTP com respostas em JSON. Você pode seguir a demonstração sem experiência prévia em programação.

### 1. Obtenha o projeto

```bash
git clone https://github.com/Kaue03ago/open-finance.git
cd open-finance
npm ci --prefix frontend
```

Se você já clonou o projeto, execute apenas a instalação das dependências na raiz, onde ficam as pastas `backend/` e `frontend/`. Abra dois terminais nessa mesma pasta.

### 2. Inicie a API no primeiro terminal

No Git Bash, Linux ou macOS, execute

```bash
./backend/gradlew -p backend serve --args='--demo'
```

No PowerShell, use o comando equivalente

```powershell
.\backend\gradlew.bat -p backend serve --args="--demo"
```

Acesse [a verificação de saúde da API](http://127.0.0.1:8080/health). O retorno esperado é `{"status":"UP"}`. O modo demo não lê arquivos privados nem faz chamadas à Pluggy.

### 3. Inicie a interface no segundo terminal

```bash
npm run dev --prefix frontend
```

Abra **[http://127.0.0.1:5173](http://127.0.0.1:5173)** e mantenha os dois terminais ativos. Para encerrar, pressione `Ctrl+C` em cada um.

### 4. Confira os resultados

1. Em **Faturas do cartão**, selecione o Banco 1 e a fatura com vencimento em **10/11/2026**. As compras de R$ 25,00 e R$ 100,10, descontado o estorno de R$ 10,00, totalizam **R$ 115,10**. Clique em **Baixar Excel** e confira os três lançamentos.
2. Em **Extrato da conta**, consulte o Banco 1 de **01/11/2026 a 30/11/2026**. O resultado líquido esperado é **R$ 975,00**.
3. Em **Extrato consolidado**, selecione os dois bancos e repita o período. As entradas somam R$ 3.000,00 e as saídas R$ 50,00, com resultado líquido de **R$ 2.950,00**. Baixe o Excel e confira as duas tabelas e a origem dos quatro lançamentos.

## Como usar seus próprios bancos

1. No [painel da Pluggy](https://dashboard.pluggy.ai/), obtenha as credenciais da aplicação. Para usar contas reais, verifique a liberação de acesso, conclua o fluxo de autorização do banco e obtenha o Item ID de cada conexão.
2. Na raiz do repositório, crie o arquivo `.env` a partir de `backend/.env.example`, caso ainda não exista. Para uma única conexão, preencha os campos abaixo com os valores da sua aplicação.

```dotenv
PLUGGY_CLIENT_ID=seu_client_id
PLUGGY_CLIENT_SECRET=seu_client_secret
PLUGGY_ITEM_ID=item_id_da_conexao
PLUGGY_ALLOW_REAL_DATA=true
```

Use `false` na última variável se estiver trabalhando apenas com o sandbox da Pluggy. Esse ambiente de testes exige credenciais e acesso à rede, enquanto a demonstração local funciona sem ambos depois da instalação.

3. Para usar **vários bancos**, crie `connections.local.json` na raiz com base em [connections.example.json](connections.example.json). Escolha um identificador local único e um nome para cada banco. Substitua os valores de `itemId` pelos identificadores fornecidos pela Pluggy.

```json
{
  "connections": [
    { "id": "banco-a", "name": "Banco A", "itemId": "item_id_do_banco_a" },
    { "id": "banco-b", "name": "Banco B", "itemId": "item_id_do_banco_b" }
  ]
}
```

Quando esse arquivo existe, a API usa a lista no lugar de `PLUGGY_ITEM_ID`. As credenciais da aplicação permanecem no `.env`.

4. Encerre a API de demonstração e reinicie o backend sem `--demo`. No Git Bash, execute `./backend/gradlew -p backend serve`. No PowerShell, execute `.\backend\gradlew.bat -p backend serve`. Mantenha o frontend ativo e recarregue a página. Reinicie o backend sempre que alterar as conexões.

**Privacidade** — mantenha `.env` e `connections.local.json` fora do Git. A aplicação foi projetada para uso pessoal em ambiente local e não possui autenticação multiusuário. As consultas reais dependem da rede, do consentimento vigente e da disponibilidade dos dados na Pluggy.

## Limites que importam para o balanço

- A prévia aberta considera pendências sem vínculo com uma fatura no período escolhido. Ela pode estar incompleta. Para o fechamento do mês, confira a fatura oficial pelo vencimento.
- Uma transferência entre contas próprias pode aparecer como saída em um banco e entrada em outro. O consolidado mantém os dois registros.
- Quando um banco falha, a tela identifica o resultado parcial e bloqueia a exportação consolidada até que a consulta esteja completa.
- A exportação aceita BRL e exige que os valores em outras moedas tenham conversão disponível. Atualizar a tela consulta os dados disponíveis na Pluggy, sem forçar a sincronização do banco.

## Testes e documentação

Na raiz do projeto, execute os comandos abaixo para compilar os dois serviços e rodar os testes com dados fictícios.

```bash
./backend/gradlew -p backend build
npm run test --prefix frontend
npm run build --prefix frontend
```

No PowerShell, substitua a primeira linha por `.\backend\gradlew.bat -p backend build`.

A [documentação completa](documentacao/README.md) reúne os guias de uso e desenvolvimento, o [catálogo de rotas](documentacao/api/rotas.md), as [regras financeiras](documentacao/arquitetura/regras-financeiras.md) e os [detalhes da integração com a Pluggy](documentacao/integracoes/pluggy.md).
