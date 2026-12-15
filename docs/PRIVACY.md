# Privacidade

## Armazenamento local

Conversas, mensagens, memórias e metadados MCP ficam no banco Room privado. Configurações comuns ficam em SharedPreferences. Tokens e chaves ficam cifrados com AES-GCM e chave Android Keystore. Arquivos originais não são retidos pelo leitor; o texto extraído é incluído na mensagem. O banco não é cifrado em nível de aplicação e backup está desativado.

## Transmissão

Ao enviar mensagem, texto e contexto da conversa são enviados ao provedor. Texto extraído de anexos também é enviado. Ferramentas e argumentos MCP são transmitidos ao servidor quando aprovados. Pesquisa web envia a consulta para Tavily ou Brave quando ativada.

O mecanismo Android de reconhecimento de voz pode processar áudio local ou remotamente, dependendo do serviço instalado.

## Controles

Remova conversas e memórias desnecessárias; remova servidores e tokens não usados; desative pesquisa web; utilize chaves dedicadas com escopo mínimo. Não envie conteúdo altamente confidencial sem avaliar termos e retenção dos fornecedores.

O app não implementa analytics, publicidade, rastreamento ou sincronização própria. Serviços externos podem registrar dados conforme suas políticas.
