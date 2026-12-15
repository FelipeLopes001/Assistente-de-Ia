# MCP remoto e GitHub

## Compatibilidade

O cliente prioriza **Streamable HTTP da revisão 2026-07-28** e mantém fallback compatível para servidores da revisão 2025-11-25.

A revisão atual usa um único endpoint HTTP POST por servidor. Cada mensagem JSON-RPC é enviada em uma requisição independente; respostas podem ser JSON ou eventos SSE ligados àquela requisição. O cliente envia os metadados de protocolo em `params._meta` e espelha o método e, quando necessário, o nome da ferramenta nos cabeçalhos `Mcp-Method` e `Mcp-Name`.

Para interoperabilidade com servidores da revisão 2025-11-25, o cliente pode tentar o fluxo legado:
1. `initialize`;
2. `notifications/initialized`;
3. `tools/list` com paginação;
4. `tools/call` após aprovação.

A escolha da revisão é feita por tentativa moderna e fallback somente em respostas HTTP compatíveis com servidor legado. Erros explícitos de validação de cabeçalho e capability não são mascarados por fallback.

## Conectar

Na aba MCP, informe nome, endpoint HTTPS completo e token Bearer opcional. Confira as ferramentas descobertas. O token fica no SecureVault; Room armazena apenas metadados do servidor.

## GitHub

Implante um servidor MCP para GitHub em ambiente confiável ou use gateway remoto que exponha Streamable HTTP. Crie token GitHub com escopo mínimo e configure autenticação no gateway. Adicione endpoint e token no aplicativo. Revise nome e argumentos de cada ferramenta antes de aprovar.

O app não embute token GitHub e não presume que um endpoint arbitrário seja oficial do GitHub.

## Aprovação

Toda ferramenta é tratada como potencialmente destrutiva. O aplicativo mostra servidor, ferramenta e argumentos JSON antes do botão Aprovar. Recusar envia ao modelo um resultado indicando que nada foi executado.

## Segurança de cabeçalhos personalizados

A revisão 2026-07-28 permite anotações `x-mcp-header` no schema da ferramenta. O cliente aceita somente anotações em propriedades aninhadas, cabeçalhos com nomes simples e tipos primitivos string/integer/boolean. Valores são codificados em Base64 quando têm caracteres que não podem ser usados com segurança em cabeçalhos HTTP. Schemas de anotações inválidas são excluídos da lista de ferramentas.

## Limitações

- Transporte remoto HTTPS Streamable HTTP; MCP stdio não é executado dentro do APK.
- OAuth interativo não está implementado; use gateway que aceite Bearer.
- HTTP sem TLS não é permitido.
- Resources, prompts, sampling, roots, elicitation e MRTR não estão expostos nesta versão.
- O cliente não implementa fluxos duráveis de subscriptions/listen.
- Servidores 2025-11-25 são suportados pelo fallback legado; clientes/servidores mais antigos exigem adaptação adicional.
