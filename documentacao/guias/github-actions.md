# Validacao automatica e pull requests

## Fluxo implementado

- `.github/workflows/branch.yml`: cada push em uma branch diferente de main executa backend e frontend em paralelo. Somente apos ambos passarem, cria um PR em rascunho para main, se nao existir um aberto da mesma branch. Novos commits atualizam o mesmo PR. Sem commits novos em relacao a main, nao cria PR.
- `.github/workflows/main.yml`: cada PR mesclado na main executa novamente os builds e testes sobre o SHA efetivamente integrado (merge, squash ou rebase). PR fechado sem merge tem os jobs ignorados. Push direto na main nao dispara esse workflow; utilize PRs conforme a regra de protecao. Nao cria PR nem faz rollback automatico.

O backend usa JDK 21 e Gradle Wrapper (`build`, incluindo testes). O frontend usa Node 24, `npm ci`, testes Vitest e build TypeScript/Vite. Nao sao usadas credenciais Pluggy nem dados reais. O primeiro download de dependencias requer os repositorios de pacotes disponiveis.

Na aba Actions, o titulo da execucao de branch e o titulo do commit; o da integracao e `branch-origem → main`. SHA e autor continuam disponiveis nos metadados nativos do GitHub, sem repeticao no titulo personalizado. Os relatorios de testes do backend ficam como artefatos por sete dias. Pushes novos cancelam execucoes anteriores ainda em andamento da mesma branch; elas continuam visiveis como canceladas. Cada push valida o ultimo commit enviado, nao cada commit intermediario separadamente. A main nao cancela validacoes anteriores.

## Ativacao no GitHub

1. Envie os arquivos dos workflows ao repositorio. A branch principal deve existir com o nome `main`; se ainda for `master`, renomeie-a no GitHub e ajuste seu checkout antes de adotar esse fluxo.
2. Em **Settings > Actions > General > Workflow permissions**, habilite **Allow GitHub Actions to create and approve pull requests**. A automacao apenas cria PRs: nao aprova nem faz merge. A permissao `pull-requests: write` fica limitada ao job de PR.
3. Apos a primeira execucao, em **Settings > Rules > Rulesets** (ou Branch protection), proteja main com **Require a pull request before merging** e exija os checks **Backend build e testes** e **Frontend build e testes**, selecionando-os da execucao da branch. A disponibilidade depende do plano e das politicas do repositorio.
4. Para uso individual, nao exija aprovacao de outro revisor. Marque o PR como pronto quando terminar a revisao. O merge permanece manual.

Essas configuracoes remotas nao sao aplicadas pelos arquivos YAML. Sem checks obrigatorios, um PR existente ainda pode ser mesclado mesmo apos um push com testes falhando. Um PR novo nao sera criado quando os testes falharem.

## Primeiro uso

Trabalhe em uma branch diferente de main, envie um commit e acompanhe **Branch - validar e abrir PR** no Actions. Ao concluir com sucesso, abra o link do PR no resumo do ultimo job. Revise, marque como pronto e faca merge. Em seguida, acompanhe **Main - validar integracao**.

Os workflows precisam estar presentes nas branches enviadas. Branches antigas devem incorporar os arquivos antes de seus pushes dispararem a automacao. Nao e necessario cadastrar PAT: utiliza-se o GITHUB_TOKEN temporario fornecido pelo GitHub. A validacao roda em push e nao depende de eventos de PR gerados pelo token.

Nao ha deploy nem merge automatico. Os testes da branch validam seu commit; o workflow da main valida a integracao apos o merge. Para verificar conflitos semanticos antes do merge, atualize a branch com a main e aguarde novos checks.

## Diagnostico

- Falha no job de PR com 403: confira permissoes do Actions e politicas da organizacao.
- Falha ao localizar main: confirme o nome da branch de destino.
- Falha de instalacao: confira logs, versoes e acesso aos registros de dependencias; nao significa necessariamente falha no codigo.
- Main vermelha apos merge: corrija em outra branch ou reverta o merge; nao ha reversao automatica.

Referencia: [permissoes do GitHub Actions](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/enabling-features-for-your-repository/managing-github-actions-settings-for-your-repository).

Os novos PRs automaticos recebem o titulo `branch-origem → main`. PRs ja abertos e execucoes antigas nao sao renomeados. O evento de integracao usa `pull_request: closed` com condicao de merge para obter a branch de origem sem depender da mensagem do merge. Nao se utiliza `pull_request_target`.
