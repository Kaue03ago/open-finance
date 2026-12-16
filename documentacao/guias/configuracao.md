# Configuração e privacidade

O arquivo privado .env permanece na raiz OpenFinance e está ignorado pelo Git. O modelo público está em backend/.env.example. Preencha localmente; não compartilhe o arquivo nem copie credenciais em documentos, logs ou código frontend.

| Variável | Finalidade |
| --- | --- |
| PLUGGY_CLIENT_ID | Identifica a aplicação Pluggy. |
| PLUGGY_CLIENT_SECRET | Segredo da aplicação. |
| PLUGGY_ITEM_ID | Item de fallback quando não existe connections.local.json; também usado pela CLI antiga. |
| PLUGGY_ALLOW_REAL_DATA | true permite leitura de item real na API; false é o padrão. |

As variáveis do ambiente prevalecem sobre o arquivo. Após alterar a configuração, reinicie o backend. Não sobrescreva um arquivo preenchido ao copiar o exemplo.

Cada item deve estar acessível às mesmas credenciais da aplicação. Cadastre as conexões em connections.local.json e selecione o banco na interface. Veja o [guia de múltiplos bancos](multiplos-bancos.md).

O backend acessa a Pluggy pela rede para consultas reais. Execução local não significa que o provedor deixa de participar. Valide dados reais localmente e compartilhe apenas erros sanitizados quando precisar de ajuda. A restrição do usuário de não permitir acesso do assistente ao .env continua válida.

Para detalhes do fluxo de autorização, consulte [integração Pluggy](../integracoes/pluggy.md). Planos e cobertura devem ser confirmados com o provedor; o guia diferencia a integração atual do registro histórico.
