# Sentinel 0.7.3 — Studio

Atualização incremental sobre a v0.7.2. Não substitui `wrangler.jsonc`, secrets do Firebase, nem dados. Preserve a pasta `.git`. Encerre a captura antes de instalar o APK novo.

## Atualizar

```powershell
npm test
npm run deploy
git add .
git commit -m "Sentinel v0.7.3 - Studio"
git push origin main
```

No GitHub Actions, baixe `Sentinel-Camera-v0.7.3-APK` quando a compilação terminar. Atualize especialmente o celular câmera para aplicar a negociação mais rápida no Android. Se o APK não puder ser atualizado por diferença de assinatura, não desinstale antes de considerar que isso pode apagar a identidade local da câmera. Mantenha a variável `SENTINEL_SERVER_ORIGIN` existente. No site, recarregue a página; feche e reabra o PWA se necessário.

## Experiência

- Central ao vivo em primeiro plano, gerenciamento separado visualmente, atalho Gerenciar, navegação adaptada ao tamanho de tela e indicadores de estado.
- Grade de uma ou duas colunas, com até quatro dispositivos simultâneos e preferências locais por conta, incluindo pausa das prévias.
- Expandir: ocupa a área disponível do site/PWA/WebView. Não força as barras nativas do navegador ou do Android a desaparecer.
- Toque na imagem: destaca a prévia existente e abre o seletor das câmeras da grade. A mesma sessão de vídeo é mantida; não se cria novo join. As demais prévias continuam ativas para alternância rápida, mas ficam silenciadas. Voltar à grade ou sair do modo expandido mantém as sessões existentes. O botão Controles abre a visualização individual com zoom, orientação e demais recursos; este fluxo ainda renegocia a conexão.
- Pausar prévias, sair da central ou colocar em segundo plano libera as conexões. Cada prévia ocupa uma das três vagas por câmera. Escolha a central personalizada se precisar reduzir consumo.
- Tela inicial Android prioriza a central de visualização; o modo câmera continua nativo, com status e configuração mais concisos.

## Latência e custo

A sinalização continua por consultas autenticadas. No protocolo atual, a câmera ociosa consulta a cada 4 s (antes 6 s); enquanto a negociação inicial está pendente, clientes atualizados podem consultar a cada 1 s durante até 12 s por tentativa, retornando aos intervalos normais em seguida. No Android, a fase rápida termina ao aplicar a resposta SDP; no navegador, ao conectar ou expirar a janela. Após erro de comunicação, o intervalo volta a 6 s ou mais. A descoberta de retorno de câmeras offline na grade permanece em até aproximadamente 15 s, mais rede e negociação. A abertura de Controles libera todas as prévias localmente, mas espera somente a liberação da câmera escolhida antes de solicitar a nova sessão. O modo rápido não elimina latência ICE, codificação, rede ou necessidade de TURN.

Uma câmera permanentemente ociosa passa de aproximadamente 14.400 para 21.600 consultas/dia (+7.200, sem contar latência). A fase de negociação gera consultas extras temporárias. Acompanhe as cotas do Worker e Durable Objects; não há garantia de custo zero. Uma futura migração para sinalização por eventos/WebSockets pode reduzir as consultas ociosas.

## Segurança

Não foram alteradas as regras de Firebase, pareamento, permissões, tokens, validação DTLS-SRTP, revogação nem a janela de autorização de 15 s. O foco reutiliza sessões que já passaram pelas verificações existentes; não libera uma câmera por meio do ID. O backend não recebe mídia. A sinalização ainda depende de confiança no servidor e não é uma garantia absoluta contra comprometimento dos dispositivos ou servidor. Não foram implementados TURN novo, gravação em nuvem ou autenticação adicional.

## Validação

- `npm test`: 34 testes aprovados (incluindo intervalo ocioso, autenticação e revogação).
- Chromium com API e faixas de mídia simuladas: 5 resoluções, quatro negociações, troca de foco sem novo join, preferências, pausa, revogação, visualização individual, áudio/lease, login e modo Android simulado, gestos e compartilhamento web.
- Inspeção visual de capturas de tela desktop e mobile. A negociação simulada não comprova reprodução de vídeo via ICE, latência real, captura física de áudio ou compilação Android. Não executei deploy, Firebase real ou GitHub Actions.

Teste primeiro na mesma rede Wi-Fi, depois em redes diferentes. Compare o tempo entre tocar em Controles e aparecer o primeiro quadro, e a alternância entre prévias já conectadas. Teste também o retorno após encerrar/reabrir a câmera e a revogação durante o foco. Se a espera continuar grande, informe se fica em Conectando, Negociando ou Reconectando, a rede utilizada e o modelo do celular (sem enviar chaves ou tokens).
