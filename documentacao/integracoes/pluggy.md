# Como funciona a integração com a Pluggy

Revisão: 29/11/2026. Este texto distingue recursos da plataforma e funcionalidades implementadas neste projeto.

## Papel da plataforma

A Pluggy fornece uma API que organiza dados financeiros obtidos por conexões com instituições. Nosso backend consulta essa API; o navegador não acessa diretamente o banco. A cobertura depende do conector e do compartilhamento autorizado. Consulte a [referência oficial](https://docs.pluggy.ai/en/reference) e o [glossário](https://v2.docs.pluggy.ai/en/docs/get-started/glossary).

```text
Titular autoriza a conexão → Pluggy coleta dados disponibilizados pela instituição
Navegador → API Kotlin → API Pluggy → dados da conexão
Navegador ← JSON ou XLSX ← validação, filtros e formatação no Kotlin
```

## Vocabulário

| Conceito | Significado no projeto |
| --- | --- |
| Aplicação Pluggy | Contexto das credenciais utilizadas pelo backend. |
| Client ID / Client Secret | Identificação e segredo da aplicação; ficam no servidor. |
| API Key | Credencial temporária obtida pelo backend em POST /auth. |
| Connect Token | Token limitado usado no fluxo de conexão; não substitui a API Key nas consultas detalhadas. |
| Connector | Integração oferecida para uma instituição e modalidade de acesso. |
| Item / itemId | Conexão autorizada; não é o ID de uma transação nem necessariamente uma única conta. |
| Account / accountId | Conta bancária ou cartão disponibilizado dentro da conexão. |
| Bill / billId | Fatura disponibilizada pelo provedor, distinta de um lançamento individual. |
| connectionId | Apelido interno do nosso sistema, como banco-a; resolve um itemId privado no backend. |

Um item pode disponibilizar várias contas e cartões. O cadastro local não cria consentimento nem concede acesso a um item de outra aplicação. A interface usa connectionId; não precisa receber Client Secret ou API Key.

## Autenticação e autorização

No fluxo geral da plataforma, o servidor autentica a aplicação, emite um Connect Token para o fluxo de conexão, o titular conclui a autorização e o servidor passa a ler os dados permitidos. API Key e Client Secret permanecem no backend. A documentação oficial distingue seus escopos e prazos; consulte [autenticação](https://docs.pluggy.ai/en/reference/authentication) e [credenciais](https://docs.pluggy.ai/en/docs/security/credentials) ao configurar ou renovar acesso.

**Neste MVP**, o fluxo de conexão acontece fora da nossa interface, pelos recursos disponibilizados pelo provedor. Configuramos itens já autorizados em arquivo local. Não implementamos Pluggy Connect, emissão de Connect Token, cadastro pelo navegador, renovação de consentimento ou webhooks.

No código, PluggyClient autentica com POST /auth, guarda a chave em memória e tenta autenticar novamente diante de HTTP 401. Retentativas limitadas tratam 429 e erros de servidor. Mensagens de erro não reproduzem o corpo bruto do provedor. Não há renovação automática do Client Secret ou do consentimento bancário.

## Três formas de testar

| Modo | Dados e rede | Configuração |
| --- | --- | --- |
| Demo local (`--demo`) | Fixtures do repositório; sem chamadas Pluggy | Dispensa credenciais; não lê arquivos privados |
| Sandbox Pluggy | Dados fictícios servidos pela API externa | Exige aplicação, credenciais e item sandbox |
| Dados reais | Dados autorizados disponíveis no provedor | Exige acesso da aplicação, item autorizado e PLUGGY_ALLOW_REAL_DATA=true |

Não confundir demo local com sandbox remoto. O [guia de avaliação](../guias/avaliacao-end-to-end.md) usa exclusivamente a demo local. Dashboard e portais de acesso pessoal podem ter fluxos e elegibilidades diferentes: um item visível em um portal não comprova acesso pelas credenciais configuradas. Planos, preços e liberações devem ser confirmados diretamente com a Pluggy; não são requisitos para executar a demo.

## O que o backend consulta

| Endpoint Pluggy | Uso |
| --- | --- |
| POST /auth | Obter API Key no servidor |
| GET /items/{itemId} | Validar conexão, estado, consentimento e sandbox |
| GET /accounts?itemId=… | Descobrir contas e cartões |
| GET /bills?accountId=… | Listar faturas do cartão |
| GET /v2/transactions?accountId=… | Percorrer transações por cursor |

A lista de caminhos permitidos está em PluggyClient. O projeto valida o escopo das respostas, percorre páginas e rejeita inconsistências; filtros e relatórios são feitos no backend. O produto de investimentos existe na plataforma, mas **não há rotas ou tela de investimentos implementadas aqui**. Sua adoção exige validar cobertura e consentimento, além de desenvolver o adaptador.

## Atualização, faturas e limites

Consultar novamente o projeto não força sincronização no banco. `fetchedAt` registra o instante da consulta local, não garante que a instituição tenha atualizado os dados naquele instante. Ausência de lançamento não prova ausência de gasto.

Faturas vinculadas usam billId exato. A prévia usa pendentes sem vínculo e um intervalo inclusivo pela data do lançamento; ela não reconstrói uma fatura oficial. Parcelas futuras podem existir, por isso o filtro importa. Leia [fatura aberta](../api/fatura-aberta.md) e a [documentação de parcelas](https://docs.pluggy.ai/en/docs/products/credit-card-installments).

O código exige item atualizado com execução bem-sucedida e verifica consentimento informado. Falhas de acesso, autenticação ou coleta não devem ser interpretadas como saldo zero. Dados reais não foram usados na revisão desta documentação.

## Continuação

- [Configurar credenciais localmente](../guias/configuracao.md)
- [Configurar múltiplas conexões](../guias/multiplos-bancos.md)
- [Rotas da nossa API](../api/rotas.md)
- [Registro histórico da prova de conceito](../historico/validacao-pluggy-2026-11.md)
