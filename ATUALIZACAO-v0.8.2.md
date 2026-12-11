# Sentinel v0.8.2 — Vigia Plus (beta)

Atualização incremental para a v0.8.1. Preserve a pasta do projeto, `.git`, `wrangler.jsonc`, secrets e vínculos. Não é necessário recriar o Worker, Firebase ou banco.

## 1. Aplicar a atualização

Extraia o ZIP na raiz do Sentinel, substituindo os arquivos indicados. No PowerShell:

```powershell
npm install
npm test
```

## 2. Habilitar Web Push (uma única vez)

Os dois secrets abaixo são novos. O Vigia e a visualização continuam funcionando se não forem configurados; o botão push explicará que a configuração está ausente.

**Se você nunca criou as chaves VAPID para o Sentinel:**

```powershell
node scripts/generate-vapid.mjs | npx wrangler secret put VAPID_PRIVATE_JWK
npx wrangler secret put VAPID_SUBJECT
```

Na segunda chamada, informe `mailto:` seguido de um e-mail real de contato do administrador. Exemplo ilustrativo: `mailto:contato@exemplo.com`.

A primeira chamada gera uma chave privada EC P-256 e envia diretamente ao secret do Worker. Não copie a chave para GitHub, não envie em chat e não gere novamente a cada deploy. Trocar a chave invalida inscrições anteriores. Caso já tenha criado o secret, mantenha-o e configure apenas o que faltar. Confirme os nomes com `npx wrangler secret list` (não mostra o conteúdo). As chaves não são Firebase API keys. Não é necessário habilitar FCM nem criar outro projeto.

```powershell
npm run deploy
```

O predeploy prepara o modelo MediaPipe existente. Confirme `0.8.2 · Vigia Plus` no site; feche e reabra a PWA/APK espectador para atualizar o shell.

## 3. Atualizar Android

```powershell
git add .
git commit -m "Sentinel v0.8.2 - Vigia Plus"
git push origin main
```

No GitHub Actions, baixe `Sentinel-Camera-v0.8.2-APK` após uma compilação bem-sucedida. Preserve a instalação anterior se a assinatura permitir. O APK câmera precisa ser atualizado para o novo indicador de atividade e pouca luz. O espectador APK usa a nova interface web após o deploy, mas ainda não recebe Web Push em WebView.

## 4. Configurar e testar

1. Na câmera web ou Android atualizado, marque Permitir modo Vigia e ative a câmera. Use em ambiente autorizado; no navegador mantenha a página aberta e visível.
2. No celular monitor, abra Sentinel pelo Chrome (ou PWA) e entre na conta proprietária.
3. Acesse Vigia na navegação. Selecione a câmera, quantidade esperada e, opcionalmente, Atividade intensa. Arme o Vigia e aguarde uma amostra recente.
4. Em Alertas no celular, toque Ativar / renovar push, conceda a permissão e toque Testar. Verifique se a notificação realmente chega. O aviso de aceite significa apenas que o provedor aceitou o envio, não que o dispositivo o recebeu.
5. Deixe o monitor fora do site, mantendo a câmera ativa. Teste com um adulto entrando no ambiente, sem criar uma situação de risco. Observe o histórico e o push. Para o sinal experimental, teste movimentos controlados de dois adultos. Não use crianças para encenar brigas.
6. Teste em pouca luz, com pessoas afastadas, sobrepostas e movimento normal. Compare visualmente a contagem. Desarme e confira o retorno ao estado econômico.

No iPhone, o Web Push exige um PWA compatível adicionado à tela inicial. Android WebView não recebe push nesta versão; use Chrome/PWA no celular espectador. Não há assinatura ou conta adicional necessária para Web Push; aplica-se a cota do Worker. Suporte pode variar por navegador e sistema.

A inscrição está vinculada à sessão Sentinel (até 12 horas). Renove após novo login. Saída/expiração da sessão impede novos envios. Entrega é melhor esforço, com TTL de 120 s; não é um sistema de emergência. Alertas são genéricos para evitar expor imagens, nomes ou números na tela bloqueada. O backend mantém histórico de até 30 eventos por câmera. Sem reenvio automático se o provedor falhar.

## 5. Escopo e limitações do detector

- Mesmo EfficientDet-Lite0; amostra com lado máximo 416 px em vez de 320, sem garantia de aumento de precisão (o modelo possui sua própria resolução de entrada). Web descarta caixas de pessoas quase coincidentes. O Android mantém a contagem do detector nativo.
- Duas amostras consecutivas acima do esperado; duas leituras normais para rearmar a regra de presença. Limite de 1 evento por tipo/câmera/minuto. Histórico não comprova identidade nem agressão.
- Novo sinal opcional de atividade: compara uma grade local de luminosidade de 32×24 entre amostras, exige pelo menos duas pessoas detectadas e mudança moderada/intensa em parte da cena. Ignora parte das mudanças globais de luz; exige duas amostras positivas para alertar. Intervalo aproximado de 4 s, pode perder eventos rápidos. Brincadeiras, dança, movimento da câmera e luz podem causar erros. NÃO é um classificador treinado para detectar brigas.
- Pouca luz gera estado de visibilidade insuficiente, não zero pessoas. Isso não detecta todas as formas de obstrução, desfoque ou oclusão.
- Nenhuma foto, biometria, quadro ou áudio é enviado ao detector externo. Apenas contagem, estado e flag booleana opcionais ao backend. WebRTC e autorização existentes mantidos; nenhum acesso novo é concedido ao serviço push.
- Vigia desarmado: detector desligado. Armado: sensor e análise ativos; haverá consumo adicional, não medido em aparelho real. A nova análise usa poucas amostras de brilho, mas a resolução maior pode elevar processamento.
- Não reconhece pessoas específicas, nem substituições com a mesma contagem, nem garante detecção de agressões. Não substitui supervisão responsável de crianças. Não promete envio/recepção instantânea de alertas.

## 6. Verificações realizadas

47 testes Node aprovados (incluindo validação de assinatura ES256, payload vazio, autenticação e isolamento de inscrições push, bloqueio de destinos externos, alertas e contagem). 6 verificações Java do cálculo de atividade aprovadas. Testes Chromium com API/mídia simuladas: login, pareamento, permissão, zoom, central, Vigia, captura web, fechamento de notificações, histórico, acesso direto à câmera, 360×800, 390×844, 768×1024, 1280×800, 1920×1080. Não foi compilado um APK aqui; não há validação real de precisão, consumo, transmissão, Firebase, Worker ou entrega de push. Teste antes de usar como recurso de segurança.

Não altera o esquema de banco nem o endereço do Worker. Novos campos são compatíveis com registros antigos; versões antigas de câmera não reportam o novo indicador. WebSockets, detecção por pose/modelo temporal de agressão e push Android nativo permanecem pendentes.
