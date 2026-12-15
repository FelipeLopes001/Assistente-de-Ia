# Testes e evidências

## CI automatizado

O workflow Android executa:
1. :app:testDebugUnitTest;
2. :app:lintDebug;
3. :app:assembleDebug.

Build verde não comprova integração com cada fornecedor; use credenciais de teste em validações manuais.

## Testes unitários atuais

- HTTPS obrigatório e bloqueio de URLs com credenciais/query.
- Redação de tokens Bearer e api_key em erros.
- Normalização de nomes de ferramentas MCP.
- Envelope JSON-RPC e notificações sem ID.

## Teste instrumentado

SecureVaultInstrumentedTest grava segredo sintético, faz leitura descriptografada e verifica que o valor persistido é ciphertext.

    gradle --no-daemon :app:connectedDebugAndroidTest

O CI padrão não inicia emulador; o teste instrumentado só pode ser marcado como aprovado após execução em aparelho/emulador.

## Matriz manual pré-release

| Área | Teste | Resultado esperado |
|---|---|---|
| Provedor | Salvar chave | Campo limpa e chave não é exibida |
| Catálogo | Listar modelos | Modelos apresentados ou erro seguro |
| Chat | Streaming | Texto chega progressivamente |
| Histórico | Reiniciar app | Conversas permanecem |
| Pesquisa | Tavily/Brave | Fontes HTTPS exibidas |
| MCP | Conectar servidor | Ferramentas descobertas |
| MCP | Chamada de escrita | Nenhuma execução antes de Aprovar |
| MCP | Recusar chamada | Ferramenta não é chamada |
| Arquivos | PDF/DOCX dentro do limite | Texto incluído no contexto |
| Arquivos | Arquivo acima do limite | Leitura bloqueada |
| Voz | Negar microfone | App segue utilizável |
| Cofre | Teste instrumentado | Ciphertext difere do original |
| Rede | URL HTTP ou query de token | URL rejeitada |

Registre no PR a URL da execução, jobs concluídos e versão Android. Não marque funcionalidade como validada apenas porque o APK compilou.
