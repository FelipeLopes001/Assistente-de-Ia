# Contribuindo

1. Abra issue antes de mudanças extensas.
2. Não inclua chaves, tokens, dumps de conversa ou documentos reais.
3. Mantenha chamadas HTTP e leitura de documentos fora da thread principal.
4. Preserve confirmação explícita antes de qualquer chamada MCP.
5. Adicione testes unitários para validações e serialização.
6. Atualize docs quando protocolos, persistência ou limites mudarem.
7. Execute antes de abrir PR:

    gradle --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

Siga SECURITY.md e o modelo de ameaças em docs/SECURITY.md.
