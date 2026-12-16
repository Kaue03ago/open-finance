# Executar localmente

## Pré-requisitos

- JDK 21 no PATH ou JAVA_HOME.
- Node.js e npm compatíveis com as versões fixadas do frontend. O ambiente de implementação utilizou Node 24.
- Gradle não precisa de instalação global: o Wrapper está em backend/.

Todos os comandos abaixo partem da raiz OpenFinance. Primeiras instalações exigem internet.

Para a primeira execução sem credenciais, prefira o [roteiro demo ponta a ponta](avaliacao-end-to-end.md), que inclui resultados esperados.

## 1. Backend pelo IntelliJ

Importe backend/build.gradle.kts como projeto Gradle, usando JDK 21. Abra backend/src/main/kotlin/br/com/openfinance/api/Server.kt e execute a função main.

Na configuração de execução, defina Working directory como a raiz OpenFinance, não backend. Isso preserva o carregamento do .env existente. MainKt executa a CLI antiga; ServerKt inicia a API.

## Backend pelo terminal — alternativa

Git Bash:

```bash
./backend/gradlew -p backend serve
```

PowerShell:

```powershell
.\backend\gradlew.bat -p backend serve
```

Se o terminal já estiver dentro de backend, use ./gradlew serve no Git Bash ou .\gradlew.bat serve no PowerShell. Não use barras invertidas no Git Bash.

Verifique http://127.0.0.1:8080/health. O retorno esperado é {"status":"UP"}; isso valida o servidor, não a conexão com a Pluggy.

## 2. Frontend em outro terminal

Instale na primeira utilização ou após atualização do lockfile:

```bash
npm ci --prefix frontend
```

Inicie:

```bash
npm run dev --prefix frontend
```

Abra http://127.0.0.1:5173. Se estiver dentro de frontend, use npm run dev. Mantenha o backend ligado. Ctrl+C encerra cada serviço no respectivo terminal; no IntelliJ use Stop.

## Demonstração offline

```bash
./backend/gradlew -p backend serve --args='--demo'
```

O modo demo do servidor usa cartões fictícios, sem ler a configuração real nem chamar a Pluggy. A demonstração disponibiliza dois bancos fictícios, cada um com cartão e conta bancária. Para o extrato, use o período de 01/11/2026 a 30/11/2026. Não inicie demo e servidor real na mesma porta. A CLI offline antiga pode ser executada com ./backend/gradlew -p backend -q demo, mas não inicia uma API.

## IntelliJ: manter frontend e backend na mesma janela

Abra a pasta OpenFinance por File → Open. No painel de arquivos, clique com o botão direito em backend/build.gradle.kts e escolha Link Gradle Project. Assim, toda a árvore do repositório fica visível, enquanto o Gradle usa somente backend.

Se houver um vínculo antigo com a raiz, use Unlink Gradle Project para esse vínculo e vincule backend/build.gradle.kts. Não execute gradle init na raiz. Open as Project no arquivo Gradle abre apenas a pasta backend como projeto; prefira vincular o Gradle mantendo OpenFinance aberto.

## Validar instalação e encerrar

Execute `java -version`, `node --version` e `npm --version` antes de iniciar. Comandos de build não iniciam os servidores. Vite usa porta fixa 5173; se estiver ocupada, encerre sua instância anterior. Frontend compilado não é servido pelo Kotlin nesta versão. Encerre cada processo com Ctrl+C. Consulte [problemas comuns](desenvolvimento.md).
