# Frontend React

Local: `frontend/`. Stack: React + TypeScript + Vite. Versões exatas estão em package.json e package-lock.json.

| Arquivo | Responsabilidade |
| --- | --- |
| src/ConsolidatedStatement.tsx | Seleção múltipla, consulta explícita, resultados consolidados e falhas parciais. |
| src/main.tsx | Componentes, navegação, estado, consultas e download. |
| src/style.css | Tema escuro, tabelas, cartões e layout responsivo. |
| src/vite-env.d.ts | Tipos do Vite. |
| vite.config.ts | Plugin React, porta e proxy local. |
| index.html | Documento de entrada. |
| package.json | Dependências e comandos. |

A interface possui áreas de faturas, extrato individual e extrato consolidado. Usa fetch, cancela consultas ao trocar seleções e apresenta erros, carregamento e ausência de dados. As regras financeiras são executadas no backend.

No desenvolvimento, Vite escuta em 127.0.0.1:5173. O proxy /api usa destino fixo 127.0.0.1:8080, reescreve Host e remove Origin/Sec-Fetch-Site da chamada interna para compatibilidade com a proteção local. Não exponha esse servidor na rede.

Não há armazenamento persistente de dados financeiros no navegador nem campos para credenciais. Faturas e extrato individual usam uma conexão por vez. Extrato consolidado permite qualquer combinação das conexões cadastradas. O comando preview serve o build estático e não configura a integração de desenvolvimento: use dev para o MVP integrado.

### Cartões unificados

`UnifiedCards.tsx` mantém a seleção múltipla e consulta a lista sob demanda. Cancela consultas ao trocar filtros ou desmontar a tela. Cada cartão usa a chave composta conexão/cartão. Ao abrir faturas, `App` passa banco e cartão inicial para `BankApp`, reutilizando os detalhes e a exportação existentes. A seleção da lista conjunta reinicia ao retornar à área.
