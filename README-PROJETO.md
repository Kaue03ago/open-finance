# OpenFinance — Gestão financeira pessoal

> MVP web local para consultar contas e cartões de vários bancos e apoiar o balanço financeiro em planilhas.

## Conceito do projeto

OpenFinance reúne dados financeiros disponibilizados pela Pluggy em uma interface web. O objetivo é facilitar a conferência de entradas, saídas e compras de cartão, reduzindo o trabalho manual de consultar bancos e preparar planilhas.

O projeto funciona sob demanda na máquina do usuário, com backend Kotlin e frontend React no mesmo repositório. Não exige banco de dados próprio nem hospedagem para o MVP. O acesso a dados reais depende das permissões, consentimentos e condições da aplicação Pluggy.

### Funcionalidades disponíveis

- Seleção de um banco e listagem unificada de cartões de vários bancos.
- Consulta de faturas, lançamentos, totais e diferenças para conferência.
- Prévia da fatura aberta com período editável e indicação de datas estimadas.
- Download de faturas e prévias em Excel: **Item, Descrição, Data, Valor e Cor**.
- Extrato individual por período, com entradas, saídas e resumo diário.
- Extrato consolidado de um, vários ou todos os bancos selecionados, separado por moeda e com identificação da origem.
- Exportação XLSX dos extratos individual e consolidado, com valores positivos e tabelas coloridas separadas para entradas e saídas.
- Demonstração offline com dados fictícios.

## Pré-requisitos e recursos utilizados

| Recurso | Uso no projeto |
| --- | --- |
| JDK 21 | Compilação e execução do backend |
| Kotlin e Gradle Kotlin DSL | Serviços, regras e build do backend |
| Node.js e npm compatíveis com as dependências do frontend | Instalação e execução da interface |
| React e TypeScript | Interface web |
| Vite | Desenvolvimento e build do frontend |
| Pluggy | Integração com dados financeiros autorizados |
| kotlinx.serialization | Tratamento de JSON |
| Apache POI | Geração de arquivos XLSX |
| JUnit, Vitest e Testing Library | Testes automatizados |

O Gradle Wrapper está incluído em `backend/`; não é necessário instalar Gradle globalmente. As versões utilizadas estão em [build.gradle.kts](backend/build.gradle.kts), [package.json](frontend/package.json) e no lockfile do frontend. A instalação inicial das dependências exige internet; a demonstração não consulta bancos.

## Passo a passo

1. Estruturação do backend Kotlin com integração à Pluggy e validação do escopo de cada conexão.
2. Implementação das consultas de cartões, faturas e transações, incluindo paginação e tratamento de erros.
3. Criação da exportação XLSX com exclusão de pagamentos da fatura e conferência dos valores convertidos.
4. Implementação dos extratos por período e separação de entradas e saídas.
5. Construção da interface React com tema escuro, seletores e consultas sob demanda.
6. Inclusão das conexões múltiplas, extrato consolidado e listagem unificada de cartões.
7. Inclusão da prévia de fatura aberta, filtro de período e exportação identificada como prévia.
8. Validação com testes e dados fictícios e registro dos contratos na documentação técnica.

### Organização

```text
OpenFinance/
├── backend/             API Kotlin, Gradle Wrapper e testes
├── frontend/            React, TypeScript, Vite e testes
├── documentacao/        Guias, arquitetura, contratos e planejamento
├── connections.example.json  Modelo público de configuração
├── README.md            Instruções rápidas existentes
└── README-PROJETO.md    Apresentação estruturada do projeto
```

Os arquivos centrais do backend ficam em `backend/src/main/kotlin/br/com/openfinance/api/`: `Server.kt` define as rotas, `BillingService.kt` reúne as consultas, `ConnectionRegistry.kt` resolve conexões e `ExcelExport.kt` gera planilhas. O frontend começa em `frontend/src/main.tsx`, com componentes específicos para extrato consolidado e cartões unificados.

## Instalação

Abra um terminal na raiz do repositório. Os comandos abaixo usam Git Bash:

```bash
npm ci --prefix frontend
./backend/gradlew -p backend build
npm run build --prefix frontend
```

No PowerShell, substitua o comando Gradle por:

```powershell
.\backend\gradlew.bat -p backend build
```

Para começar sem credenciais, use a demonstração descrita a seguir. Para dados reais, configure localmente os arquivos conforme os guias de [configuração](documentacao/guias/configuracao.md) e [múltiplos bancos](documentacao/guias/multiplos-bancos.md). Nunca inclua credenciais ou identificadores bancários reais no código, neste README ou em commits.

## Execução

### Demonstração offline

Em um terminal, na raiz:

```bash
./backend/gradlew -p backend serve --args='--demo'
```

Em outro terminal:

```bash
npm run dev --prefix frontend
```

Abra a interface em **http://127.0.0.1:5173**. A API fica em **http://127.0.0.1:8080**; `/health` permite verificar sua disponibilidade. A raiz da API não serve a interface web.

O modo demo não lê `.env` nem `connections.local.json` e não acessa a Pluggy. Para o extrato de demonstração, selecione novembro de 2026.

### Dados reais

Após configurar e autorizar as conexões, execute o backend sem `--demo`:

```bash
./backend/gradlew -p backend serve
```

Mantenha o frontend no segundo terminal. No IntelliJ, abra o repositório completo, vincule `backend/build.gradle.kts` e execute `ServerKt` com a raiz do repositório como diretório de trabalho. Consulte o [guia de execução](documentacao/guias/execucao-local.md).

### Testes

```bash
./backend/gradlew -p backend test
npm run test --prefix frontend
```

Os testes usam dados fictícios. O download de uma prévia consulta novamente o provedor usando o período do relatório exibido; alterações posteriores nos dados podem aparecer no arquivo.

## Bugs/problemas conhecidos

- A prévia aberta depende dos pendentes sem vínculo de fatura recebidos do provedor; compras e parcelas podem faltar. Não equivale à fatura oficial do banco.
- O fechamento sugerido pode ser estimado. Confira e ajuste o período antes de usar os valores no balanço.
- A exportação atual exige BRL e conversão disponível para os lançamentos exportados.
- Transferências entre contas próprias ainda aparecem como entrada e saída; não são eliminadas automaticamente do consolidado.
- Uma conexão indisponível pode produzir resultado parcial. Confira os avisos por banco.
- Atualizar a tela consulta os dados existentes na Pluggy, sem forçar sincronização bancária.
- Não há autenticação multiusuário ou investimentos nesta versão. O serviço deve permanecer local; quem acessa a instância pode consultar as conexões cadastradas.

## Autores

Projeto pessoal mantido por **Kauê**, com assistência do Codex no desenvolvimento e na documentação. Perfil público e demais dados de autoria não foram informados neste documento.

## Demais anotações e referências

Este README complementa a documentação existente, sem substituí-la. Sua organização foi adaptada do [Hackoonspace-template](https://github.com/hackoonspace/Hackoonspace-template), sem vínculo institucional com o projeto de referência.

- [Índice da documentação técnica](documentacao/README.md)
- [Rotas da API](documentacao/api/rotas.md)
- [Prévia de fatura e limitações](documentacao/api/fatura-aberta.md)
- [Planejamento das próximas etapas](documentacao/projeto/roadmap.md)
- [Pluggy](https://docs.pluggy.ai/)
- [Kotlin](https://kotlinlang.org/docs/home.html)
- [React](https://react.dev/)
- [Vite](https://vite.dev/)
- [Apache POI](https://poi.apache.org/)

## Imagens/screenshots

**Pendente de inclusão:** o modelo de referência solicita pelo menos três imagens. Este documento não incorpora capturas de dados bancários pessoais. As capturas devem ser feitas em modo demo, com dados fictícios:

1. Listagem unificada de cartões com identificação dos bancos.
2. Detalhamento de uma fatura e opção de exportação Excel.
3. Extrato consolidado com entradas, saídas e resumo do período.

As imagens ainda não foram produzidas; não há links fictícios nem capturas apresentadas como se fossem telas verificadas.
