# Meu Assistente IA

Aplicativo Android nativo para conversar com modelos hospedados, pesquisar na web, ler documentos e conectar ferramentas externas por MCP. Funciona diretamente no celular e não exige computador ou servidor próprio para o uso normal.

> **Estado:** versão 1.0.0 em desenvolvimento. O CI valida build, testes unitários e lint. Testes em aparelhos físicos e integração com servidores MCP reais ainda precisam ser executados antes de uma publicação estável.

## Funcionalidades

- Chat com streaming SSE e histórico persistente Room.
- OpenRouter, OpenAI, Google Gemini (endpoint OpenAI-compatible), Groq, DeepSeek, Mistral, Together AI, xAI e endpoint HTTPS personalizado.
- Consulta dinâmica de modelos quando o endpoint oferece /models; seleção manual de ID.
- Credenciais cifradas com AES-GCM e Android Keystore.
- Pesquisa web opcional com Tavily ou Brave Search e fontes clicáveis.
- Cliente MCP remoto Streamable HTTP: inicialização, descoberta de ferramentas e chamadas JSON-RPC.
- Aprovação explícita para toda chamada MCP sugerida pelo modelo.
- Leitura de TXT, MD, CSV, JSON, XML, LOG, PDF e DOCX com limites de tamanho.
- Transcrição de voz Android e leitura de respostas por Text-to-Speech.
- Memórias locais explícitas adicionadas pelo usuário.

## Requisitos e configuração

- Android 8.0 (API 26) ou superior.
- JDK 17, Android Studio recente e Gradle 8.11.1.
- Internet e chaves próprias dos serviços configurados.

Clone o repositório, abra no Android Studio, sincronize o Gradle e execute o módulo app. Em Ajustes, selecione provedor, informe Base URL, ID do modelo e chave. Para pesquisa web, configure Tavily ou Brave. Na aba MCP, adicione endpoint HTTPS remoto e token Bearer quando necessário.

As chaves são guardadas cifradas no armazenamento privado; o texto não é reexibido após salvar.

## Provedores

Os presets usam OpenAI Chat Completions, com streaming e tool_calls. Para Claude, utilize OpenRouter ou um gateway OpenAI-compatible. A API Anthropic Messages nativa ainda não possui adaptador próprio nesta versão. Consulte docs/PROVIDERS.md.

## MCP e GitHub

Para usar GitHub, conecte um servidor MCP GitHub hospedado em endpoint HTTPS remoto. O aplicativo não embute token próprio do GitHub. O transporte stdio não é executado pelo APK; utilize uma ponte MCP confiável que exponha Streamable HTTP. Consulte docs/MCP.md.

## Segurança e privacidade

- HTTPS obrigatório, sem redirects automáticos nos clientes.
- Backup Android desativado.
- Chaves cifradas; banco de conversas privado, mas sem criptografia adicional em nível de aplicação.
- Ferramentas MCP só são chamadas depois da aprovação na interface.
- Mensagens e trechos de documentos são enviados ao provedor de IA; pesquisas são enviadas ao serviço escolhido.

Leia SECURITY.md, docs/SECURITY.md e docs/PRIVACY.md.

## CI e testes

O Android CI executa:

    gradle --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

O teste do Android Keystore requer dispositivo ou emulador:

    gradle --no-daemon :app:connectedDebugAndroidTest

O APK é compilado em pushes e pull requests. O upload do artefato está desativado por padrão para evitar a cota de armazenamento do GitHub; pode ser habilitado em workflow_dispatch.

Consulte docs/TESTING.md.

## Limitações

Sem inferência local, Anthropic Messages nativo, MCP stdio, OAuth MCP interativo, OCR de PDF escaneado, análise de imagens/áudio anexados ou sincronização da memória. A pesquisa coleta resultados e trechos, não rastreia páginas ilimitadamente.
