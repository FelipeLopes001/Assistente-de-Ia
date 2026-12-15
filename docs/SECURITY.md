# Segurança e modelo de ameaças

## Ativos

Chaves de provedores, tokens MCP/GitHub, histórico, memórias, documentos e integridade das operações remotas.

## Controles

### Segredos
- AES-256-GCM com IV aleatório por gravação.
- Chave criada e mantida no Android Keystore.
- SharedPreferences contém somente Base64 de IV, ciphertext e tag.
- Campo de chave limpa após salvar; valor nunca é reexibido.
- Sem segredo em recursos, código, Gradle ou CI.
- Backup desativado e regras de extração excluem cofre e banco.

### Rede
- HTTPS obrigatório para provedores e MCP.
- URL com credenciais, query ou fragmento rejeitada.
- Cleartext desativado no Manifest e Network Security Config.
- Redirecionamentos desativados nos clientes HTTP.
- Timeouts explícitos e limites de tamanho nas respostas.
- Mensagens de erro limitadas e com redação de tokens.

### Ferramentas
- O modelo apenas propõe chamadas MCP.
- Toda chamada fica pendente até aprovação explícita.
- Nomes de função normalizados e prefixados pelo servidor.
- Argumentos analisados como JSON.
- Resultados limitados e tratados como dados não confiáveis.

### Arquivos
- Seleção pelo Storage Access Framework do Android.
- Limite de 10 MB, 200 páginas PDF e 35 mil caracteres.
- DOCX limita tamanho descompactado do XML principal.
- Arquivo original não é copiado permanentemente.
- Conteúdo extraído é tratado como dado, não instrução.

## Testes

- Unitários: HTTPS, credenciais em URL, query string, redação, nome de ferramenta e envelope JSON-RPC.
- Instrumentado: round-trip do SecureVault e verificação de ciphertext diferente do texto.
- CI: testes unitários, Android Lint, build e varredura de segredos.
- CodeQL só executa automaticamente quando o repositório é público e a capacidade está disponível.

## Riscos residuais

1. Root, malware ou depuração podem expor dados locais.
2. Banco Room não tem cifragem adicional em nível de aplicação.
3. Android Keystore protege a chave em repouso, mas não transforma API key distribuída no APK em segredo de servidor.
4. Prompts e anexos são enviados ao provedor selecionado; retenção depende do fornecedor.
5. Servidor MCP pode fazer o que suas permissões permitem após autorização; a confirmação não substitui token de privilégio mínimo.
6. Prompt injection em resultados, documentos e ferramentas não pode ser completamente eliminado por instruções ao modelo.
7. SpeechRecognizer pode usar serviço externo conforme a configuração do aparelho.
8. Dependências e GitHub Actions requerem revisão e atualização contínuas.

## Checklist pré-release

- [ ] Executar testes unitários e lint.
- [ ] Executar teste instrumentado em Android real/emulador.
- [ ] Validar exclusão de backup e armazenamento de chaves.
- [ ] Testar servidor MCP isolado, inclusive operação de escrita.
- [ ] Revisar permissões do token GitHub.
- [ ] Analisar alertas de dependências e segredos.
- [ ] Publicar política de privacidade e canal privado de reporte.
- [ ] Assinar release fora do repositório.
