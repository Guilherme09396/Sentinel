# Sentinel v0.4.0 — Persistent

Monitoramento autorizado via site/PWA e código-fonte Android. A biblioteca do monitor é permanente e independente da transmissão. O convite é necessário apenas no primeiro cadastro de cada câmera no mesmo monitor.

## Atualize sem perder as câmeras (Windows)

1. Encerre apenas o Node (`Ctrl+C`). Mantenha o Cloudflare Tunnel ligado e o mesmo endereço HTTPS.
2. Faça uma cópia protegida da pasta da v0.3. Extraia o ZIP da v0.4 **sobre a pasta existente** (o ZIP contém os arquivos diretamente). Não apague `data/`, especialmente `data/cameras.json`. Se extrair em outra pasta, copie `data/` inteira antes de iniciar. Se usa `SENTINEL_DATA_FILE`, mantenha o mesmo caminho absoluto.
3. Abra PowerShell na pasta do projeto:

```powershell
npm test
node iniciar-sentinel.mjs
```

Cole o endereço HTTPS atual do Cloudflare. Para iniciar localmente sem túnel, digite `local`. Também pode executar `node iniciar-sentinel.mjs https://SEU-ENDERECO.trycloudflare.com`. Node 20+, sem dependências npm. Não desative a proteção de origem.

4. Feche/reabra o site/PWA com internet e confirme `V0.4 · Persistent` no cabeçalho. Não limpe dados/cookies. Os vínculos v0.3 que ainda existam no armazenamento local são importados para a nova biblioteca de servidor quando o monitor abre a lista.

## Fluxo permanente

- No aparelho câmera, escolha Modo câmera, nome e qualidade, depois Ativar câmera. Para o primeiro vínculo, compartilhe o convite privado. No monitor, abra o link no navegador que usará sempre (Chrome/Edge, ou PWA com o mesmo perfil). A v0.4 valida e salva automaticamente o convite, mesmo se a câmera estiver desligada, e abre a visualização. Não exige colar o link ou clicar novamente. Se for necessário, também existe o campo de cadastro manual em Minhas câmeras.
- O cadastro é gravado no servidor, identificado por cookie HttpOnly persistente (1 ano) e mantido em cache no navegador. Ao voltar ao painel, o cadastro continua lá. Se o cache local desaparecer mas o cookie permanecer, a biblioteca é recuperada do servidor. A transmissão pode ser encerrada sem apagar o vínculo.
- No celular câmera, toque **Parar transmissão**. No monitor, a visualização mostra **Indisponível**. Se voltar às câmeras, o cadastro permanece. Ao ativar novamente no aparelho câmera, ele usa o mesmo ID e convite. O monitor que estiver visualizando tenta negociar vídeo automaticamente; na lista, o status volta a Disponível e basta tocar Visualizar. Uma perda abrupta pode levar 15–20 segundos para aparecer.
- Fechar e reabrir o monitor mantém a biblioteca e permite recuperar a sessão sem esperar expirar a anterior, quando o mesmo cookie/credencial de sessão estiver disponível. O vídeo exige que a captura esteja ativa. A câmera não pode ser iniciada remotamente. Um monitor simultâneo por câmera.
- Apenas **Remover** no monitor tira a câmera da biblioteca daquele monitor. **Excluir vínculo da câmera**, no aparelho câmera, revoga a identidade e o convite para todos.

## Endereço estável e dados

Use sempre a mesma origem HTTPS e perfil de navegador. O Quick Tunnel muda de endereço se reiniciado; para uso regular use um túnel nomeado com domínio fixo. WhatsApp/navegador embutido, navegador privado ou PWA com armazenamento isolado podem não compartilhar cookies. Use o mesmo contexto de navegação que cadastrou a câmera. Limpar cookies e armazenamento local simultaneamente elimina a credencial do monitor; sem login em nuvem, não existe recuperação automática nesse caso. A troca de endereço também pode exigir novo pareamento. Não confunda o cadastro permanente com transmissão permanente.

O servidor guarda `data/cameras.json` e `data/cameras.json.monitors.json`; preserve ambos e não publique os arquivos (contêm segredos de autorização). `SENTINEL_DATA_FILE` permite definir outro caminho; o arquivo de monitores acompanha esse caminho com sufixo `.monitors.json`. Use uma instância Node por base, mantendo o computador/servidor e túnel ativos. Reiniciar Node não apaga cadastros; a sessão WebRTC é nova. Reative a captura se necessário. Ao reiniciar a câmera, use o mesmo aparelho, perfil e URL. A migração inicial de câmera web para app Android cria uma nova identidade; vincule uma vez o convite nativo. As ativações seguintes do app usam a identidade nativa salva. Guarde o convite como senha e não compartilhe publicamente.

## Android: gerar APK de teste

**Não há APK compilado incluído.** O ambiente de desenvolvimento não possui Android SDK, Gradle e acesso de rede para baixá-los. O código Android foi incluído e atualizado, mas a compilação e a captura com tela apagada ainda não foram verificadas.

### Opção A: Android Studio (recomendada)

1. Instale Android Studio (https://developer.android.com/studio). Instale SDK Platform 35, Build Tools 35.0.0 e JDK 17; Gradle 8.9 / AGP 8.7.3. Abra a pasta `android/` como projeto. O projeto não tem wrapper binário; configure uma distribuição Gradle 8.9 local ou use a opção B.
2. Sincronize o Gradle. A dependência WebRTC precisa ser baixada do Maven Central. No menu Build, selecione Generate App Bundles or APKs > Generate APKs (o nome varia conforme a versão). Ou, com Gradle 8.9 no PATH, execute `gradle -p android :app:assembleDebug` a partir da raiz (o script `gerar-apk.ps1` faz o mesmo).
3. APK esperado: `android/app/build/outputs/apk/debug/app-debug.apk`. Instale apenas o APK que você compilou, no celular câmera. Não desative proteções gerais do Android.

### Opção B: GitHub Actions

1. Crie um repositório privado vazio no GitHub. Publique os arquivos do projeto, incluindo `.github/workflows/android-apk.yml` e `android/`. Nunca publique a pasta `data/`, arquivos de chaves ou credenciais.
2. No GitHub, Actions > Sentinel Android APK > Run workflow (também roda em push que altera o Android).
3. Se o workflow concluir com sucesso, abra a execução e baixe o artefato `Sentinel-Camera-v0.4.0-APK`. Extraia o ZIP do artefato e instale o arquivo `.apk`. Se falhar, consulte o log; este workflow não foi executado neste ambiente.
4. O APK é debug, não é versão de distribuição comercial. Builds CI podem usar chaves debug diferentes e exigir reinstalação, o que pode apagar o vínculo local. Para futuras atualizações persistentes, use a mesma chave de assinatura protegida, preferencialmente uma chave de release própria.

### Uso Android e validação

Informe a mesma origem HTTPS, autorize câmera/notificações e inicie o monitoramento enquanto o app está aberto. O serviço de primeiro plano usa notificação permanente com opção de encerrar. Bloquear o display deve permitir a captura enquanto o serviço estiver ativo; encerrar o serviço ou remover o app dos recentes solicita interrupção. Não há captura oculta nem início remoto. Android transmite vídeo sem áudio nesta versão. Web/PWA exige a página ativa e pode parar com tela bloqueada. Teste com o aparelho real por 5, 15 e 30 minutos, incluindo desligar/reativar, internet móvel, bateria e aquecimento. Use somente em ambientes autorizados e informe as pessoas. Não dependa deste protótipo como único sistema de segurança.

## Rede

WebRTC e STUN por padrão; redes que bloqueiem conexão direta podem exigir TURN. `ICE_SERVERS_JSON` permite configurar servidores ICE. O Cloudflare Tunnel transporta sinalização, não o vídeo. TLS próprio: `TLS_KEY`/`TLS_CERT`; `PORT` padrão 8787, `HOST` padrão 127.0.0.1. Não é Cloudflare Worker. Sem login de usuário, gravação contínua, IA ou notificações push.

## Validação realizada nesta versão

- `npm test`: 8 testes de API aprovados (incluindo biblioteca persistente, isolamento dos monitores, revogação, retorno da câmera e recuperação após reinício do servidor).
- `python test/library_test.py`: fluxo visual em Chromium isolado, com API/armazenamento simulados: abrir convite direto, vincular offline, retorno do estado, fechar visualização, restaurar biblioteca sem cache, remover.
- `python test/layout_test.py`: 5 resoluções, controles e navegação simulados.
- `python test/browser_test.py`: roteiro de integração real com mídia sintética; acesso HTTP local do Chromium foi bloqueado por política do ambiente, portanto não foi validado. APK e tela apagada não validados.

Referências: https://developer.android.com/develop/background-work/services/fgs/service-types ; https://github.com/webrtc-sdk/android ; https://docs.github.com/en/actions/tutorials/store-and-share-data .
