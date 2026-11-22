# Documentação OpenFinance

Documentação central do projeto. Os caminhos e comandos dos guias consideram a raiz `OpenFinance/`, salvo indicação explícita.

## Por onde começar

1. [Proposta e escopo](projeto/proposta.md)
2. [Como executar localmente](guias/execucao-local.md)
3. [Uso da interface](guias/uso.md)
4. [Todas as rotas](api/rotas.md)

## Referências

- [Arquitetura geral](arquitetura/visao-geral.md)
- [Fatura em aberto: prévia e limitações](api/fatura-aberta.md)
- [Cartões unificados: contrato e exemplos](api/cartoes-unificados.md)
- [Extrato consolidado: contrato e exemplos](api/extrato-consolidado.md)
- [Backend Kotlin](arquitetura/backend.md)
- [Frontend React](arquitetura/frontend.md)
- [Configurar e selecionar vários bancos](guias/multiplos-bancos.md)
- [Configuração e privacidade](guias/configuracao.md)
- [Testes e resolução de problemas](guias/desenvolvimento.md)
- [Integração Pluggy e decisões registradas](integracoes/pluggy.md)
- [Próximas etapas](projeto/roadmap.md)

## Organização dos documentos

`projeto/` explica objetivos e planejamento; `arquitetura/` descreve o que existe no código; `guias/` contém procedimentos; `api/` documenta contratos; `integracoes/` registra detalhes dos provedores.

Ao alterar uma rota, atualize sua referência. Ao mudar comandos, atualize o guia de execução. Funcionalidades planejadas devem permanecer identificadas como futuras. Os READMEs dos serviços são pontos de entrada para esta documentação, evitando instruções duplicadas.

- [GitHub Actions: builds, testes e PR automatico](guias/github-actions.md)
