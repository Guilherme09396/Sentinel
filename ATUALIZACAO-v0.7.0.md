# Sentinel v0.7.0 — Unified Experience

Pacote incremental para aplicar **sobre a v0.6.2 Vision**. Não substitui `wrangler.jsonc`, os secrets Firebase, `SENTINEL_SERVER_ORIGIN`, nem os dados do Worker. Não exclua o Worker, não altere o domínio e não limpe os dados do APK.

## Publicação (Windows / PowerShell)

1. Faça uma cópia da pasta atual. Extraia este ZIP na raiz do projeto e confirme a substituição de arquivos. Preserve `.git` e as configurações pessoais.
2. Execute `npm test` e, se passar, `npm run deploy`. Confira a versão `0.7.0 · Unified` no site e em `/api/health`.
3. Execute `git add .`, `git commit -m "Sentinel v0.7.0 - Unified Experience"` e `git push origin main`. Verifique antes do commit que nenhum arquivo privado está incluído.
4. Abra https://github.com/Guilherme09396/sentiel/actions e confirme que o workflow Sentinel Android APK terminou com sucesso. Baixe `Sentinel-Camera-v0.7.0-APK` em Artifacts, extraia e instale o `.apk`. O nome do artefato permanece Sentinel-Camera para compatibilidade com o fluxo de CI; o aplicativo se chama Sentinel. A URL é embutida a partir da variável já cadastrada `SENTINEL_SERVER_ORIGIN`.
5. Atualize sem desinstalar. O identificador `br.sentinel.camera` e o armazenamento de vínculos Android não mudaram. **A assinatura debug do GitHub pode variar entre builds.** Se o Android recusar a atualização, não desinstale antes de confirmar que pode revogar o vínculo antigo pelo painel e parear novamente. Para distribuição regular, configure uma chave de assinatura estável e protegida. O pacote não inclui chave de assinatura.

## Como usar

- **Espectador:** abra o APK, selecione Usar como espectador e faça login com a conta Firebase existente. As câmeras associadas à conta aparecem automaticamente. O painel é uma WebView restrita ao Worker configurado, não um navegador externo. A sessão continua até expirar (12 horas) ou até logout. O login feito no Chrome é separado do login dentro do APK.
- **Câmera:** escolha Usar como câmera. Se já vinculada, inicie normalmente. Caso contrário, escolha Minhas câmeras / gerar código, faça login no painel, gere um código de oito caracteres e volte ao modo câmera para colá-lo. O serviço nativo continua responsável pela captura e pela notificação permanente. Encerrar captura preserva o vínculo; remover dispositivo revoga o vínculo.
- **Compartilhar:** na central de câmeras, abra Acessos, conceda acesso por e-mail a uma conta já cadastrada e verificada. Na captura web, o mesmo gerenciamento está disponível na própria tela de transmissão, sem precisar parar a câmera. Até três espectadores simultâneos por câmera. O APK não concede acesso de forma anônima.
- **Zoom:** pinça, toque duplo, arrastar e controles de 1×–4×. O zoom é digital e local. Expansão automática da imagem horizontal ocupa a área da WebView; o botão Tela cheia solicita também o modo fullscreen nativo. O botão Sair retorna ao painel.
- **Privacidade:** o APK bloqueia capturas de tela do sistema na medida suportada pelo Android. Não injeta uma ponte JavaScript nativa, não aceita navegação externa na WebView, recusa permissões de mídia da WebView (captura ocorre apenas no serviço nativo), bloqueia acesso a arquivos locais, conteúdo misto e certificados inválidos. O site continua oferecendo download local de fotos e gravações manuais; exportação de mídia no modo espectador do APK ainda não está implementada. A mídia WebRTC não é gravada no servidor. Isso não elimina todos os riscos, especialmente de um dispositivo comprometido ou de um espectador autorizado usando outro aparelho para gravar a tela.
- **Ao sair:** o APK solicita o encerramento da sessão de visualização quando sai da tela ou vai para segundo plano. Se houver falha de rede ou fechamento abrupto, o servidor expira a sessão do espectador após aproximadamente 30 segundos sem sinal. O serviço de captura nativo permanece separado e deve ser interrompido com Encerrar câmera ou pela notificação. O fechamento da tarefa também encerra o serviço, como na v0.6.2.

## Validação realizada

- `npm test`: 30 testes aprovados com armazenamento/API Firebase simulados, incluindo permissões, pareamento, expiração, três espectadores e compartilhamento durante captura.
- `python test/layout_test.py`: cinco resoluções (360×800, 390×844, 768×1024, 1280×800, 1920×1080), com API e dimensões de vídeo simuladas.
- `python test/unified_ui_test.py`: modo Android simulado por user-agent, pinça e toque duplo, encerramento do espectador, captura web com mídia de canvas simulada e concessão/revogação de acesso sem sair da captura.
- Teste Java puro: 19 casos de origem HTTPS (TrustedOrigin) e matemática de orientação (FrameOrientation).
- Não foi possível compilar Android neste ambiente: SDK/Gradle ausentes. A compilação GitHub, o funcionamento da WebView Android, a reprodução WebRTC real, os sensores, o serviço com tela apagada e o deploy no Worker devem ser validados em aparelhos reais. Atualize Android System WebView se necessário.

## Roteiro de aceitação prioritário

1. Site e APK na versão v0.7.0; login na central do APK.
2. Verificar que os dispositivos vinculados antes da atualização aparecem.
3. Ativar a câmera já vinculada; abrir outro Android no modo espectador, visualizar vídeo, testar zoom por pinça e rotação horizontal.
4. Encerrar a câmera, confirmar indisponibilidade, reativar e observar reconexão sem novo código.
5. Adicionar outro espectador por e-mail e verificar que uma conta não autorizada não vê a câmera; revogar e verificar encerramento do acesso correspondente.
6. Sair do modo espectador e confirmar liberação de vaga; testar 3 espectadores simultâneos, inicialmente em 480p.
7. Testar a captura via navegador e conceder acesso na própria tela. Testar fotos e gravação no navegador.
8. Bloquear a tela do Android câmera, testar rede móvel e Wi-Fi, temperatura e consumo. Se a transmissão falhar entre redes, avaliar configuração TURN e seus custos.

## Escopo futuro

Picture-in-Picture, biometria, notificações de eventos, controles remotos de lanterna/lente, áudio bidirecional, exportação nativa de mídia, assinatura estável de distribuição e auditoria de segurança independente não estão incluídos nesta versão.
