# Sentinel 0.6.1 — Firebase

Atualização incremental sobre **0.5.1 Cloud Fix**. Site/PWA + APK Android (câmera nativa). Novo modelo de identidade por e-mail verificado, autorização por conta e sinalização por espectador. O vídeo continua WebRTC, não armazenado pelo servidor.

## Antes de publicar

Leia `PUBLICAR.md`. Esta atualização é uma migração de segurança **incompatível com os convites antigos**. Os registros anteriores ficam no Durable Object, mas as antigas rotas anônimas não são usadas pelo novo Worker. É preciso cadastrar as câmeras uma única vez no novo modelo. Não exclua o Worker nem altere a migração `v1` do Wrangler. Não faça rollback para v0.5.1 com câmeras privadas em uso: o rollback reativa o protocolo antigo. Mantenha o endereço definitivo do Worker.

## Recursos

- Login por e-mail e senha via Firebase Auth com verificação obrigatória de e-mail, sessão própria no Worker de 12 horas em cookie HttpOnly/Secure/SameSite=Strict.
- Central responsiva com contagem, busca, filtros, status e último contato.
- Vínculo de Android por código aleatório, de uso único, válido por 5 minutos. O servidor HTTPS é definido no build via `SENTINEL_SERVER_ORIGIN`. Não existe campo de servidor no APK.
- Permissões individuais por conta de e-mail verificado; revogação pelo proprietário. A pessoa convidada entra no Sentinel antes de receber acesso. Não há link de acesso público ou chave de espectador persistida no navegador.
- Até 3 espectadores simultâneos por câmera (limite do backend, não garantia de desempenho). Uma conexão WebRTC independente por espectador. Para começar, use 480p.
- Vínculo permanente, disponibilidade por heartbeat, reconexão, modo câmera web e modo câmera Android com serviço em primeiro plano/notificação.
- Zoom digital local de 1× a 4× e deslocamento da imagem, tela cheia, som quando a origem oferece áudio, foto e gravação manual de até cinco minutos. O APK Android transmite vídeo sem áudio nesta versão. O zoom não altera a lente nem o conteúdo das gravações e fotos (captura original).
- Identidade do dispositivo Android protegida com Android Keystore AES-GCM; origem HTTPS fixa; bloqueio de captura de tela da Activity nativa; permissões e notificação visíveis. As gravações e fotos baixadas no monitor ficam sob responsabilidade do usuário.

## Arquitetura e segurança

O Worker utiliza `cloud/premium.mjs` no mesmo Durable Object existente, com prefixo de dados `p6:`. O Firebase é usado apenas para autenticação; as senhas e tokens de autenticação do provedor não são persistidos pelo Sentinel. Sessões locais, ACLs e sinalização ficam no Durable Object. O código de pareamento não libera visualização; é uma credencial de cadastro e deve ser mantido privado. Os tokens de sessão e de dispositivo são aleatórios e tratados como segredos. O servidor verifica ACL e sessão em cada operação de visualização; uma revogação remove a sessão de mídia e o próximo poll encerra a conexão correspondente. O aplicativo fecha conexões quando detecta falha de sinalização. A câmera web é encerrada ao sair da página/ocultar a aba; apenas o Android usa captura prolongada com tela bloqueada. Não há ativação remota sem autorização no aparelho.

HTTPS protege a sinalização; DTLS-SRTP protege mídia WebRTC. Não é criptografia de ponta a ponta independente do servidor de sinalização contra comprometimento do próprio serviço. O servidor e as contas autorizadas continuam sendo partes confiáveis. Um espectador autorizado pode gravar ou fotografar a tela. Não há promessa de risco zero. Mantenha Android, navegador, conta do Cloudflare e conta de e-mail atualizados e protegidos. Evite redes/dispositivos comprometidos. Antes de comercializar: auditoria independente, assinatura release permanente, estratégia de sessão/revogação por conta, retenção/limpeza de registros e limites de abuso, revisão de privacidade, testes de carga, TURN com credenciais temporárias, monitoramento e testes físicos. Não exponha o servidor Node antigo (`server.mjs`) nem o servidor de testes.

## Testes

`npm test`: 23 testes Node aprovados nesta entrega (incluindo 5 testes de autenticação Firebase com API simulada; armazenamento KV simulado). `python test/layout_test.py`: cinco tamanhos de tela aprovados, API simulada. `python test/browser_test.py`: teste de integração com câmera sintética e dois espectadores incluído; nesta execução o Chromium bloqueou a navegação (`ERR_BLOCKED_BY_ADMINISTRATOR`) antes de iniciar a mídia. Sem SDK/Gradle, o APK não foi compilado neste ambiente. Sem configuração Firebase/Cloudflare do usuário, a autenticação real e o Worker publicado não foram testados. A sessão Sentinel dura até 12 horas e não é revogada automaticamente por uma redefinição de senha no Firebase. Login Google não incluído. O APK continua beta debug.

## Referências

- https://firebase.google.com/docs/auth/web/password-auth
- https://firebase.google.com/docs/reference/rest/auth/
- https://www.rfc-editor.org/rfc/rfc8827.html
- https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-variables
