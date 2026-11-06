# Arquitetura geral

```text
Navegador :5173
  → React + TypeScript
  → proxy /api do Vite
  → Kotlin :8080
  → API Pluggy
```

O frontend apresenta dados e coleta seleções. O backend autentica no provedor, valida a conexão, percorre páginas, aplica regras financeiras e gera o Excel. As credenciais ficam no backend.

```text
OpenFinance/
├── backend/        Código Kotlin, testes e Gradle
├── frontend/       Código React, estilos e Vite
├── documentacao/   Documentação central em Markdown
├── .env            Configuração privada local, ignorada no Git
└── README.md       Entrada do repositório
```

Os serviços são independentes no mesmo repositório. O backend lê a configuração da raiz quando executado pelas tarefas JavaExec do Gradle. O frontend se comunica por URLs relativas. Não há persistência financeira própria nem cache de consultas no backend; o estado da interface fica em memória.

Atualmente são necessários dois processos: Kotlin e Vite. O build do frontend gera arquivos em frontend/dist, mas o backend ainda não os serve.
