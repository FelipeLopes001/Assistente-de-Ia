# Meu Assistente IA

Aplicativo Android nativo e independente de PC.

## Primeiro corte (0.1.0)
- Interface de chat minimalista em Jetpack Compose.
- Configuração de chave OpenRouter (somente em memória nesta versão).
- Consulta dinâmica do catálogo de modelos.
- Envio de mensagens via Chat Completions.
- Transcrição por SpeechRecognizer do Android.

## Abrir e executar
1. Abra este repositório no Android Studio.
2. Use JDK 17 e Gradle 8.11.1 ou compatível.
3. Sincronize o Gradle e execute o módulo `:app` em um aparelho Android 8.0 ou superior.

## Próximas etapas
1. Armazenamento de credenciais com Android Keystore.
2. Gateway multi-provedor e streaming SSE.
3. Histórico local com Room.
4. MCP universal: descoberta de capabilities/tools, Streamable HTTP, autenticação e confirmação de operações de escrita.
5. Pesquisa web com provedor configurável, resultados e citações.
6. Upload de documentos, STT/TTS avançado e memória local.

## Segurança
A chave OpenRouter não é persistida nesta versão. Não coloque chaves em código-fonte, commits ou APKs compartilhados.
