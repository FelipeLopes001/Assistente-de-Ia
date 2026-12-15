# MCP remoto e GitHub

## Compatibilidade

Cliente JSON-RPC 2.0 para Streamable HTTP remoto, versão 2025-11-25. Envia POST ao endpoint MCP, aceita resposta application/json ou text/event-stream, usa cabeçalho de sessão quando o servidor fornece.

Fluxo:
1. initialize com protocolVersion, capabilities e clientInfo;
2. notifications/initialized;
3. tools/list com paginação limitada;
4. tools/call após aprovação do usuário.

## Conectar

Na aba MCP, informe nome, endpoint HTTPS completo e token Bearer opcional. Confira as ferramentas descobertas. O token fica no SecureVault; Room armazena apenas metadados do servidor.

## GitHub

Implante um servidor MCP para GitHub num ambiente confiável ou use gateway remoto que exponha Streamable HTTP. Crie token GitHub com escopo mínimo e configure autenticação no gateway. Adicione endpoint e token no aplicativo. Revise nome e argumentos de cada ferramenta antes de aprovar.

O app não embute token GitHub e não presume que um endpoint arbitrário seja oficial do GitHub.

## Aprovação

Toda ferramenta é tratada como potencialmente destrutiva. O aplicativo mostra servidor, ferramenta e argumentos JSON antes do botão Aprovar. Recusar envia ao modelo um resultado indicando que nada foi executado.

## Limitações

- MCP stdio não é executado dentro do APK.
- OAuth interativo não está implementado; use gateway que aceite Bearer.
- HTTP sem TLS não é permitido.
- Resources, prompts, sampling, roots e elicitation não são expostos nesta versão.
- A versão de protocolo é fixada no cliente; revise a especificação antes de atualizá-la.
