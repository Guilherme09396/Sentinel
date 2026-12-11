# Sentinel 0.8.1 — Vigia Web (beta)

Pacote incremental acumulado: pode ser aplicado sobre 0.7.3 a 0.8.0, preservando `.git`, `wrangler.jsonc`, dados, secrets, credenciais Firebase e o endereço do Worker. Inclui o código Android 0.8.0 e todas as alterações do pacote 0.8.0. Nenhuma mudança nativa adicional nesta versão.

## Publicação

1. Extraia o ZIP na raiz do projeto existente (onde está package.json), substituindo arquivos.
2. Execute `npm install`, `npm test`, `npm run deploy`. É necessário Node.js 22 ou superior recomendado. O predeploy executa `npm run prepare:vigia`, copiando o pacote fixado `@mediapipe/tasks-vision@0.10.21` e baixando EfficientDet-Lite0 float32 versão 1 do repositório oficial Google para `public/vigia-assets/`. Os assets são gerados localmente e não precisam ser enviados ao GitHub. `npm run dev:cloud` também prepara os assets.
3. Se a preparação falhar, não publique sem o modelo: verifique acesso ao npm e ao storage.googleapis.com, depois repita. O script valida tamanho e assinatura TFL3 do modelo, não realiza auditoria criptográfica do modelo. O projeto não usa CDN externa em runtime; JS, WASM e modelo são servidos no mesmo domínio do Worker. O CSP permite WebAssembly sem liberar JavaScript unsafe-eval ou domínios externos.
4. Atualize o site. Faça commit e push normalmente (`git add .`, `git commit -m "Sentinel v0.8.1 - Vigia Web"`, `git push origin main`). Se ainda não compilou/instalou o Android 0.8.0, use o workflow existente e baixe Sentinel-Camera-v0.8.0-APK. O APK não muda nesta etapa; o painel do espectador é web.

## Usar a câmera web

- Entre na conta no aparelho que será câmera. Selecione Câmera web, marque **Permitir modo Vigia nesta câmera**, escolha qualidade e áudio (opcional), ative a câmera. Mantenha o navegador visível e a tela ligada.
- Em outro aparelho, abra a Central com a conta proprietária, selecione a câmera, escolha a quantidade esperada e clique Ativar Vigia. Aguarde o estado Análise local ativa. O download inicial pode levar tempo.
- A câmera envia somente estado e contagem estimada, aproximadamente a cada quatro segundos após o processamento. O servidor exige duas amostras acima do limite e aplica intervalo entre alertas. Alertas ficam no histórico e no painel aberto; não há push.
- Para desarmar, use o painel; para revogar a autorização local, encerre a câmera e inicie novamente sem marcar a opção. Se ocultar/fechar a página, o comportamento existente encerra a câmera web e o vínculo é mantido. Se a conexão cair, a análise para quando a autorização deixa de ser válida; relatórios antigos deixam de ser considerados recentes.

## Energia, segurança e limitações

A análise usa quadros locais de até 320 px no maior lado, em intervalos de quatro segundos, sem gravar nem enviar imagens. Em erro, o intervalo é ampliado. O detector é carregado somente quando armado e liberado no desarme. Sem espectadores, apenas a faixa de vídeo é habilitada no Vigia; o áudio permanece desabilitado. Ao desarmar, voltam as regras de repouso anteriores. O processamento é síncrono no navegador nesta versão, pode provocar pequenas pausas em aparelhos lentos e o consumo real não foi medido. Em navegador, desabilitar a faixa não garante que o sensor físico seja desligado. Em Android nativo, a versão 0.8.0 mantém o serviço em primeiro plano.

Não identifica pessoas, não reconhece rostos nem detecta com segurança substituições de pessoas com mesma contagem. Não substitui supervisão de crianças. Em especial, ausência de alerta não demonstra segurança. O detector pode falhar por iluminação, oclusão ou posição. O navegador pode suspender o processamento; estado de erro/espera não equivale a zero pessoas.

## Validação

42 testes Node passaram, incluindo 4 novos (permissões web e ciclo do detector simulado). Testes de interface Vigia em 5 resoluções, regressões web/Android espectador e teste de integração câmera web com detector simulado passaram. A navegação real no Chromium foi bloqueada pela política do ambiente, então o teste de interface foi realizado com carregamento simulado do módulo. O ambiente não resolve o registro npm; não foi possível baixar o pacote/modelo, executar inferência real, validar WebAssembly/CSP no Worker publicado nem compilar o APK Android. Faça teste real antes de confiar nos alertas.
