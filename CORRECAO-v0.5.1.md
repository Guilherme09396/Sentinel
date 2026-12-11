# Sentinel v0.5.1 — Cloud Fix

## Atualização
- Pare o monitoramento no Android antes de atualizar.
- Extraia o ZIP sobre a cópia local do repositório atual, mantendo `.git`, `wrangler.jsonc` personalizado e qualquer configuração local. Use o mesmo Worker (`sentinel`), a mesma conta e o mesmo namespace Durable Object. A migração v1 é mantida; não há exclusão de registros.
- Execute `npm test`, `npm install` (se necessário) e `npm run deploy` na pasta que contém `package.json`.
- Confira `/api/health` no endereço publicado: a resposta deve indicar `0.5.1`.
- Envie a atualização com `git add .`, `git commit -m "Sentinel v0.5.1 - Cloud Fix"`, `git push origin main`. Não envie dados privados, segredos ou arquivos de configuração com credenciais.
- No GitHub Actions, selecione a execução referente ao novo commit e baixe `Sentinel-Camera-v0.5.1-APK` após sucesso. Extraia o ZIP e instale o APK no aparelho câmera. A compilação não foi executada neste ambiente. Se houver erro de assinatura, não desinstale antes de considerar que isso apaga a identidade local da câmera. A versão debug não tem assinatura de distribuição permanente.

## Teste prioritário (dois aparelhos)
1. No APK, use o mesmo endereço workers.dev e escolha 480p. Ative a câmera; deve aparecer Aguardando monitor.
2. Copie o convite privado. No outro aparelho, abra o link no Chrome. Não abra no próprio aparelho câmera. O vínculo deve ser salvo sem começar a transmissão.
3. Toque em Visualizar. O APK deve indicar Monitor detectado, depois Conectando monitor e, se a mídia conectar, Monitor conectado.
4. Encerre o monitoramento e confirme que a câmera permanece salva como indisponível. Ative novamente com a mesma identidade e endereço; a visualização aberta deve tentar reconectar.
5. Teste a tela bloqueada somente depois de confirmar o vídeo com a tela ligada. Use Wi-Fi comum nos dois aparelhos inicialmente; redes diferentes podem exigir TURN.

## Diagnóstico
Se a câmera fechar novamente, conecte o aparelho câmera ao computador com depuração USB autorizada. Instale Android Platform Tools (https://developer.android.com/tools/releases/platform-tools). No PowerShell, execute `adb logcat -c` antes de reproduzir a falha e `adb logcat -b crash -d` depois. Para os estados do Sentinel, use `adb logcat -d -s SentinelCamera AndroidRuntime`. Revise os logs e remova URLs privadas, convites, tokens e outros dados pessoais antes de enviar os trechos do erro. O código adiciona permissões de rede, encoder por software para diagnóstico e logs; isso não confirma a causa do crash. Não foi possível executar Gradle nem testar Android físico neste ambiente.
