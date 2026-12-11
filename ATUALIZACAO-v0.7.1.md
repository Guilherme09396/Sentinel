# Sentinel v0.7.1 — Audio & Privacy

Atualização incremental da v0.7.0. Extraia na raiz do projeto existente, preservando `.git`, as configurações personalizadas do Worker e os secrets. Não há migração de banco, troca de servidor ou alteração da configuração Firebase. Atualize tanto o site como o APK da câmera; o APK espectador atualizado também recebe os novos controles.

## Publicação

1. `npm test`
2. `npm run deploy`
3. `git add .`
4. `git commit -m "Sentinel v0.7.1 - Audio and Privacy"`
5. `git push origin main`
6. No GitHub Actions, aguarde uma compilação bem-sucedida do artefato `Sentinel-Camera-v0.7.1-APK`. Extraia o ZIP do artefato e instale o APK. Se houver incompatibilidade de assinatura, não desinstale antes de verificar a possibilidade de preservar os vínculos locais.

## Áudio ambiente

- No modo câmera Android, encerre uma captura anterior e habilite **Capturar áudio ambiente** antes de ativar. A opção é desligada por padrão para respeitar a privacidade. Autorize o microfone quando solicitado; se negar, pode iniciar apenas com vídeo. A notificação de primeiro plano informa quando o microfone foi habilitado. No modo câmera web, marque **Permitir áudio ambiente**.
- No modo espectador, abra a câmera e toque em **Ativar som** (ou **Som** na tela expandida). O áudio começa silenciado e volta a ficar silenciado após reconexão. O painel mostra a disponibilidade de uma faixa de áudio, não mede o volume real do ambiente.
- O áudio é unidirecional, da câmera para o espectador; falar de volta não faz parte desta atualização. O microfone não pode ser ativado remotamente. Teste também com a tela da câmera apagada, sujeito às limitações do Android.

## Proteções

O WebRTC já cifra a mídia com DTLS-SRTP. Nesta versão o servidor rejeita ofertas e respostas sem transporte DTLS-SRTP e fingerprint SHA-256 em SDP ou com chaves SDES. A sinalização usa HTTPS e exige os tokens e autorizações existentes. As sessões de visualização são isoladas por usuário e câmera. Após revogação, o backend bloqueia novas solicitações e a câmera encerra o peer quando recebe a atualização de permissões. Em condições normais a atualização da lista acontece a cada 3 segundos com espectadores; a revogação não é instantânea.

Os clientes atualizados têm uma janela de autorização de 15 segundos desde o início da última consulta bem-sucedida. Se ela expirar, o Android pausa as faixas de mídia (pode enviar silêncio/quadros pretos), e a página encerra os peers e limpa o vídeo recebido. Trata-se de uma proteção cliente-side sujeita a escalonamento, suspensão do navegador e funcionamento do sistema operacional, não de garantia de prazo absoluto. A próxima consulta válida permite recuperar o acesso autorizado. Atualize as câmeras antigas; elas não têm esta proteção adicional. A mídia não é gravada pelo backend. Fotografias e gravações manuais existentes no navegador permanecem locais ao dispositivo do espectador.

A validação SDP não substitui autenticação criptográfica independente entre os dispositivos. HTTPS e DTLS-SRTP protegem contra interceptação usual na rede, mas o servidor de sinalização ainda é confiável para a identidade do peer. Não protege contra dispositivo comprometido, roubo de conta, espectador autorizado que grave o conteúdo ou indisponibilidade de rede. A redefinição de senha Firebase ainda não revoga instantaneamente sessões Sentinel já emitidas (até 12h). Uma auditoria independente e verificação de identidade dos pares fora da sinalização são recomendadas antes de uso sensível ou comercial.

## Testes

- `npm test`: 32 testes aprovados, incluindo rejeição de SDP sem criptografia, isolamento e revogação.
- `python test/unified_ui_test.py`: 2 fluxos de interface com API/mídia simuladas.
- `python test/secure_sdp_browser.py`: ofertas e respostas reais geradas pelo Chromium, com áudio/vídeo, aceitas pela regra de sinalização. Não mede mídia na rede.
- `python test/audio_ui_test.py`: faixas sintéticas, controle de som e expiração da autorização na interface.
- `javac`/`java`: 7 verificações da janela de autorização em Java puro.
- Ainda pendentes: compilação Android pelo GitHub, captura física, estabilidade em segundo plano e testes de segurança em produção.

## Roteiro de aceitação em aparelhos reais

1. Ative áudio no Android e confira o indicador do sistema e a notificação.
2. Abra o vídeo em outro dispositivo e ative o som. Converse perto da câmera em local autorizado.
3. Bloqueie a tela e teste por cinco minutos. Desative o áudio e reinicie; confirme que só o vídeo é transmitido.
4. Com duas contas distintas, conceda acesso a uma, confirme transmissão e revogue; a outra deve perder acesso e não conseguir reconectar. Uma terceira conta sem acesso não deve ver a câmera.
5. Interrompa o acesso da câmera à sinalização mantendo, se possível, a rede local; confira a pausa de conteúdo e a recuperação após retornar. Teste também a perda total de internet e o retorno do vínculo.
