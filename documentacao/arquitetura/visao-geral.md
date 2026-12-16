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

Os serviços são independentes no mesmo repositório. O backend lê a configuração da raiz quando executado pelas tarefas JavaExec do Gradle. O frontend se comunica por URLs relativas. Não há persistência financeira própria. O estado da interface fica em memória. Para exportar exatamente o relatório de cartão exibido, o backend guarda até 32 consultas em memória por até 15 minutos, identificadas por exportId; isso não evita novas consultas ao atualizar a tela.

Atualmente são necessários dois processos: Kotlin e Vite. O build do frontend gera arquivos em frontend/dist, mas o backend ainda não os serve.

## Caminho de uma consulta

1. React envia filtros e identificadores internos por URL relativa /api.
2. Vite encaminha a chamada para o servidor Kotlin local.
3. ConnectionRegistry resolve o banco configurado e seu cliente Pluggy.
4. O serviço valida o item e o escopo da conta/cartão, lê as páginas disponíveis e aplica as regras.
5. A API devolve JSON ou um XLSX gerado em memória; React mostra o resultado ou inicia o download.

Não há fila, agendamento de coleta ou sincronização própria. O cliente mantém a API Key em memória, mas não armazena um histórico financeiro. Os arquivos privados de configuração são persistentes; relatórios e estado da interface são transitórios. Arquivos Excel baixados ficam sob responsabilidade do usuário.

## Fronteiras de responsabilidade

- Pluggy e instituição: acesso autorizado, disponibilidade e atualização dos dados.
- Backend: validação de escopo, paginação, filtros, totais e exportação.
- Frontend: seleção, apresentação, avisos e interação.
- GitHub Actions: build e testes do código; não consulta contas reais nem faz deploy.

Uso multiusuário e exposição pública exigiriam autenticação, isolamento por usuário e revisão da arquitetura. O MVP local não implementa essas garantias. O fluxo técnico pode ser demonstrado sem provedor usando [fixtures](../guias/avaliacao-end-to-end.md).
