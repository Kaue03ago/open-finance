# Configuração e privacidade

O arquivo privado .env permanece na raiz OpenFinance e está ignorado pelo Git. O modelo público está em backend/.env.example. Preencha localmente; não compartilhe o arquivo nem copie credenciais em documentos, logs ou código frontend.

| Variável | Finalidade |
| --- | --- |
| PLUGGY_CLIENT_ID | Identifica a aplicação Pluggy. |
| PLUGGY_CLIENT_SECRET | Segredo da aplicação. |
| PLUGGY_ITEM_ID | Identifica a conexão consultada nesta execução. |
| PLUGGY_ALLOW_REAL_DATA | true permite leitura de item real na API; false é o padrão. |

As variáveis do ambiente prevalecem sobre o arquivo. Após alterar a configuração, reinicie o backend. Não sobrescreva um arquivo preenchido ao copiar o exemplo.

O item precisa estar acessível às credenciais da aplicação. Cada conexão possui seu próprio identificador; múltiplas conexões simultâneas na configuração ainda são planejamento. O frontend atual seleciona contas/cartões da conexão configurada, sem trocar o itemId.

O backend acessa a Pluggy pela rede para consultas reais. Execução local não significa que o provedor deixa de participar. Valide dados reais localmente e compartilhe apenas erros sanitizados quando precisar de ajuda. A restrição do usuário de não permitir acesso do assistente ao .env continua válida.

Para detalhes do fluxo de autorização, consulte [integração Pluggy](../integracoes/pluggy.md). Informações de planos e cobertura nesse registro são históricas e precisam ser reconfirmadas com o provedor antes de contratação.
