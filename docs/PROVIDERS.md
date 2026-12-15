# Provedores de IA

## Protocolo

Presets usam API compatível com OpenAI Chat Completions:
- GET {baseUrl}/models
- POST {baseUrl}/chat/completions
- Authorization: Bearer API_KEY
- streaming SSE com data: e [DONE]
- ferramentas no formato tools e tool_calls.

Alguns endpoints não oferecem /models; nesses casos, informe o ID do modelo manualmente.

## Endpoints padrão

| Serviço | Base URL |
|---|---|
| OpenRouter | https://openrouter.ai/api/v1 |
| OpenAI | https://api.openai.com/v1 |
| Google Gemini | https://generativelanguage.googleapis.com/v1beta/openai |
| Groq | https://api.groq.com/openai/v1 |
| DeepSeek | https://api.deepseek.com/v1 |
| Mistral | https://api.mistral.ai/v1 |
| Together AI | https://api.together.xyz/v1 |
| xAI | https://api.x.ai/v1 |
| Personalizado | Endpoint HTTPS informado pelo usuário |

## Claude / Anthropic

A API nativa Anthropic Messages ainda não possui adaptador próprio. Claude pode ser selecionado pelo OpenRouter ou por gateway OpenAI-compatible.

## Boas práticas

Use chave dedicada, escopo mínimo e limite de gasto. Nunca envie a chave em issue, chat ou commit. A credencial cifrada no aparelho ainda é conhecida pelo provedor que a recebe para autenticar e processar a solicitação.
