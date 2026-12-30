# Status do projeto

## Estado atual

- Versão no código: `0.8.2` (`versionCode` 24); última release publicada: `v0.8.1`.
- A release `v0.7.0` está assinada e verificada pelo workflow do GitHub Actions; os dois assets do atualizador foram conferidos e o SHA-256 publicado corresponde ao APK baixado.
- O Manga Tracker é um app Android local-first com interface Jetpack Compose, persistência Room, preferências locais e buscas adiáveis por WorkManager.
- Compartilhar texto com link HTTP(S) abre o cadastro de mangá e preenche o campo após validação; a confirmação de cadastro continua manual.
- A biblioteca oferece busca por título sem diferenciar acentos/maiúsculas, preserva filtros, e permite ordenar por atualização, quantidade não lida ou nome; a ordenação fica no DataStore.
- Nos detalhes, “Marcar este e anteriores como lidos” atualiza em uma operação transacional, registra o histórico e oferece desfazer.
- Nos detalhes, “Continuar lendo” abre o capítulo não lido mais antigo pela ordem exibida; abrir mantém o estado de leitura inalterado.
- As buscas automáticas podem exigir rede não tarifada. Horários silenciosos adiam notificações de capítulos e alertas de site, entregues por trabalho persistente após o período sem exigir outra busca.
- Cadastro e acompanhamento de mangás, histórico de leitura, backup JSON manual e automático semanal em pasta escolhida, notificações de capítulos e atualização do app estão implementados. O backup automático mantém os três arquivos mais recentes e mostra a data do último sucesso ou o aviso de falha.
- A tela Saúde dos sites lista mangás com problemas de monitoramento, a última busca bem-sucedida e uma causa compreensível; oferece nova tentativa e configuração do site.
- Status e Favorito podem ser alterados em lote; o resumo de leitura/status/favoritos/ordenação abre um único painel de filtros.
- Status Pausado/Concluído não desativa buscas. O interruptor de monitoramento é a única opção que controla buscas; títulos antigos incompatíveis foram reativados uma única vez.
- A tela Novidades agrupa capítulos de buscas bem-sucedidas por dia e mangá; cadastro, importação e correções não entram no feed. Permite abrir, marcar individualmente ou em lote e desfazer.
- Rótulos de capítulos são limpos na descoberta e importação; Room migra de 5 para 6 sem apagar dados, preserva leitura/histórico e corrige números legados do Demonic Evolution pela URL.
- Validação da versão `0.7.0`: passaram localmente os testes unitários dos módulos, compilação dos testes instrumentados, `:app:lintDebug` e `:app:assembleDebug`; o workflow de release passou testes, lint, `:app:assembleRelease` assinado e verificação de tag/versão/assinatura. O checksum do APK baixado corresponde ao asset publicado.
- A biblioteca, os detalhes e as Configurações receberam refinamentos visuais em Compose, incluindo indicadores de leitura, menu de capa, lista agrupada, paleta do ícone e rótulos localizados, mantendo os fluxos existentes.
- A tela de detalhes estima o dia habitual de lançamento com base em pelo menos quatro dias distintos e padrão consistente; a migração recupera o histórico confirmado por buscas bem-sucedidas, sem incluir cadastro ou correções. A elegibilidade é preservada no backup v4 e em backups legados é reconstruída somente quando há evidência local.
- A biblioteca abre um calendário semanal com o dia atual destacado, mangás previstos no dia correspondente, lançamentos observados e uma seção sem previsão; mangás concluídos são omitidos e os itens abrem os detalhes.
- Os detalhes permitem nota opcional de 1 a 5 estrelas, removível e acessível; a biblioteca exibe a nota na capa, filtra títulos sem nota e ordena por nota. A nota é persistida em Room pela migração 7→8 e no backup v5, mantendo backups anteriores importáveis.
- Para a versão local `0.8.0`, passaram a suíte unitária dos módulos, `:app:lintDebug` e `:app:assembleDebug`; a conferência em aparelho/emulador continua pendente.
- Busca da biblioteca: o campo abre e fecha pela lupa/X/back, sempre com X visível enquanto aberto; o X limpa texto ou fecha o campo vazio e esconde o teclado. As cinco ações de seleção ficam visíveis em largura uniforme com ícone acima do texto. Testes de UI foram adicionados e compilados; não foi possível executá-los sem `adb`/dispositivo.
- A release `v0.8.1` foi publicada com APK assinado e os dois assets do atualizador; o checksum baixado corresponde ao SHA-256 do APK.
- Os controles de Status de leitura e Nota nos detalhes foram alinhados conforme a interface solicitada: Status à direita e Nota/estrelas centralizados.
- A descoberta combina parsing estático, configuração manual e adaptadores específicos para os sites descritos em [SUPPORTED_SITES.md](./SUPPORTED_SITES.md). A compatibilidade ao vivo não é garantida; falhas ou janelas incompletas preservam os dados locais.
- Domínios desconhecidos podem sugerir modelos para HTML estático genérico, metadados estruturados, WordPress, feeds RSS/Atom e páginas de série HiveToons hidratadas. O usuário precisa revisar e confirmar um candidato validado antes do salvamento; ausência, empate ou falha não altera dados rastreados.
- Listas de capítulos com estrutura Madara ou MangaThemesia são reconhecidas pelo HTML e validadas por fixtures offline rehostadas; nenhuma compatibilidade real desses temas foi verificada.
- A descoberta genérica aceita links numéricos da série em qualquer ordem, ordena a janela mais recente primeiro e rejeita números repetidos ou vínculos ambíguos.
- Quando o HTML não contém uma lista de capítulos, a tela de descoberta pode tentar renderizá-lo em um WebView isolado em primeiro plano. Conteúdo renderizado pode ser pré-visualizado/configurado, mas o cadastro não ativa monitoramento automático porque o WorkManager não executa JavaScript.
- A configuração manual começa pela seleção de um capítulo com toque; a lista sugerida é mostrada para revisão e só é salva após teste e confirmação. CSS/regex continuam disponíveis como configuração avançada.
- Em falhas de descoberta, “Copiar diagnóstico” copia a origem do site e o motivo, omitindo caminho, query, fragmento, credenciais e dados identificáveis comuns.
- As buscas automáticas respeitam o intervalo salvo, limites de repetição e decisões do Android; WorkManager não garante execução em horário exato. Falhas de rede e parsing não limpam capítulos.
- O CI e o workflow de release executam também `:core:domain:test`, que cobre as regras de acompanhamento.
- A biblioteca pode filtrar por status (Lendo, Planejo ler, Pausado e Concluído) ou Favoritos. Alterar status/favorito não muda as buscas; apenas o controle de monitoramento as liga ou desliga.
- Status e favoritos são persistidos em Room por migração não destrutiva 4→5 e incluídos no backup JSON v3; backups v1/v2 recebem valores padrão ao importar.
- Capítulos abertos nos detalhes e em Novidades usam Custom Tabs; a ação de capítulo nos detalhes permite escolher um navegador externo pelo seletor do Android. Ao voltar da abertura nos detalhes, o app oferece marcar como lido sem alterar a leitura automaticamente.
- Ao cadastrar um título parecido com um já salvo, a tela pede escolha entre trocar a fonte existente, adicionar separadamente ou cancelar; o app não altera a biblioteca antes da confirmação.
- Widget da tela inicial exibe até quatro mangás com capítulos não lidos, abre os detalhes ao toque e acompanha mudanças da biblioteca local.

## Validação desta sequência

- Para a versão local `0.4.0`, passaram: `.\gradlew.bat --no-daemon --max-workers=1 :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest`. Testes de modelos rehostados, confirmação explícita, rejeição de estrutura parecida e feed redirecionado para outro domínio incluídos.
- Para os parsers Madara e MangaThemesia, passou: `.\gradlew.bat --no-daemon --max-workers=1 :parsers:site-adapters:test`, com fixtures offline.
- Para ordenação genérica, passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:parser-engine:test`, incluindo lista em ordem arbitrária e duplicatas rejeitadas.
- WebView isolado: passaram `.\gradlew.bat --no-daemon :core:data:testDebugUnitTest --tests com.sanzenkai.mangatracker.core.data.network.SameOriginWebResourceFetcherTest :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.discovery.IsolatedWebViewNetworkPolicyTest --tests com.sanzenkai.mangatracker.ui.discovery.SiteDiscoveryViewModelTest`, além de `.\gradlew.bat --no-daemon :app:lintDebug :app:assembleDebug`.
- Renderização em WebView ainda não foi exercitada em aparelho/emulador nem contra sites reais; as verificações de rede e descoberta usam testes unitários/servidor local.
- Configuração guiada por toque: passou `.\gradlew.bat --no-daemon --max-workers=1 :core:parser-engine:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`; a interação WebView ainda precisa ser conferida em aparelho/emulador.
- Validação final local: passou `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Release `v0.4.0`: o workflow `Android Release` passou testes, lint, `:app:assembleRelease`, conferência de tag/versão/assinatura, geração dos dois assets e publicação. O SHA-256 do APK baixado foi comparado com o asset `.sha256` e correspondeu.
- Passou na versão local `0.3.7`: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados em aparelho/emulador.
- Tela Saúde dos sites: passaram testes do ViewModel e da consulta/projeção Room.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugAndroidTestKotlin` (compilação dos testes instrumentados; não executados em dispositivo).
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Refinamento visual: passaram `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin` e `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Os testes instrumentados Compose foram compilados, mas não executados: `adb devices -l` não listou dispositivo conectado.
- Compartilhamento: passou `.\gradlew.bat :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.sharing.SharedMangaUrlExtractorTest`.
- Busca/ordenação: passaram `.\gradlew.bat :app:testDebugUnitTest` e `.\gradlew.bat :core:data:testDebugUnitTest --tests com.sanzenkai.mangatracker.core.data.preferences.DataStoreLibraryPreferencesRepositoryTest --rerun-tasks`.
- Leitura em lote/desfazer: passou `.\gradlew.bat --no-daemon --max-workers=1 :core:data:testDebugUnitTest :app:testDebugUnitTest`.
- Continuar lendo: passou `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.details.ContinueReadingTest`.
- Wi-Fi não tarifado e horário silencioso: passaram `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest`, incluindo testes de adiamento e entrega de notificações de capítulos e alertas de site.
- Backup automático: passaram os testes direcionados de persistência DataStore, retenção de três arquivos, agendamento semanal e estado de Configurações.
- Conferência manual em dispositivo/emulador ainda pendente, inclusive as ações de configurar site e tentar novamente.
- Para status/favoritos: passaram `.\gradlew.bat --no-daemon :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest`; a migração legada, filtros combinados e compatibilidade de backup v2 foram exercitados. O fluxo visual ainda precisa ser conferido no celular.
- Para Custom Tabs e retorno à leitura: passaram `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug`. O teste instrumentado de retorno foi compilado, não executado.
- Para a versão `0.6.0`, passaram o CI e o workflow `Android Release`, incluindo testes, lint, `:app:assembleRelease`, verificação da assinatura/versão e publicação dos assets. O APK baixado corresponde ao SHA-256 publicado. Também passou localmente: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`. `adb devices -l` não listou dispositivo conectado; o widget e a navegação de toque ainda precisam de conferência no celular.
- Histórico de versões, alterações e releases: [CHANGELOG.md](./CHANGELOG.md).
