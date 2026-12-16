# Avaliação ponta a ponta com dados fictícios

Este roteiro permite avaliar o MVP sem conta Pluggy, consentimento bancário ou arquivos privados. É um roteiro manual baseado nas fixtures; não representa uma sessão de navegador executada durante a revisão documental.

## Preparar

Instale JDK 21 e Node.js 24 com npm. Abra a raiz OpenFinance (contém backend e frontend). Confira `java -version`, `node --version` e `npm --version`. A primeira instalação precisa de internet para baixar dependências; após instaladas, os dados demo são locais.

```bash
npm ci --prefix frontend
```

Terminal 1, Git Bash:

```bash
./backend/gradlew -p backend serve --args='--demo'
```

Alternativa no PowerShell:

```powershell
.\backend\gradlew.bat -p backend serve --args="--demo"
```

Terminal 2:

```bash
npm run dev --prefix frontend
```

Mantenha os dois processos ativos. Abra http://127.0.0.1:8080/health: deve retornar `{"status":"UP"}`. Abra a interface em http://127.0.0.1:5173. Não use a raiz da API como página do aplicativo.

## Verificar as funcionalidades

| Etapa | Ação | Resultado esperado da fixture |
| --- | --- | --- |
| Fatura fechada | Faturas do cartão → Banco 1 → cartão → vencimento 10/11/2026 | Total de R$ 115,10; compras de R$ 25,00 e R$ 100,10 e estorno de R$ 10,00 |
| Excel da fatura | Baixar Excel | Cinco colunas, três lançamentos; estorno negativo |
| Extrato individual | Banco 1, 01/11/2026 a 30/11/2026, Aplicar período | Entrada R$ 1.000,00; saída R$ 25,00; líquido R$ 975,00 |
| Outro banco | Trocar para Banco 2 no extrato | Entrada R$ 2.000,00; saída R$ 25,00; líquido R$ 1.975,00 |
| Extrato consolidado | Ambos os bancos, mesmo período, Consultar | Entradas R$ 3.000,00; saídas R$ 50,00; líquido R$ 2.950,00 |
| Excel consolidado | Baixar Excel do extrato | Quatro lançamentos, origem na Descrição, saídas positivas em tabela própria |
| Cartões unificados | Selecionar todos, Consultar cartões | Dois cartões com banco de origem |
| Prévia por intervalo | 31/10/2026 a 30/11/2026, Ver lançamentos no período | Prévia vazia: a fixture atual não possui pendentes sem vínculo |
| Excel da prévia vazia | Baixar Excel da prévia | Arquivo com cabeçalhos e comentário de prévia, sem compras inventadas |

Os dados da demo têm datas fixas. Mesmo executando em outro mês, use os intervalos acima. O subtotal zero da prévia é ausência de linhas disponíveis nesse modo, não garantia de fatura real zerada. A diferença entre a consulta de fatura vinculada e a prévia é intencional.

## Verificar erros e filtros

- Consulte um dia específico repetindo a data de início e fim.
- Troque o banco no extrato: a seção deve permanecer aberta e carregar a conta correspondente.
- No consolidado, altere filtros sem consultar: o resultado anterior deve permanecer identificado como anterior.
- Intervalo invertido deve ser rejeitado ou impedir a consulta.
- Pare o backend e tente consultar: a interface deve apresentar falha, não fabricar saldo zero. Reinicie para continuar.

## Evidências para entrega

Capture apenas dados demo: lista de cartões, fatura detalhada e extrato consolidado. Registre separadamente a execução dos testes e o resultado dos builds. Não publique telas reais nem arquivos exportados com dados pessoais. As screenshots ainda precisam ser produzidas e inseridas na futura revisão do README.

Para finalizar, use Ctrl+C nos dois terminais. Não há banco de dados para limpar. Arquivos Excel baixados permanecem na pasta escolhida pelo navegador.

## Passar para dados reais

Encerre a demo, siga [configuração](configuracao.md) e [múltiplos bancos](multiplos-bancos.md), autorize as conexões pelo provedor e inicie o backend sem --demo. Não execute as duas instâncias na mesma porta. Cobertura e valores reais não são garantidos pelos testes demo.

Atualização de 01/12/2026: o Excel de extratos usa duas tabelas na mesma aba (Entradas em A:E e Saídas em G:K), com valores positivos. Fundo das entradas azul-claro 1 (#6FA8DC), saídas vermelho-claro 3 (#F4CCCC); Cor permanece vazia. Faturas e prévias de cartão mantêm suas regras de sinais. O filtro de tipo no extrato individual afeta os lançamentos exibidos; resumos e exportação continuam completos no período. O menu pode ser recolhido e expandido pelo botão no canto superior esquerdo.
