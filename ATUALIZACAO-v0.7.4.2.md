# Sentinel v0.7.4.2 — Fast Connect

Atualização incremental sobre a v0.7.4.1. Preserve o Worker existente, wrangler.jsonc, Firebase, credenciais e vínculos. Não há migração de banco.

## Mudanças
- Câmera em espera: consulta a cada 4 s em vez de 6 s; sensor físico Android permanece suspenso sem espectadores autorizados.
- Negociação: consultas de 1 s durante até 20 s, em vez de 12 s, enquanto a conexão não estiver estabelecida. Android considera a conexão ICE (não apenas a resposta SDP).
- Ao abrir Controles de uma prévia conectada, reutiliza o mesmo peer e a autorização válida quando não há consulta em andamento. Caso contrário, substitui atomicamente a sessão anterior com o token de retomada, no mesmo usuário e sessão autenticada. Não libera acesso adicional nem aumenta o limite de espectadores. Outras prévias são encerradas localmente.
- Navegação não aguarda a confirmação remota do encerramento das prévias. A câmera web não aguarda a promessa de wake lock para iniciar a sinalização; um wake lock tardio é liberado se a captura já terminou.
- Atualização de disponibilidade na central a cada 5 s enquanto há câmeras indisponíveis visíveis e as prévias não estão pausadas; 15 s nas demais situações. Evita renegociar uma oferta já existente para o mesmo epoch.
- Mensagens de etapa de ativação e cache atualizado. Captura de áudio, saída alternativa, proteção térmica, limites de bitrate e verificações de autorização de 15 s preservados.

## Instalar
1. Extraia sobre a v0.7.4.1, mantendo a pasta .git e as configurações do Worker.
2. `npm test` e `npm run deploy`.
3. `git add .`, `git commit -m "Sentinel v0.7.4.2 - Fast Connect"`, `git push origin main`.
4. GitHub Actions: baixe `Sentinel-Camera-v0.7.4.2-APK` após compilação bem-sucedida. Atualize os celulares câmera e espectador. Não desinstale se for possível atualizar com a mesma assinatura.
5. Atualize a página (Ctrl+F5) e confirme a versão 0.7.4.2.

## Validar
- Cronometre o tempo entre Ativar e o status disponível; depois o tempo entre Visualizar e o primeiro quadro. Repita três vezes na mesma rede e com o mesmo perfil 480p, comparando com a versão anterior se possível.
- Abra Controles de uma prévia já ao vivo; confirme que não há espera de renegociação quando a conexão puder ser reaproveitada.
- Encerre a visualização, confirme retorno ao modo econômico e reabra. Teste também áudio, revogação de um espectador, tela apagada e redes distintas.
- O sensor precisa de tempo físico para reativar. O intervalo de consulta não equivale ao tempo total. Em espera, a nova configuração equivale nominalmente a 21.600 consultas/dia por câmera contra 14.400 anteriormente (+50%); o número real depende da duração das requisições e da atividade. O consumo real de bateria não foi medido. A central também pode fazer mais consultas de biblioteca ao esperar uma câmera offline.

## Validação local e limites
36 testes Node aprovados. Testes Chromium de interface, captura web sintética, wake lock pendente, áudio, central e cinco resoluções aprovados. O teste de reaproveitamento simula o estado conectado do peer (não mede a transmissão ICE real). Não compilado Android neste ambiente, nem publicado no Cloudflare. Sem medição real de latência, bateria ou áudio físico. WebSockets e codificação de hardware não fazem parte deste hotfix; TURN pode ser necessário em certas redes.
