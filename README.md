# Atualização v0.5.1

**Antes de seguir este guia, leia [CORRECAO-v0.5.1.md](CORRECAO-v0.5.1.md)**. O fluxo de cadastro agora salva o convite antes de iniciar a visualização.

# Sentinel v0.5.1 — Cloud Edition (beta)

## Objetivo
Site/PWA e câmera Android usam a mesma origem HTTPS fixa do Cloudflare Workers. A API preserva o protocolo v0.4 e utiliza um Durable Object com SQLite para vínculos, bibliotecas, leases e mensagens de sinalização. O vídeo WebRTC não é armazenado no backend. A aplicação não usa Cloudflare Tunnel em produção.

## Publicar
1. Extraia o ZIP em uma pasta nova, abra o PowerShell nessa pasta (onde está `wrangler.jsonc`). Use Node.js 22 ou superior.
2. Execute:

```powershell
npm test
npm install
npx wrangler login
npx wrangler whoami
npm run dev:cloud
```

Abra `http://localhost:8787` e `http://localhost:8787/api/health`. O modo local do Wrangler tem um banco separado da produção. Teste a criação de vínculo, a câmera indisponível e a reativação. Encerre o teste com Ctrl+C.

3. Publique na sua conta:

```powershell
npm run deploy
```

O Wrangler fará upload dos arquivos de `public`, implantará a API e provisionará o Durable Object pela migração `v1` de `wrangler.jsonc`. Caso ainda não tenha um subdomínio workers.dev, configure-o no painel Cloudflare. Use um Worker novo chamado `sentinel` ou, se esse nome já pertencer a outro projeto, altere apenas `name` antes de publicar pela primeira vez. Nunca renomeie o Worker nem o Durable Object sem uma migração planejada.

4. Copie a URL real informada no terminal (`https://sentinel.<seu-subdominio>.workers.dev`). Abra o site e a rota `/api/health`; a resposta esperada é `{"ok":true,"version":"0.5.1","storage":"durable"}`. Não use a URL ilustrativa. O site deve mostrar V0.5 · Cloud Edition. Não configure PUBLIC_ORIGIN e não inicie cloudflared ou npm start em produção. Depois de validar, o PC pode ser desligado.

## APK
O APK v0.4 aceita a URL nova e serve para um teste curto. Não use essa versão continuamente em produção porque consulta a API a cada 600ms. A v0.5 usa 3 segundos em visualização, 6 segundos sem monitor, e inclui mensagem DNS mais clara. Para gerar, copie os arquivos desta versão sobre o repositório GitHub já existente, preservando a pasta `.git`. Não copie `data`, `.wrangler`, `.dev.vars`, chaves ou dependências. O workflow corrigido (Java 17, SDK 35, Gradle 8.9) está incluído. Faça commit e push; baixe o artefato `Sentinel-Camera-v0.5.1-APK` na aba Actions após a execução verde. Extraia o ZIP, instale o APK e configure a URL real do Worker. Se o Android recusar a atualização por assinatura incompatível, o debug APK anterior pode precisar ser desinstalado, o que apaga seus dados locais. Faça isso antes de criar o vínculo definitivo. Não distribua o debug APK como versão comercial.

## Teste prioritário online
- Ative a câmera Android com o app aberto e compartilhe o convite uma única vez. Abra no navegador/PWA que será usado regularmente no monitor. Não use janela anônima ou o navegador interno de mensageiros se não quiser perder o cadastro.
- Confirme a imagem ao vivo. Bloqueie a tela da câmera e confirme se o serviço e a notificação permanecem ativos. Teste por pelo menos alguns minutos e verifique a bateria/temperatura.
- Encerre o serviço pela opção Encerrar. O monitor deve manter a câmera cadastrada como indisponível. Em queda abrupta, o heartbeat expira após 22 segundos, e a próxima consulta detecta a mudança.
- Abra novamente o APK e ative o monitoramento. A mesma identidade será reutilizada enquanto as preferências locais e o banco existirem. A tela de visualização tenta reconectar.
- Feche e reabra o monitor; confira Minhas câmeras. Teste em outra rede (4G/5G) além do Wi-Fi. Desligue o PC e confirme novamente.

## Custos e limitações
- Workers e SQLite Durable Objects têm cotas gratuitas diárias. Uma câmera sem visualizador consultando a cada 6s gera aproximadamente 14.400 polls por dia; dois clientes a cada 3s por 24h geram aproximadamente 57.600 polls, além de sinalização e biblioteca. Acompanhe as cotas compartilhadas da conta, incluindo duração e armazenamento. O plano gratuito não é promessa de disponibilidade 24h ilimitada. A versão atual usa polling para compatibilidade; WebSockets com hibernação são a evolução para escala.
- STUN é a configuração padrão. TURN pode ser necessário em NATs/redes restritas, tem custo potencial e não está provisionado. O Worker não é servidor de mídia. A API aceita configuração opcional `ICE_SERVERS_JSON` como secret, mas não use credenciais TURN fixas de longa duração para produção pública.
- O banco local antigo não é importado automaticamente, e dados do navegador e Android são separados por origem. Pareie novamente uma vez na URL fixa. Não apague `data` local se quiser manter a versão antiga para backup.
- Ainda não há login em nuvem. A biblioteca depende de cookie/localStorage e a câmera das credenciais locais. Limpar todos os dados, trocar navegador ou reinstalar pode exigir novo vínculo. Convites são segredos de acesso: não publique em repositórios, logs ou grupos públicos. A câmera só inicia com consentimento do operador; mantenha a notificação Android e monitore apenas ambientes autorizados.
- Esta versão é beta pessoal: a criação de câmeras é pública com limitação básica por IP, sem autenticação de cadastro, proteção antiabuso avançada ou recuperação de conta. Não divulgue como serviço comercial; limite uso a testes próprios. Para publicar amplamente, implemente autenticação e controles de abuso, quotas por usuário, TURN temporário e testes de estabilidade.

## Verificações desta entrega
12 testes Node aprovados (8 servidor local + 4 protocolo cloud usando armazenamento simulado). Sintaxe JS conferida. Não foi possível baixar Wrangler devido a falha DNS do ambiente (EAI_AGAIN); não houve teste no runtime workerd, deploy real ou compilação do novo APK neste ambiente. A validação física de câmera, redes diferentes e tela apagada permanece pendente. Não confundir a geração de um APK com validação da transmissão.
