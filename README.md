# OpenFinance

Aplicação financeira local organizada em dois serviços no mesmo repositório.

```text
OpenFinance/
├── backend/       Kotlin, Gradle, API HTTP e testes
├── frontend/      React, TypeScript, Vite e estilos
├── documentacao/  Documentação central em Markdown
├── .env           Configuração privada existente (ignorada pelo Git)
└── README.md
```

## Backend

No IntelliJ, importe `backend/build.gradle.kts` como projeto Gradle. Execute `ServerKt` com o diretório de trabalho definido como a raiz `OpenFinance/`, onde permanece a configuração local existente.

Pelo Git Bash, a partir da raiz:

```bash
./backend/gradlew -p backend serve
```

Para demonstração offline, acrescente `--args='--demo'`. A API continua em `http://127.0.0.1:8080`. As tarefas JavaExec do Gradle usam automaticamente a raiz como diretório de trabalho.

## Frontend

Em outro terminal, a partir da raiz:

```bash
npm ci --prefix frontend
npm run dev --prefix frontend
```

A interface continua em `http://127.0.0.1:5173`. O proxy segue apontando para a mesma API local.

## Validação

```bash
./backend/gradlew -p backend build
npm run build --prefix frontend
```

No PowerShell, use `.\backend\gradlew.bat -p backend build` ou `.\backend\gradlew.bat -p backend serve`.

## Documentação

Comece pelo [índice da documentação](documentacao/README.md).

- [Backend](backend/README.md)
- [Frontend](frontend/README.md)
- [Todas as rotas](documentacao/api/rotas.md)

O `.env` existente permanece na raiz por compatibilidade. Seu conteúdo não foi lido ou alterado na reorganização. Arquivos gerados anteriormente, como caches Gradle e `build/` na raiz, podem continuar presentes e são ignorados pelo Git; novos builds do backend geram resultados em `backend/build/`.

## Vários bancos

Cadastre as conexões em `connections.local.json` na raiz, usando `connections.example.json` como modelo. O arquivo local fica fora do Git. Veja o [guia de configuração e seleção](documentacao/guias/multiplos-bancos.md).
