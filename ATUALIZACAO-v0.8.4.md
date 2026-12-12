# Sentinel v0.8.4 — Replay Android (beta)

Atualização incremental para v0.8.3, sem migração de banco. Inclui alterações nativas: atualize ambos os APKs depois da publicação do site.

## Instalação

1. Extraia o ZIP na raiz do projeto, substituindo os arquivos. Preserve `.dev.vars`, as configurações Cloudflare/Firebase, chaves VAPID e o endereço `SENTINEL_SERVER_ORIGIN` no GitHub.
2. `npm install`, `npm test`, `npm run deploy`.
3. `git add .`, `git commit -m "Sentinel v0.8.4 - Replay Android"`, `git push origin main`.
4. Confira o workflow Sentinel Android APK em GitHub Actions. O artefato será `Sentinel-Camera-v0.8.4-APK`.
5. Em repositório público, o workflow publica automaticamente uma pré-release na branch main, com APK e SHA-256, após compilação e validação de assinatura. A página `/android-guide` e o botão Baixar APK no cabeçalho apontam para o arquivo dessa versão. O download só estará disponível depois da publicação bem-sucedida. Em repositório privado, não há publicação pública automática; use o artefato do Actions ou configure separadamente uma hospedagem pública para o APK, sem tornar o código-fonte público por obrigação. Se a release já existir, não é sobrescrita; use uma nova versão para publicar nova compilação.
6. Instale o novo APK nos celulares. Se o Android recusar a atualização por assinatura diferente, **não desinstale sem considerar o vínculo existente**: desinstalar pode apagar credenciais locais e exigir novo vínculo. Utilize a mesma assinatura do APK instalado sempre que possível.

### Assinatura do APK (beta)

A compilação continua utilizando o tipo debug. Para evitar assinatura aleatória entre execuções, o workflow aceita o secret opcional `SENTINEL_DEBUG_KEYSTORE_B64` com uma debug keystore persistente (alias `androiddebugkey`, senhas padrão `android`). Se já possui a chave usada para assinar o APK instalado, use essa mesma chave. Caso contrário, gerar uma nova chave persistente não recupera a assinatura anterior. Não publique nem envie a chave privada no repositório; guarde uma cópia segura.

Se já possui uma debug keystore apropriada no Windows, obtenha o Base64 localmente, diretamente para a área de transferência:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard
```

Cole apenas no GitHub: Settings → Secrets and variables → Actions → New repository secret → `SENTINEL_DEBUG_KEYSTORE_B64`. Sem esse secret, o APK beta ainda é compilado, mas a assinatura pode variar. A distribuição comercial exige uma chave de release permanente, não o modo debug. Não desative proteções do Android.

## Tela cheia

- Botão ⛶ na barra superior nativa: oculta a barra do aplicativo e as barras do sistema (conforme suporte Android). Saia pelo X ou Voltar.
- Central: Expandir solicita tela cheia do navegador além do layout imersivo existente.
- Controles de câmera: tela cheia existente preservada; Replay possui botão próprio de tela cheia.
- Saída para plano de fundo mantém encerramento das conexões, e FLAG_SECURE permanece no APK.

## Replay nativo Android

Antes de iniciar a câmera, ative **Replay · última hora**. A escolha é explicitamente local, padrão desligado. O serviço grava VP8 a 320×240, alvo de 8 fps e 200 kbit/s, utilizando MediaCodec e empacotamento WebM em RAM, a partir da captura existente. A seleção de encoder pelo sistema não garante hardware em todos os aparelhos. Os clipes iniciam em keyframe e têm aproximadamente 20 segundos. O histórico cresce até 60 minutos ou o limite de 128 MiB; a retenção pode ser menor. Sem áudio. Não há arquivos de gravação nem armazenamento de vídeo no servidor.

No espectador proprietário, abra os controles da câmera e consulte a linha do tempo. Aguarde o primeiro segmento completo. A transferência usa o canal de dados da conexão WebRTC já autenticada; o servidor informa quais epochs pertencem ao proprietário. Convites não recebem o canal. O serviço limita a transferência a um trecho por vez, verifica o prazo de autorização a cada bloco e fecha canais ao revogar a sessão. O replay é descartado ao parar o serviço, na perda de autorização ou sinalização e no aquecimento severo. O modo contínuo usa mais bateria que o modo econômico. Não se garante eliminação forense de cópias internas do sistema/codec, nem gravação de uma hora sob quaisquer condições. Não há recuperação após desligar ou reiniciar.

## Testes efetuados

- `npm test`: 53/53.
- `test/layout_test.py`: cinco resoluções, 360×800 a 1920×1080.
- `test/replay_ui_test.py`: interface e transferência simulada, mobile/desktop.
- `test/fullscreen_download_ui_test.py`: API de tela cheia em Chromium para Replay e central; link e layout da página de download; não baixa APK real.
- `ReplayBufferTest.java`: expiração, zeragem, obtenção de blocos, keyframe inicial. Um WebM de três segundos, com 24 quadros VP8 gerados por FFmpeg, foi empacotado pela classe Java e decodificado sem erro pelo FFmpeg.
- `git diff --check` e sintaxe JS/YAML.

Não foi possível compilar o APK no ambiente (SDK/Gradle ausentes), executar MediaCodec real, testar a transferência WebRTC Android, medir bateria, testar tela cheia no WebView físico ou publicar a release. Valide estes itens no aparelho depois do build. Se o encoder não suportar VP8/YUV, o Replay sinaliza indisponibilidade e a transmissão normal permanece independente. Teste opt-in, gravação por 25–45 segundos, reprodução em outro aparelho, saída de tela cheia, tela apagada, expiração, desligamento, perda de internet, acesso convidado e temperaturas elevadas. O Vigia e as notificações push existentes permanecem sem mudanças funcionais nesta versão.
