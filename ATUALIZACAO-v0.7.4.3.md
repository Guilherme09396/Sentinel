# Sentinel — v0.7.4.3 UI Fix (web)

Aplicar sobre v0.7.4.2 Fast Connect. Extraia na raiz do repositório, substituindo os arquivos listados. Não exclua configurações, banco ou credenciais.

- Notificações flutuantes não deslocam o conteúdo. Fechamento manual pelo botão ×.
- Sucesso: 4,5 s; erro: 8,5 s; instruções: 12 s. Mensagens idênticas consecutivas de consultas em segundo plano não renovam o prazo e são suprimidas durante 30 s. Ações explícitas podem apresentar novamente a mensagem.
- Os estados persistentes da câmera e da conexão continuam em seus próprios painéis. A indicação nativa de serviço de captura ativo do Android não é alterada.
- Cache do PWA atualizado. Versão web 0.7.4.3; versão nativa e API permanecem 0.7.4.2.

## Publicação

```powershell
npm test
npm run deploy
git add .
git commit -m "Sentinel v0.7.4.3 - UI Fix"
git push origin main
```

Atualize o navegador (Ctrl+F5 no desktop); feche e reabra o modo espectador Android. Não é necessário recompilar ou reinstalar o APK para esta correção web. A notificação permanente do serviço Android continua disponível por privacidade e controle do monitoramento.

## Validação

36/36 testes Node aprovados; teste Chromium de notificações em 360×800 e 1280×800 aprovado; teste de navegação Android simulada e compartilhamento web aprovado. API e mídia simuladas nos testes de interface. Não houve publicação real nem teste em aparelho físico. O modo Vigia é apenas proposta nesta etapa, sem detecção, reconhecimento ou notificações push implementados.
