# Arquitetura

## Camadas

Compose UI -> AssistantViewModel -> serviços e repositórios:
- Room: conversas, mensagens, servidores MCP, memórias.
- SecureVault: AES-256-GCM com chave Android Keystore.
- LlmProviderClient: catálogo, Chat Completions e SSE.
- WebSearchClient: Tavily e Brave.
- McpClient: JSON-RPC 2.0 sobre Streamable HTTP atual e legado.
- DocumentReader: extração textual limitada de arquivos.

O ViewModel expõe StateFlow. A rede e leitura de documentos são executadas em corrotinas fora da thread principal.

## Persistência

Room guarda conversas, mensagens, metadados MCP e memórias. Credenciais não entram no banco: SecureVault mantém ciphertext em SharedPreferences e a chave no Android Keystore. O banco de histórico não é cifrado em nível de aplicação. Backup Android está desativado.

## Provedores

Os adaptadores usam OpenAI Chat Completions, GET /models e POST /chat/completions, com SSE e tool_calls. A URL é configurável, mas exige HTTPS. A compatibilidade do catálogo e dos recursos depende do fornecedor.

## Pesquisa web

Tavily usa POST e Brave usa X-Subscription-Token. Resultados HTTPS são limitados em quantidade e tamanho e tratados como dados não confiáveis.

## MCP

O cliente prioriza Streamable HTTP na revisão 2026-07-28, com POST por mensagem, metadados de versão em params._meta e cabeçalhos espelhados obrigatórios. Mantém fallback para a revisão 2025-11-25 com initialize, notifications/initialized e session ID. Respostas JSON e SSE são aceitas. Nomes de ferramentas são prefixados pelo ID do servidor; chamadas dependem de aprovação. Anotações de cabeçalho x-mcp-header em propriedades compatíveis são validadas e codificadas com segurança.

## Arquivos e voz

TXT, MD, CSV, JSON, XML, LOG, PDF e DOCX são extraídos em memória, com limites de bytes, páginas e caracteres. SpeechRecognizer e TextToSpeech dependem dos serviços Android instalados.

## Plataforma

Min SDK 26, JDK 17, Kotlin 2.1.10, Compose Compiler plugin e Room com KSP. OkHttp é usado para conexões externas.
