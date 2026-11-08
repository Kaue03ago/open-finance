# Desenvolvimento e problemas comuns

## Verificações

Na raiz, pelo Git Bash:

```bash
./backend/gradlew -p backend build
npm run test --prefix frontend
npm run build --prefix frontend
```

O primeiro compila, testa e empacota o backend. O segundo verifica TypeScript e gera frontend/dist. Para apenas testes Kotlin, substitua build por test. O relatório fica em backend/build/reports/tests/test/index.html. Os testes usam dados fictícios e não comprovam acesso a bancos reais.

## Problemas comuns

| Sintoma | Verificação |
| --- | --- |
| gradlew: command not found | Use ./backend/gradlew -p backend serve na raiz, com barras / no Git Bash. |
| API não responde | Verifique se ServerKt está rodando na porta 8080. |
| NOT_FOUND em / | Não existe página visual na raiz da API. Abra o frontend na porta 5173. |
| Configuração não encontrada no IntelliJ | Working directory deve ser OpenFinance, onde está seu .env. |
| Porta ocupada | Encerre a instância anterior pelo terminal/IDE; não inicie dois serviços na mesma porta. |
| Frontend sem dados | Confira backend, conexão atual e aviso apresentado pela interface. |
| REAL_DATA_DISABLED | Verifique localmente a configuração de acesso real. |
| CURRENCY_MISMATCH no Excel | Há uma linha exportável sem conversão segura; consulte o JSON e os avisos. |
| Totais diferentes | Confira fatura/período selecionado, pagamentos excluídos, cobertura e avisos. |

Para demais erros, consulte [rotas e códigos HTTP](../api/rotas.md).

## Organização

backend/build e frontend/dist são resultados gerados. node_modules, caches Gradle, arquivos de IDE e .env não devem ser versionados. Caches e build antigos podem continuar na raiz após a reorganização; não são serviços adicionais.

Mantenha package-lock.json versionado e use npm ci para instalação reproduzível. Atualize documentação junto das mudanças de comportamento. Evite registrar dados financeiros reais em fixtures.

Os testes de conexões verificam escopo de contas/faturas, isolamento de falhas e exportação. Os testes React simulam respostas lentas e falhas para conferir a troca de bancos sem dados antigos. Não consultam os bancos reais.
