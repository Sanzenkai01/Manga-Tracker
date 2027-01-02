# Changelog

Project changes are recorded here. Entries describe repository changes, not planned or unverified app behavior.

## 0.14.4 — publicada — 2027-01-02

### Fotos dos mangás privados do Mundo Hentai

- Corrigido o parser da página inicial para escolher o link do lançamento em vez do primeiro link de categoria/paródia.
- Capas lazy-loaded são reconhecidas por `src`, `data-src`, `data-lazy-src` e `data-original`.
- Mangás privados associados ao domínio usam a prévia do lançamento correspondente como fallback visual.
- Passou: testes, lint e `:app:assembleRelease` assinado no workflow `Android Release`; a release completa `v0.14.4` foi publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`.
- A assinatura v2 do APK baixado foi verificada e o SHA-256 corresponde ao asset: `2b36576d13ffc00f4830ffcd4a096765ac4b4257b41b621d80c292f1c4637a88`.

## 0.14.3 - não publicada - 2027-01-02

### Ação de leitura em lançamentos privados

- Os lançamentos da área privada substituem o botão “Silenciar lançamento” por “Ler Manga”, que abre o mesmo link do capítulo.
- “Silenciar obra” permanece sem alteração nesta versão.

## 0.14.2 - publicada - 2027-01-02

### Persistência da grade na área privada

- A preferência de lista ou grade da área privada agora usa uma chave separada no DataStore e permanece após fechar e reabrir o aplicativo.
- A biblioteca normal continua mantendo sua própria preferência de apresentação.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: `adb` não está disponível neste ambiente.
- O workflow `Android Release` passou testes, lint, build release assinado e verificações. Publicou `Manga Tracker v0.14.2` como release completa com `manga-tracker.apk` e `manga-tracker.apk.sha256`.
- A assinatura v2 do APK baixado foi verificada e o SHA-256 correspondeu ao asset: `79081770d5418e1395bbae01855d0df02e7fef4bf81c2400ed1afff16a5837c2`.

## 0.14.1 — publicada — 2027-01-02

### Ícones e destaque nas ações

- “Pausar/Retomar buscas”, “Silenciar/Exibir obra” e “Remover site” agora seguem o estilo contornado do botão “Buscar agora”, com ícones; remover site usa a cor de erro.
- O menu da biblioteca agora mostra ícones em “Novidades” e “Abrir configurações de notificações”.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: `adb` não está disponível neste ambiente.
- O workflow `Android Release` passou testes, lint, build release assinado e verificações de tag, versão e assinatura; publicou a release completa `v0.14.1` com `manga-tracker.apk` e `manga-tracker.apk.sha256`.
- A assinatura do APK baixado e o SHA-256 do asset foram verificados; hash: `0a62fbd9debd9da1fc55016d9c55a1907ca751ad77556ebc1ac72449c03d899d`.
- `:app:assembleRelease` local não empacotou por falta das credenciais locais de assinatura; a release assinada foi gerada e verificada pelo workflow.

## 0.14.0 — publicada — 2027-01-02

### Previews individuais para lançamentos de sites privados

- Imagens de cada item do feed/home page agora são associadas ao respectivo lançamento por URL; a imagem do canal continua sendo a capa do site.
- Itens já salvos são reprocessados para preencher previews ausentes sem alterar leitura ou silenciamento. A migration Room 11→12 apenas adiciona uma coluna nullable; backups antigos continuam importáveis.
- Os controles de busca, pausa, silenciamento e remoção usam linhas com largura distribuída para evitar sobreposição.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: `adb` não está disponível neste ambiente.
- `:app:assembleRelease` local não pôde empacotar sem as credenciais locais de assinatura. O workflow `Android Release` passou testes, lint, build assinado e verificações; publicou `Manga Tracker v0.14.0` com `manga-tracker.apk` e `manga-tracker.apk.sha256`.
- A assinatura do APK publicado e o SHA-256 do asset baixado foram verificados; hash: `1613a7173078aecdf1e80025530f18580bddcac9a6ccf66874dc02fc570cc12a`.

## 0.13.0 — publicada — 2027-01-02

### Capas e grade na área privada

- Sites, mangás e capítulos privados podem ser exibidos em lista ou grade adaptável, com capas.
- Capítulos usam a capa já salva da fonte ou, se ausente, de um mangá privado associado ao domínio; nenhuma requisição ou persistência de imagem foi adicionada.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose foram compilados, mas não executados: `adb devices -l` não listou dispositivo e o executável do emulador Android não está instalado neste ambiente.
- O workflow `Android Release` passou testes, lint, build release assinado e validações de versão/assinatura. A release completa `v0.13.0` foi publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde: `b565f454ea5fe02feb18de50f2bc55fcab9afa5fab759aa8daa933462e5d47ff`.

## 0.12.1 — publicada — 2027-01-02

### Tratamento de bloqueio à verificação automática

- Uma resposta HTTP 307 para a mesma URL com o cookie de desafio vShield agora gera uma falha específica; o cookie não é reenviado nem armazenado.
- Após esse bloqueio, buscas automáticas do mangá ficam em espera por 24 horas. A ação manual “Tentar de novo” continua disponível; capítulos, status, nota e histórico não são substituídos pela falha.
- Detalhes e Saúde dos sites informam “Este site bloqueou a verificação automática” e oferecem “Abrir no navegador”; esse motivo não oferece configuração manual.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: `adb devices -l` não listou dispositivo conectado.
- O workflow `Android Release` passou testes, lint, build release assinado e validações de versão/assinatura. A release completa `v0.12.1` foi publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde: `64a87e043c975e502cf46d15125736b9286c6fce4ba028ae2dda85747f8b3dc1`.

## 0.12.0 — publicada — 2027-01-01

### Área privada com biometria e navegação por site

- Ao abrir a área privada com PIN configurado, o app solicita biometria quando o dispositivo oferece suporte; cancelar ou não ter biometria mantém o acesso pelo PIN.
- O cadeado interno foi removido; voltar e deixar o app em segundo plano continuam bloqueando a área.
- Sites privados agora aparecem em cards com capa e última publicação. Os detalhes agrupam mangás do domínio e mostram capa e último capítulo numerado quando disponível; imagens privadas não são mantidas em cache.
- Mundo Hentai é acompanhado pelo RSS público oficial e pela página inicial pública somente para associar a capa do lançamento mais recente. A migration Room 10→11 reativa sua fonte sem apagar registros.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes instrumentados foram compilados, mas não executados: `adb` não está disponível no ambiente.
- O workflow `Android Release` passou testes, lint, build release assinado e verificações de tag/versão/assinatura. A release completa `v0.12.0` foi publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde: `f7a55a81d74b94c78531e545ed90e011a90bd99297b88828f4c63ebf83c215fd`.

## 0.11.0 — publicada — 2027-01-01

### Acesso à área privada pelo cadastro

- A área privada agora também tem um acesso visível nas ações da biblioteca; o atalho por toque longo foi mantido.
- Ao informar `bakai.org` ou `mundohentaioficial.com`, o cadastro explica o tratamento da fonte e oferece acesso à área privada, sem tentar descobrir a página como um mangá comum.
- Candidatos válidos podem ser salvos como privados. Seus dados permanecem na área privada e não recebem buscas automáticas nem notificações; qualquer busca automática anterior é cancelada.
- Bakai continua limitado ao RSS oficial. Mundo Hentai permanece desativado porque `robots.txt` retornou HTTP 403; nenhum bloqueio é contornado.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes instrumentados foram compilados, mas não executados: `adb` não está disponível no PATH deste ambiente.
- `:app:assembleRelease` local chegou à etapa de empacotamento, mas não pôde assinar o APK sem as variáveis locais; a assinatura da publicação é feita pelo workflow com secrets protegidos.
- O workflow `Android Release` passou testes, lint, build release assinado e verificações de tag, versão e assinatura. Release completa publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde: `a8bb86fcf31cebaefa96ffc5c1263b5a35cddb9a1abbf6c790f4d6337069f867`.

## 0.10.0 — publicada — 2027-01-01

### Área privada e acompanhamento de fontes

- Adicionada área privada acessível por toque longo no título da biblioteca, protegida por PIN, com bloqueio ao sair do app e proteção contra capturas/prévia em apps recentes.
- Mangás privados e seus dados associados ficam fora das consultas da biblioteca normal, Novidades, calendário, histórico, widget e notificações. Capas não são carregadas na área privada.
- Bakai usa somente o RSS oficial e mantém a primeira leitura como linha de base; novas URLs são deduplicadas e não geram notificações.
- Mundo Hentai fica desativado: a consulta a `robots.txt` retornou HTTP 403. Não é consultado; dados já salvos não são apagados.
- Incluídos pausar/remover fonte, silenciar obra ou lançamento e apagar os dados privados após confirmação.
- Backups comuns permanecem sem dados privados. A exportação/importação privada é manual e usa AES-GCM com chave derivada da senha; as migrações Room preservam os registros existentes.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test :app:lintDebug :app:compileDebugAndroidTestKotlin :app:assembleDebug`.
- Os testes instrumentados foram compilados, mas não executados: `adb devices -l` não listou dispositivo conectado.
- `:app:assembleRelease` local não empacotou: o ambiente não tem as variáveis de assinatura. A publicação usa o workflow com secrets protegidos do repositório.
- O workflow `Android Release` passou em testes, lint, build assinado e verificações de tag/versão/APK; a primeira execução foi repetida após HTTP 429 do Maven Central.
- Release completa `v0.10.0` publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde: `9c6bd3caeeda1b206c087cc142e36176f7f095d4bd11f7df9b4e4f4b956e15eb`.

## 0.9.0 — versão local para teste (não publicada) — 2026-12-31

### Nota e favorito nos detalhes

- Favoritos usam coração preenchido/contornado com descrições acessíveis “Favoritar” e “Remover dos favoritos”.
- Nota compacta e centralizada mostra “Sua nota: N de 5” ou “Toque para avaliar”; as estrelas têm alvo de 48dp, destaque âmbar e animação curta respeitando animações desativadas no Android.
- Tocar no valor ou na estrela atualmente selecionada remove a nota; a barra “Desfazer” restaura o valor anterior.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Os testes instrumentados de interação foram compilados, mas não executados: `adb devices -l` não listou dispositivo conectado.
- `:app:assembleRelease` não concluiu o empacotamento porque a assinatura local não está configurada. O APK debug foi gerado para testes; nenhuma release foi publicada.

## 0.8.2 — 2026-12-30

### Detalhes do mangá

- O controle “Status de leitura” foi alinhado à direita no topo da área de detalhes.
- O título “Nota” e as estrelas ficaram centralizados, mantendo a ação de remover a nota.
- Release `v0.8.2` publicada com APK assinado `manga-tracker.apk` e checksum `manga-tracker.apk.sha256`; o checksum baixado corresponde ao APK publicado.

## 0.8.1 — 2026-12-30

### Busca e seleção da biblioteca

- A lupa abre e fecha o campo de busca; o X limpa texto ou fecha quando vazio, e o botão voltar limpa o filtro e fecha o campo.
- As cinco ações da barra de seleção ficam visíveis em largura uniforme, com ícone acima do texto curto.
- A busca da biblioteca recebeu testes instrumentados de abertura, limpeza e fechamento.
- Release `v0.8.1` publicada com APK assinado `manga-tracker.apk` e checksum `manga-tracker.apk.sha256`; o checksum baixado corresponde ao APK publicado.

## 0.8.0 — não publicada

### Previsão de lançamento

- Os detalhes estimam o dia habitual somente com ao menos quatro dias distintos de lançamento e um padrão semanal consistente.
- A estimativa usa a data publicada pelo site ou, na ausência dela, a data da busca que encontrou o capítulo; cadastro, importação antiga e correções ficam de fora.
- A elegibilidade é persistida sem alterar o estado de leitura, exportada no backup v4 e preservada ao importar backups anteriores.
- Passaram os testes completos de domínio, dados e app: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest --rerun-tasks`.
- A migração recupera capítulos históricos encontrados por buscas bem-sucedidas comprovadas pelos registros locais; backups legados usam a mesma evidência sem incluir cadastro ou correções.

### Calendário semanal

- A biblioteca abre um calendário local com os sete dias da semana, destaca o dia atual, sinaliza lançamentos já observados e separa mangás sem previsão.
- Títulos concluídos ficam fora do calendário; tocar em uma capa ou título abre os detalhes.
- A projeção semanal e os critérios de exclusão têm testes determinísticos com datas e fuso controlados.

### Notas

- Os detalhes permitem atribuir uma nota opcional de 1 a 5 estrelas ou removê-la, com rótulos de acessibilidade.
- A biblioteca mostra a nota na capa em grid, permite filtrar títulos sem nota e ordenar por nota.
- Nota, migração Room não destrutiva e formato de backup v5 preservam dados antigos e importações legadas.
- Passaram testes unitários dos módulos, `:app:lintDebug` e `:app:assembleDebug`.

## 0.7.0 — 2026-12-30

### Biblioteca e Novidades

- A seleção múltipla agora permite alterar status e Favorito; a barra de seleção usa ações com ícone e texto.
- O selo da capa mostra “para ler”, com limite visual 99+, mantendo a contagem real na descrição acessível.
- Status Pausado/Concluído não altera buscas; apenas o controle de monitoramento decide se há atualização automática. Itens antigos desligados foram reativados uma única vez.
- Filtros de leitura, status, favoritos e ordenação estão reunidos em um painel inferior.
- A tela Novidades agrupa descobertas recentes por dia e mangá, ordena capítulos numericamente, permite abrir e marcar individualmente ou em lote com desfazer; capítulos do cadastro/importação e correções não aparecem como novidades.
- Rótulos de capítulos são normalizados ao salvar e importar. Migração Room 5→6 limpa os rótulos existentes e corrige capítulos legados do Demonic Evolution pela URL, preservando leitura e histórico.
- Passou localmente: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: `adb` não está disponível no ambiente; falta conferência manual em dispositivo.
- O comando local `:app:assembleRelease` chegou à etapa de empacotamento, mas não tinha as variáveis de assinatura no ambiente. O workflow restaurou os secrets configurados no GitHub e concluiu testes, lint, build release assinado e verificação de versão/assinatura.
- A release completa `v0.7.0` foi publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`; o SHA-256 do APK baixado corresponde ao checksum.

## 0.6.0 — 2026-12-29

### Widget de capítulos não lidos

- Adicionado widget redimensionável da tela inicial que mostra até quatro mangás com capítulos não lidos, ordenados pela atualização mais recente.
- Atualiza ao mudar a biblioteca, a cada 30 minutos ou pela ação de atualizar; tocar em um mangá abre seus detalhes.
- Textos e descrições acessíveis em inglês e pt-BR, com alvos de toque de 48dp e alto contraste.
- Nenhum dado é mantido separadamente: o widget lê o mesmo fluxo local da biblioteca.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- A release `v0.6.0` foi publicada; o workflow verificou assinatura, versão e assets. O SHA-256 do APK baixado corresponde ao arquivo `.sha256`.
- Os testes instrumentados compilaram, mas não foram executados: `adb devices -l` não listou dispositivo conectado.

### Detecção de títulos duplicados

- Ao adicionar um título semelhante a outro na biblioteca, o app pede uma escolha explícita: trocar a fonte do mangá existente, adicionar separadamente ou cancelar.
- A troca reutiliza a prévia validada e não cadastra um segundo registro; adicionar separadamente ignora somente o aviso daquela tentativa.
- A similaridade normaliza acentos, maiúsculas e pontuação, comparando também tokens e sequências de caracteres.
- Passou: `.\gradlew.bat --no-daemon :core:domain:test :app:testDebugUnitTest`.
- O diálogo ainda precisa ser conferido em dispositivo.

### Status e favoritos

- Adicionados os status Lendo, Planejo ler, Pausado e Concluído, além do estado Favorito. A biblioteca filtra por status/favoritos e combina o filtro com busca, ordenação e filtros de leitura.
- Nos detalhes, ao pausar ou concluir um mangá monitorado, o app pergunta se as buscas automáticas também devem parar.
- Room migra de 4 para 5 sem apagar dados; registros existentes recebem status Lendo e favorito desativado.
- Backup JSON v3 exporta status e favorito; backups v1/v2 importam com os mesmos valores padrão.
- Passou: `.\gradlew.bat --no-daemon :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest`.
- Os controles visuais ainda precisam de conferência em dispositivo.

### Leitura em Custom Tabs

- Capítulos abertos nos detalhes e em Novidades usam Custom Tabs. A ação da linha também permite abrir pelo seletor do Android para escolher um navegador externo.
- Ao voltar de um capítulo aberto nos detalhes, o app oferece marcar como lido; abrir não muda o estado automaticamente.
- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug`.
- O teste de retorno foi compilado como teste instrumentado, mas não executado em dispositivo.

## 0.4.0 — 2026-12-29

### Modelos de parsing por domínio

- Domínios desconhecidos podem avaliar modelos reaproveitáveis para HTML estático com janela numérica, metadados estruturados, WordPress, RSS/Atom e páginas de série HiveToons hidratadas.
- Parsers estruturais para temas Madara e MangaThemesia reconhecem suas listas de capítulos sem depender do domínio.
- Quando a página não contém capítulos no HTML estático, a descoberta pode tentar uma prévia em WebView isolado em primeiro plano, com validação de origem, limite de requisições/tamanho e timeout. Resultado dinâmico não ativa buscas automáticas, pois WorkManager continua usando somente parsing estático.
- A configuração manual começa por toque em um link de capítulo; o app sugere e pré-visualiza a lista identificada, exige teste antes de salvar e mantém os editores CSS/regex no modo avançado.
- Falhas de descoberta oferecem “Copiar diagnóstico” em português e inglês; o texto inclui apenas a origem do site e o motivo, eliminando caminho, parâmetros, fragmento, credenciais e padrões comuns de dados pessoais.
- Falhas na renderização permanecem explícitas e não alteram dados da biblioteca; resultado carregado no navegador é analisado e precisa continuar sendo confirmado antes do cadastro.
- Recursos do navegador são obtidos com DNS público pinado, somente GET same-host, sem redirecionamentos/cookies, com limites de tamanho e política CSP; testes direcionados, `:app:lintDebug` e `:app:assembleDebug` passaram.
- A renderização não foi testada em sites reais nem em dispositivo/emulador; as verificações são offline/servidor local.
- A descoberta genérica agrupa links de capítulos repetidos da mesma série, ordena por número mesmo quando a página os mistura e rejeita identificadores duplicados.
- RSS/Atom anunciado e páginas WordPress de capítulo só fazem requisições adicionais ao mesmo domínio; respostas de feeds redirecionadas para outro host não são usadas.
- A descoberta exige título, pelo menos três capítulos numerados, ordenação decrescente sem duplicatas, URLs da mesma série/domínio e presença do capítulo solicitado quando o link indicar um capítulo.
- Candidatos são apresentados para seleção e confirmação; não há escolha automática em caso de múltiplos modelos. A configuração só é salva após confirmação e falhas posteriores deixam o snapshot local sem alteração.
- Os parsers específicos dos domínios atualmente reconhecidos mantêm seu registro e fluxo existentes.
- Passaram os testes direcionados: `.\gradlew.bat --no-daemon --max-workers=1 :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest`.
- Passou após os parsers de tema: `.\gradlew.bat --no-daemon --max-workers=1 :parsers:site-adapters:test`, com fixtures offline rehostadas.
- Passou após a ordenação genérica: `.\gradlew.bat --no-daemon --max-workers=1 :core:parser-engine:test`, incluindo ordem aleatória e números duplicados.
- A interação WebView e a compatibilidade em sites reais não foram validadas em dispositivo/emulador.
- Validação final local passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Interação WebView e sites reais ainda não foram conferidos em dispositivo/emulador.
- Workflow da release `v0.4.0` passou testes, lint, build release assinado e verificação do APK/checksum; release completa publicada com `manga-tracker.apk` e `manga-tracker.apk.sha256`.

## 0.3.7 — 2026-12-29 (local, não publicada)

### Correções de dados e interface

- A busca e a importação de backups antigos corrigem os números e nomes de capítulos do Demonic Evolution a partir de URLs válidas, preservando leitura e histórico sem alertas retroativos.
- Capítulos não lidos usam círculo vazio, capítulos lidos usam círculo marcado; novidades ficam destacadas. A grade descreve o total de não lidos em faixa sobre a capa.
- A alteração de capa fica no menu dos detalhes; Configurações usa lista agrupada e a paleta clara/escura passa a derivar das cores do ícone.
- A biblioteca concentra ações secundárias no menu, com busca na barra superior e ordenação junto aos filtros.
- Horários relativos em português começam com minúscula; o rótulo do capítulo na grade usa “Capítulo” em pt-BR.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados em dispositivo.
- Nenhuma tag ou release foi criada.

## 0.3.6 — 2026-12-29

### Refinamento visual

- Biblioteca com filtros em chips, alternância de layout acessível, Snackbar de atualização e grade adaptativa com contagem de não lidos.
- Detalhes do mangá com cabeçalho compacto, atualização na barra superior e capítulos em linhas menores.
- Configurações reorganizadas em seções com valores atuais para tema/intervalo e status visível das notificações.
- Strings em pt-BR e inglês; fluxos existentes, tema do sistema e suporte a fonte ampliada preservados.
- Validação local passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- O workflow `Android Release` passou em testes, lint, build release assinado e verificação de assinatura/versão; publicou `v0.3.6` com APK e checksum. O checksum também foi conferido contra o APK baixado.

## Funcionalidades não publicadas — 2026-12-29

### Refinamento visual: biblioteca

- Filtros de leitura em chips selecionáveis, alternância de lista/grade por ícone acessível e resumo da atualização em Snackbar temporário.
- Grade adaptativa com três colunas em telas comuns, capas 2:3, contagem de não lidos sobre a capa e capítulo mais recente em rótulo localizado.

### Refinamento visual: detalhes do mangá

- Cabeçalho e verificação compactos; atualização por ícone na barra superior; capítulos em linhas com abertura independente e controle acessível de leitura.
- A ação de marcar o capítulo e os anteriores como lidos permanece disponível no menu da linha.

### Refinamento visual: configurações

- Configurações organizadas em Aparência, Buscas, Notificações, Backup, Sites e Sobre; tema e intervalo mostram o valor atual e abrem diálogos de escolha.
- O estado das notificações fica visível, a configuração de site usa uma linha de lista e versão/atualização ficam ao final. Preferências e ações existentes foram preservadas.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin`.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Os testes Compose instrumentados foram compilados, mas não executados: não havia dispositivo conectado e nenhum emulador estava disponível.

### Compartilhamento de link

- Compartilhar texto com link HTTP(S) abre o cadastro de mangá e preenche o campo após validação; a confirmação de cadastro continua manual.

### Busca e ordenação da biblioteca

- Busca de título ignora acentos e diferenças entre maiúsculas/minúsculas, preservando os filtros de leitura existentes.
- Adicionadas ordenações por atualização mais recente, maior quantidade de capítulos não lidos e nome; a escolha persiste no DataStore.

### Marcar lidos até aqui

- Nos detalhes, a ação marca o capítulo escolhido e os anteriores pela ordem exibida, incluindo extras sem número; cada alteração e seu histórico são salvos em uma transação.
- A mensagem oferece desfazer e reverte somente os capítulos alterados por essa ação.

### Continuar lendo

- Adicionado nos detalhes um botão que abre o capítulo não lido mais antigo pela ordem exibida; a abertura usa o fluxo existente e não altera o status de leitura.

### Wi-Fi não tarifado e horário silencioso

- Preferência para exigir rede não tarifada nas buscas automáticas; buscas manuais continuam disponíveis.
- Horário silencioso adia avisos de capítulos e de problemas nos sites. A entrega pendente é persistida e executada depois do período sem depender de uma nova busca.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest`.

### Backup automático semanal

- Adicionada escolha de pasta pelo seletor de documentos do Android com permissão persistente; o WorkManager agenda o backup semanal sem exigir rede.
- O backup reutiliza o formato JSON existente, mantém os três arquivos automáticos mais recentes e exibe a data do último sucesso ou um aviso de falha nas Configurações.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:data:testDebugUnitTest --tests com.sanzenkai.mangatracker.core.data.preferences.DataStoreLibraryPreferencesRepositoryTest :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.data.backup.AutomaticBackupManagerTest --tests com.sanzenkai.mangatracker.data.backup.WorkManagerAutomaticBackupSchedulerTest --tests com.sanzenkai.mangatracker.ui.settings.SettingsViewModelTest`.

### Saúde dos sites

- Adicionada tela que lista mangás com problema de monitoramento, a data da última busca bem-sucedida e uma explicação localizada, com ações para tentar novamente ou abrir a configuração do site.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:data:testDebugUnitTest --tests com.sanzenkai.mangatracker.core.data.repository.RoomMangaRepositoryTest :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.sitehealth.SiteHealthViewModelTest`.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:compileDebugAndroidTestKotlin`; os testes instrumentados foram compilados, não executados em dispositivo.
- Passou validação completa: `.\gradlew.bat --no-daemon --max-workers=1 :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- A conferência manual das ações na tela ainda requer aparelho ou emulador.

### Verificação

- Passou: `.\gradlew.bat :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.sharing.SharedMangaUrlExtractorTest`.
- Passou: `.\gradlew.bat :app:testDebugUnitTest`.
- Passou: `.\gradlew.bat :core:data:testDebugUnitTest --tests com.sanzenkai.mangatracker.core.data.preferences.DataStoreLibraryPreferencesRepositoryTest --rerun-tasks`.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :core:data:testDebugUnitTest :app:testDebugUnitTest`.
- Passou: `.\gradlew.bat --no-daemon --max-workers=1 :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.details.ContinueReadingTest`.
- O fluxo real de recebimento do `ACTION_SEND` ainda não foi exercitado em dispositivo.

## Manutenção não publicada

### Alterações

- CI e workflow de release incluem `:core:domain:test`.
- Tentativas de checagem têm retenção que preserva os sinais de monitoramento; a exportação limita o histórico e usa JSON compacto, mantendo a compatibilidade de importação.
- Capítulos numerados só geram delta quando superam o maior número salvo; falhas de parsing são contabilizadas e cancelamentos continuam sendo propagados.
- O worker limita retentativas por execução. Fetchers são registrados por domínio; notificações, mapeamento Room e itens da biblioteca foram divididos sem mudança intencional de comportamento.
- Removido do Git o arquivo obsoleto `Manga-Tracker-source.zip`; `mangatrackericon.png` foi mantido.

### Verificação

- Passou: `.\gradlew.bat :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.sharing.SharedMangaUrlExtractorTest`.
- Passou: `.\gradlew.bat :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Passou: `git diff --check`.
- Conferência no dispositivo não executada: `adb` não está disponível neste ambiente.
- Nenhuma versão ou release foi alterada ou publicada.

## 2026-12-22 — Corrigindo rótulos do Demonic Revolution (0.3.5)

### Alterações

- Os capítulos do site `demonicrevolution.com` agora exibem somente o rótulo localizado do número, por exemplo `Capítulo 146`, sem anexar textos de data como `10 months ago`.
- O número continua sendo obtido da URL do capítulo e o texto relativo da página não participa do rótulo persistido.
- Atualizada a versão para `0.3.5` (`versionCode` 14).

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.

## 2026-12-22 — Limitando a troca de capa aos detalhes (0.3.4)

### Alterações

- A ação para escolher uma capa personalizada agora aparece somente na tela de detalhes do mangá; a biblioteca continua exibindo as capas sem o botão de edição.
- Removido da tela/ViewModel da biblioteca o fluxo que não é mais usado.
- Atualizada a versão para `0.3.4` (`versionCode` 13).

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Passou: `git diff --check`.
- Os testes instrumentados de interface foram compilados, mas não executados porque `adb` não está disponível neste ambiente.
- Passou no GitHub Actions: testes, lint, `:app:assembleRelease`, verificação da assinatura e dos metadados do APK e geração do checksum.
- Publicada a release completa `v0.3.4`, com `manga-tracker.apk` e `manga-tracker.apk.sha256`. SHA-256 do APK: `510a107a368937e00f56cc913100a46465aef052ae2c08bd07ea91e95fd9bd51`.
- A assinatura do APK publicado foi comparada localmente com a `v0.3.3` e usa o mesmo certificado.

## 2026-12-22 — Corrigindo capítulos e personalizando capas (0.3.3)

### Alterações

- O parser do Demonic Revolution agora aceita os rótulos concatenados do site e identifica o capítulo enviado no link.
- O Vortex Scans segue links públicos “Next” do próprio mangá até alcançar a janela recente, preenchendo os capítulos intermediários sem inventar endereços.
- A biblioteca e os detalhes permitem escolher uma imagem para a capa. A referência fica salva no dispositivo, a URL da capa original é preservada e não é solicitada permissão ampla de armazenamento. A imagem personalizada não é incluída no backup JSON.
- A migração Room 3 → 4 adiciona a referência local da capa sem remover dados existentes.
- Atualizada a versão para `0.3.3` (`versionCode` 12).

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug`.
- Passou: `git diff --check`.
- O teste instrumentado da ação de editar capa foi compilado, mas não executado: `adb` não está disponível neste ambiente.
- Passou no GitHub Actions: testes, lint, `:app:assembleRelease`, verificação da assinatura e dos metadados do APK e geração do checksum.
- Publicada a release completa `v0.3.3`, com `manga-tracker.apk` e `manga-tracker.apk.sha256`. SHA-256 do APK: `eebec3fec54e6ac2d630022514872923a597c225ad8ae0e5c37805e5d6a67ba3`.
- A assinatura do APK publicado foi comparada localmente com a `v0.3.2` e usa o mesmo certificado.

## 2026-12-22 — Corrigindo cadastro por link direto

### Alterações

- O parser do Vortex preserva o capítulo enviado mesmo quando ele está fora da janela recente, sem perder a ordenação dos capítulos mais novos.
- O cadastro usa a ordem validada da janela para salvar os capítulos mais novos até o capítulo do link, mesmo quando o parser identifica esse link como `currentChapter`.
- O parser do Dark Magician lê a lista real de capítulos em vez dos atalhos de navegação duplicados, recuperando o título da série, o capítulo 154 e a capa original.
- Atualizada a versão para `0.3.2` (`versionCode` 11).

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest`.
- Passou: `:app:lintDebug` e `.\gradlew.bat --no-daemon :app:assembleDebug`.
- O comando `.\gradlew.bat --no-daemon :app:lintDebug :app:assembleRelease` passou pelo lint, compilação e minificação release, mas falhou em `packageRelease` porque as variáveis de assinatura não estão configuradas neste ambiente; nenhum APK release assinado foi produzido.
- A inspeção do HTML público do Dark Magician (HTTP 200) confirmou atalhos de navegação duplicados antes da lista real. Cadastro ao vivo no app e validação em dispositivo continuam pendentes; nenhuma release foi publicada.

## 2026-12-22 — Removendo o rodapé automático das atualizações

### Alterações

- O workflow remove das notas de release a linha automática “Full Changelog” com o link comparativo do GitHub, mantendo as demais notas geradas.
- O corpo da release version-only `v0.3.1` foi limpo; o APK e o checksum permaneceram inalterados.

### Verificação

- Confirmado que o corpo da release `v0.3.1` está vazio e que os assets `manga-tracker.apk` e `manga-tracker.apk.sha256` continuam anexados.
- As notas geradas pelo endpoint do GitHub foram testadas com o filtro para confirmar que a linha e o link são removidos.

## 2026-12-22 — Testando assinatura automática da release

### Alterações

- Incrementada a versão para `0.3.1` (`versionCode` 10) como atualização patch sem mudanças funcionais, para testar a assinatura e publicação pelo GitHub Actions usando os secrets do repositório.

### Verificação

- Passou localmente: `.\gradlew.bat --no-daemon :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Passou no GitHub Actions: testes, lint, `:app:assembleRelease`, validação da assinatura, versão e checksum.
- Publicada a release completa `v0.3.1` (`versionCode` 10) com os dois assets do atualizador. O APK usa o mesmo certificado de `v0.3.0`; SHA-256: `00b5dcc376f36e156d8c9f9d2370f0e2364681fc9ec04c711c0eb6041c8bd2ef`.

## 2026-12-22 — Exibindo atualização e progresso durante a abertura

### Alterações

- A tela de abertura permanece visível durante a verificação e, se houver uma versão nova, pergunta se a pessoa quer baixar agora ou depois.
- O download aceito permanece nessa tela e exibe a porcentagem, bytes recebidos e velocidade; quando o servidor não informa o tamanho, usa uma barra indeterminada sem inventar porcentagem.
- Depois do download, a tela oferece a ação de instalação; a confirmação final continua sendo feita pelo instalador do Android.
- A atualização automática deixa de baixar e abrir o instalador sem ação prévia da pessoa. A versão foi incrementada para `0.3.0` (`versionCode` 9).

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Passou: `.\gradlew.bat --no-daemon :app:compileDebugAndroidTestKotlin`.
- A execução dos testes instrumentados não foi possível porque não há dispositivo/emulador conectado ao `adb`.
- `:app:assembleRelease` compilou/minificou o app, mas falhou em `packageRelease` por falta das variáveis de assinatura; nenhum APK release assinado foi produzido.
- Depois, o APK release local assinado foi validado (`versionName` 0.3.0, `versionCode` 9) e publicado como `v0.3.0` com `manga-tracker.apk` e `manga-tracker.apk.sha256`. O certificado corresponde ao da `v0.2.0`; SHA-256 do APK: `f8b2ca7cc6a5a270c9605b6f657068279bdad0a278c6698befa7fc06e923b46a`.
- O workflow acionado pela tag validou a versão, mas parou na restauração da chave porque os GitHub Actions Secrets de assinatura não estão configurados. A publicação foi feita manualmente a partir do APK local assinado.

## 2026-12-22 — Corrigindo leitura da lista do Vortex Scans

### Alterações

- Corrigida a rejeição da página da série do Vortex, que inclui o atalho “Read Comic Chapter 0” antes da lista recente.
- O parser agora ignora esse atalho e mantém apenas o número do capítulo no rótulo, sem anexar idade/contagem de comentários.
- Os parsers WordPress ignoram os atalhos “First Chapter” e “New Chapter” fora da lista ordenada; o Dark Magician também obtém a capa do `<img>` correspondente ao título quando a página não fornece `og:image`.
- Atualizada a versão para `0.2.1` (`versionCode` 8).
- Removida a etapa redundante `setup-android` do workflow de release: ela falhou no GitHub Actions ao solicitar o pacote Android SDK obsoleto `tools`; o runner já fornece o SDK usado pelo CI.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test --tests com.sanzenkai.mangatracker.parsers.site.NewMangaSitesParserTest`.
- Passou: `.\gradlew.bat --no-daemon :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- `:app:assembleRelease` permanece pendente porque a keystore/senhas da release não estão configuradas neste ambiente.

## 2026-12-22 — Suporte aos sites Vortex, Dark Magician e Demonic Revolution

### Alterações

- Atualizada a versão para `0.2.0` (`versionCode` 7), como funcionalidade nova de suporte a fontes.
- Adicionados adaptadores e roteamento de páginas de capítulo para `vortexscans.org`, `darkmagiciantransmigrate.com` e `demonicrevolution.com`.
- Vortex usa a página da série e uma janela recente valida; Dark Magician e Demonic Evolution usam a página raiz estática e links WordPress de capítulos.
- Capítulos decimais e links fora da janela recente são tratados sem inventar valores ou declarar o arquivo completo.
- Adicionado workflow de release no GitHub Actions para validar tag/versão, executar testes/lint, montar e verificar APK assinado e publicar a release com APK e SHA-256. A chave de assinatura deve ser configurada nos GitHub Actions Secrets antes de criar a tag.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test --tests com.sanzenkai.mangatracker.parsers.site.NewMangaSitesParserTest :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.data.ThreeNewMangaSitesDocumentFetcherTest`.
- Os fixtures são representativos e offline; inscrição e atualização ao vivo no aplicativo continuam sem validação em dispositivo.
- O workflow foi adicionado, mas nenhuma tag ou GitHub Release foi criada: os secrets de assinatura exigidos ainda não estão configurados no repositório.

## 2026-12-01 — Publicando atualização de teste 0.1.5

### Alterações

- Incrementado `versionName` para `0.1.5` e `versionCode` para 6, sem mudanças funcionais, para testar o fluxo de atualização da `0.1.4`.
- Publicada a release completa `v0.1.5` com APK assinado e checksum, usando a mesma chave de assinatura da `0.1.4`.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- `aapt dump badging` confirmou `versionName 0.1.5` e `versionCode 6` no APK debug.
- `aapt dump badging` confirmou `versionName 0.1.5` e `versionCode 6` no APK release; `apksigner verify` passou e o certificado corresponde ao da `0.1.4`.
- O SHA-256 minúsculo corresponde ao APK local e ao digest publicado. O teste de atualização em dispositivo ainda depende de abrir a `0.1.4` e aceitar a instalação.

## 2026-12-01 — Publicando a release 0.1.4 com nova chave

### Alterações

- O build release agora lê o caminho da keystore, alias e senhas apenas de variáveis de ambiente; nenhum segredo é salvo no repositório.
- O empacotamento de APK/AAB release falha explicitamente quando as variáveis de assinatura não estão definidas.
- Publicada a release completa `v0.1.4` (`Manga Tracker v0.1.4`), com `versionCode` 5 e os assets `manga-tracker.apk` e `manga-tracker.apk.sha256`.
- A keystore recém-criada estabelece uma nova identidade: instalações assinadas com a chave anterior não podem ser atualizadas diretamente; versões futuras devem continuar usando esta nova chave.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Confirmado: `.\gradlew.bat --no-daemon :app:assembleRelease` falha explicitamente sem as variáveis de assinatura, em vez de empacotar um APK unsigned.
- O build `:app:assembleRelease` com assinatura local passou; `apksigner verify` confirmou o APK e `aapt dump badging` confirmou versão `0.1.4`/código 5.
- O SHA-256 minúsculo do APK foi conferido contra o checksum local e o digest publicado pelo GitHub.

## 2026-12-01 — Ampliando o suporte a sites antes da release 0.1.4

### Alterações

- Adicionados adaptadores para as páginas públicas do Comizy e MangaPill, com listas recentes ordenadas, validação de domínio/URL e uso da página da série quando a entrada é um capítulo.
- O rastreador lê metadados e links de capítulos; não baixa páginas/imagens de leitura e não declara as janelas recentes como arquivos completos.
- A versão é `0.1.4` (`versionCode` 5); a release foi publicada posteriormente após configurar uma nova chave de assinatura.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest`.
- Passou: `.\gradlew.bat --no-daemon :app:lintDebug :app:assembleDebug :app:assembleRelease`.
- As páginas públicas foram inspecionadas e os parsers/fetchers foram testados com fixtures offline; cadastro/monitoramento real em dispositivo não foi verificado.
- Na validação inicial, `app-release-unsigned.apk` não passou em `apksigner verify`; depois foi configurada uma nova chave local e publicada a release `v0.1.4` assinada.

## 2026-12-01 — Retorno à biblioteca após importar backup

### Alterações

- Após importar um backup com sucesso, o app fecha as Configurações e retorna à biblioteca. Se a importação falhar, permanece nas Configurações e mostra o erro.
- Atualizada a versão do app para `0.1.4` (`versionCode` 5). Nenhuma tag ou GitHub Release foi publicada.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.ui.settings.SettingsViewModelTest`.
- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` — **BUILD SUCCESSFUL**.
- O APK release gerado não está assinado e não é uma atualização distribuível.

## 2026-12-01 — Suporte a MangaDex e WEBTOON

### Alterações

- Adicionado suporte à API pública documentada do MangaDex para metadados e capítulos recentes em inglês/português, com crédito visível à fonte e sem baixar páginas de leitura.
- Adicionado suporte ao feed RSS oficial do WEBTOON, limitado a metadados de episódios e sem acessar imagens de capítulos.
- A versão do app foi atualizada para `0.1.3` (`versionCode` 4). Nenhuma tag ou GitHub Release foi publicada.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` — **BUILD SUCCESSFUL**.
- Os testes usam fixtures offline; cadastro/atualização ao vivo e validação visual em dispositivo/emulador continuam pendentes.
- O APK release gerado não está assinado e não pode ser tratado como uma atualização distribuível.

## 2026-11-30 — Unificando a animação de abertura

### Alterações

- Removido o tempo de espera adicional da splash nativa para que a abertura Compose comece sem a pausa prolongada do ícone menor.
- A sobreposição de abertura usa um único tamanho de ícone, mantém “Checando Atualizações” visível durante a abertura e aplica um salto com efeito de mola.
- A animação continua pulável por toque e a versão permanece `0.1.2`.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- A aparência final ainda não foi conferida em dispositivo/emulador.

## 2026-11-30 — Corrigindo a instalação manual da atualização

### Alterações

- As Configurações agora usam mensagens simples para a busca e instalação de atualizações, em português e inglês.
- O instalador abre a confirmação do Android quando o sistema solicita ação do usuário.
- Quando a permissão para instalar atualizações estiver desativada, o app abre as configurações correspondentes e orienta a pessoa a tentar novamente.
- Falhas de instalação são comunicadas e sessões que não chegaram ao envio são abandonadas.
- A versão do app permanece em `0.1.2`; nenhuma release foi publicada por esta alteração.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests com.sanzenkai.mangatracker.update.UpdateInstallReceiverTest`.
- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- A instalação real e a confirmação do Android ainda precisam ser verificadas em um dispositivo/emulador.

## 2026-11-30 — Corrigindo atualização automática da versão 0.1.2

### Alterações

- O texto da abertura foi definido como branco.
- Ao encontrar uma atualização disponível, o app agora inicia o download automaticamente em vez de aguardar apenas a ação manual nas Configurações.
- Ao concluir o download, o app abre o Android Package Installer automaticamente.
- A checagem continua visível durante o estado de instalação e a versão permanece em `0.1.2`.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Adicionado teste de ViewModel que confirma início automático do download quando a resposta contém uma release disponível.

## 2026-11-30 — Versão de teste 0.1.2

### Alterações

- Incrementado `versionCode` para 3 e `versionName` para `0.1.2`.
- Incluídas a versão atual nas Configurações, backup de visualização da biblioteca e melhoria da checagem automática na abertura.
- A release de teste usa os assets `manga-tracker.apk` e `manga-tracker.apk.sha256`.

## 2026-11-30 — Ajustando Configurações e backup

### Alterações

- Adicionada a versão atual do aplicativo ao card de atualização nas Configurações.
- A checagem automática de atualização mantém o estado ativo por pelo menos 800 ms, permitindo que "Checando Atualizações" apareça abaixo do ícone durante a abertura.
- Removida a opção duplicada de visualização da biblioteca das Configurações.
- Removidos os textos explicativos finais de idioma e notificações, mantendo apenas as ações úteis.
- O backup passou para o formato v2 e salva/restaura `LIST` ou `GRID`; backups v1 continuam aceitos e usam `LIST` como padrão.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:data:testDebugUnitTest :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.

## 2026-11-30 — Versão de teste 0.1.1

### Alterações

- Incrementado `versionCode` para 2 e `versionName` para `0.1.1`.
- Esta versão publica a correção da paginação do ManhuaTop e o texto "Checando Atualizações" na abertura.
- A release de teste usa o APK debug assinado pela chave local de debug e os assets padronizados `manga-tracker.apk` / `manga-tracker.apk.sha256`.

## 2026-11-30 — Corrigindo paginação e abertura do app

### Alterações

- O fetcher do ManhuaTop agora segue todas as páginas públicas em lotes de até 50 capítulos, até `hasMore=false` ou o limite seguro de 20 páginas.
- Falha em qualquer página interrompe a leitura completa, em vez de tratar uma janela parcial como uma lista confirmada.
- O parser aceita até 1000 capítulos por resposta combinada e usa a URL/chapter atual como linha de base quando esse capítulo está presente no conjunto completo.
- A animação de abertura mostra abaixo do ícone a frase localizada "Checando Atualizações" enquanto a verificação automática do GitHub está ativa.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Foram adicionados testes de paginação com duas páginas e seleção do capítulo 173 dentro da janela completa.

## 2026-11-30 — Padronizando tags e releases do autoupdater

### Alterações

- Atualizadas as instruções centrais do agente, `AGENTS.md`, a skill `android-release` e o perfil de agente para exigir SemVer antes de releases distribuíveis.
- Definida a tag Git exata `vX.Y.Z`, com título `Manga Tracker vX.Y.Z`.
- Definidos os assets obrigatórios `manga-tracker.apk` e `manga-tracker.apk.sha256`, além da regra de checksum em SHA-256 minúsculo.
- Adicionadas exigências de `versionCode` incremental, APK assinado, validação antes da publicação e bloqueio de drafts/prereleases ou artifacts não assinados.

### Verificação

- Alteração exclusivamente de instruções e documentação; nenhum build Android ou teste de código foi necessário.

## 2026-11-30 — Adicionando atualização automática pelo GitHub

### Alterações

- O app verifica automaticamente a release mais recente ao criar a tela de Configurações pela primeira vez e também permite buscar novamente manualmente.
- Adicionada uma integração com `GitHub Releases` que valida a versão instalada, aceita apenas assets HTTPS do GitHub e procura por `manga-tracker.apk` ou os nomes equivalentes de release.
- Adicionado download em segundo plano de apresentação com progresso circular ao redor de uma porcentagem, bytes baixados/total, velocidade e estado concluído.
- O pacote baixado é usado pelo Android Package Installer. Releases devem publicar também o arquivo `manga-tracker.apk.sha256` correspondente; sem esse asset válido, o app não inicia a atualização.
- A interface foi localizada em inglês e pt-BR e trata ausência de atualização, limite de requisições, falha de rede e erro de download separadamente.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Foram adicionados testes JVM para comparação semântica de versões, seleção da release verificável e rejeição de APK sem SHA-256.
- Nenhuma release real de Manga Tracker foi encontrada no momento da implementação; o fluxo não foi testado em dispositivo com um APK publicado.

## 2026-11-30 — Adicionando suporte parcial ao ManhuaTop

### Alterações

- Adicionado um adapter específico para páginas `/manhua/{slug}/` e `/manhua/{slug}/chapter-{numero}/` de `manhuatop.org`.
- O fetcher resolve links de capítulo para a página da série e consulta o endpoint público `/api/reader?resource=chapters&...`, limitado a uma única janela e ao host permitido.
- O parser valida metadados, ID do mangá, IDs estáveis, ordem numérica descendente, URLs do mesmo slug/domínio e datas. A janela não é marcada completa quando o endpoint indica `hasMore`.
- Fixtures offline cobrem a página da série, a resposta pública de capítulos e falha da API. SUPPORTED_SITES registra limites e o status parcial.

### Verificação

- Inspecionados os HTML público e o endpoint do exemplo Overgeared: a página informa 363 capítulos e a API pública entrega uma janela mais recente, incluindo `Chapter 350`, em ordem decrescente.
- Passou: `.\gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest` — **BUILD SUCCESSFUL**.
- O app/dispositivo ainda não foi testado com este site, portanto o suporte não é certificado como totalmente compatível.

## 2026-11-17 — Adicionando a animação de abertura

### Alterações

- A splash do sistema usa o ícone do app em um drawable com margem segura. A tela de abertura Compose anima o mesmo PNG, pode ser pulada por toque e aparece somente em uma abertura nova pelo launcher quando as animações do sistema estão ativas; abrir por notificação não repete o overlay.
- A splash aguarda a primeira emissão da preferência de tema, com limite de 600 ms, para evitar um frame claro antes do tema escuro. O estágio da animação é salvo para que uma rotação não reinicie a entrada.
- `androidx.core:core-splashscreen` 1.2.0 foi adicionado para configurar a splash de forma compatível entre versões do Android.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — 72 testes JVM, sem falhas; lint e assemble debug concluídos com sucesso.
- Não havia dispositivo/emulador conectado; a transição visual em Android 8–11 e Android 12+ não foi verificada.

## 2026-11-16 — Carregando capas PNG grandes

### Alterações

- O cliente de imagens da biblioteca rejeitava capas acima de 2 MiB. As capas públicas de "O Começo Depois do Fim" (18.027.756 bytes) e "O Exilado Cavaleiro Pesado Reencarnado" (12.320.057 bytes) excediam esse limite.
- O limite continua explícito e limitado, agora em 20 MiB. As respostas são verificadas durante o streaming, evitando bufferizar a imagem inteira antes de o Coil decodificá-la. Os timeouts de leitura/transferência também foram ampliados para imagens grandes; validações de host, esquema e porta foram preservadas.

### Verificação

- Os endpoints das duas imagens responderam a `HEAD` com HTTP 200 e `Content-Type: image/png`; tamanhos informados de 18.027.756 e 12.320.057 bytes.
- Passou: `.\gradlew.bat :core:data:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**. O teste confirma o carregamento de resposta acima de 2 MiB e a rejeição de corpo chunked acima do limite configurado.
- A renderização das duas capas no dispositivo do usuário não foi verificada nesta tarefa.

## 2026-11-16 — Corrigindo rotas numéricas do Império da Britannia

### Alterações

- Páginas `/manga/{id}` agora consultam `/api/obras/{id}` e validam se o ID retornado corresponde à URL. Rotas com slug continuam usando `/api/obras/by-slug/{slug}`.
- A URL de série e os links dos capítulos preservam o identificador da rota, incluindo IDs numéricos. Foram adicionados testes para o ID 1454, rejeição de resposta de outra obra e seleção do endpoint no fetcher.

### Verificação

- Confirmado no endpoint público: `GET https://api.imperiodabritannia.net/api/obras/1454` com `X-NoEncryptionBritta: 1` retornou o ID 1454, slug `vinganca-do-cao-de-caca-dos-baskerville` e 189 capítulos; o endpoint `by-slug/1454` retornou HTTP 404.
- Passou: `.\gradlew.bat :parsers:site-adapters:test :app:testDebugUnitTest` — **BUILD SUCCESSFUL**.
- Passou: `.\gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**. Os comandos foram executados com JDK 17 e Android SDK definidos no ambiente do processo.
- A atualização automática ainda não foi verificada no app ou em dispositivo.

## 2026-11-16 — Agrupando notificações por mangá

### Alterações

- Um capítulo novo continua usando a notificação individual existente. Dois ou mais capítulos no mesmo ciclo viram uma notificação com tag por mangá, título/capa, resumo numérico e acesso ao link do capítulo mais recente.
- A ação agrupada marca apenas os IDs presentes naquele aviso; a leitura é persistida capítulo por capítulo. Receiver continua não exportado, e os PendingIntents continuam imutáveis e explícitos.
- Os IDs completos de uma notificação agrupada são retornados ao coordenador para registrar os timestamps de entrega. Ao cancelar um capítulo, o aviso é reconstruído sem ele ou removido quando vazio; cancelamento por mangá continua funcionando. O resumo geral é baseado em mangás distintos.
- Adicionados plurais em inglês e pt-BR. Não foram adicionadas permissões ou dependências.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 68 testes do app passaram, sem falhas, erros ou skips.
- Os testes Robolectric cobrem notificação individual, grupo de três capítulos, resumo de dois mangás distintos, texto pt-BR, ação de leitura em lote, atualização/cancelamento de um membro do grupo e cancelamento das notificações de um mangá.

## 2026-11-16 — Preparando CI e release

### Alterações

- Adicionado `.github/workflows/ci.yml` para `push` e `pull_request`, com JDK 17, cache Gradle e as tarefas solicitadas de teste, lint e build debug. O workflow aplica `chmod +x` ao Wrapper sem alterar seu modo rastreado no Git (`100644`).
- O build `release` agora habilita R8 e redução de recursos. As regras ProGuard mantêm o construtor da implementação Room; OkHttp fornece suas regras de consumidor e os usos diretos de Jsoup/RE2J não exigiram regras adicionais.
- Adicionado ícone adaptativo com camada monocromática e referências atualizadas no manifesto. Backup Android em nuvem e transferência entre dispositivos foram desativados explicitamente por alinhamento ao uso local-first; o backup JSON manual do app permanece disponível.
- Os arquivos rastreados `Manga-Tracker-source.zip` e `mangatrackericon.png` não foram removidos nem movidos; a proposta aguarda aprovação.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:assembleRelease` — **BUILD SUCCESSFUL**; APK `app/build/outputs/apk/release/app-release-unsigned.apk` gerado.
- Passou: `.\gradlew.bat --no-daemon :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Após as regras de backup, passou: `.\gradlew.bat --no-daemon :app:lintDebug :app:assembleDebug :app:assembleRelease` — **BUILD SUCCESSFUL**.
- `jarsigner -verify` confirmou que o APK release está sem assinatura. O build emitiu o aviso conhecido de compatibilidade XML do SDK e não conseguiu remover símbolos de duas bibliotecas nativas, que foram empacotadas sem strip.

## 2026-11-16 — Detectando feeds RSS e Atom

### Alterações

- `:core:parser-engine` reconhece links alternativos RSS/Atom do mesmo host e usa `/feed/` como pista quando encontra marcadores WordPress. `SyndicationFeedParser` transforma itens RSS/Atom fornecidos em `ParserDocument.supplementalData` em uma janela recente validada pelo contrato `ParsedSitePage`.
- Entradas são associadas à série e ordenadas por número de capítulo ou data. Feed ausente, vazio, truncado, parcialmente interpretado ou sem ordem comprovável resulta em configuração necessária, nunca em sucesso vazio. O parser foi adicionado ao registro padrão.
- Nenhuma requisição HTTP ou dependência nova foi adicionada; a integração de aquisição segura do feed fica para a etapa seguinte.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:parser-engine:test :parsers:site-adapters:test` — **BUILD SUCCESSFUL**; testes JVM do parser e dos adapters passaram com fixtures locais sanitizadas.
- Não houve requisição a feeds/sites reais. A etapa valida parsing e detecção, não a obtenção remota end-to-end.

## 2026-11-16 — Indicando problemas no monitoramento

### Alterações

- O estado de monitoramento com problema é derivado das tentativas Room: cinco falhas elegíveis consecutivas ou mais de três dias desde o último sucesso, desde que exista falha de servidor ou parsing. Falhas exclusivamente de rede não contam; um sucesso encerra o episódio.
- A biblioteca mostra um selo e os detalhes explicam que a página pode ter mudado e sugerem configuração manual. Notificações usam canal próprio, respeitam permissão/canal bloqueados e são deduplicadas por episódio no DataStore.
- A projeção foi adicionada sem coluna ou migração Room; permissões e dependências não foram alteradas. Strings em inglês e pt-BR foram atualizadas.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:domain:test :core:data:test :app:testDebugUnitTest :core:data:lintDebug :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` — **BUILD SUCCESSFUL**; testes unitários, lint dos módulos `core:data` e `app`, APK debug e APK de testes Android foram concluídos.
- O build emitiu o aviso conhecido de incompatibilidade de versão XML do Android SDK. O APK de testes Compose foi compilado, mas não executado em dispositivo/emulador nesta tarefa.

## 2026-11-15 — Configurando o intervalo de monitoramento

### Alterações

- As Configurações oferecem intervalos de 1, 3, 6, 12 e 24 horas; uma hora continua sendo o padrão. A escolha fica no DataStore e é lida novamente para restaurar o agendamento único do WorkManager após reiniciar o app.
- Mudanças atualizam o trabalho periódico usando `ExistingPeriodicWorkPolicy.UPDATE`, preservando conectividade, bateria não baixa e a explicação de que o Android pode adiar as verificações. Não foram adicionadas permissões nem dependências.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest` — **BUILD SUCCESSFUL**, incluindo testes do DataStore, SettingsViewModel, WorkManagerMonitoringScheduler e as regressões do app.
- Passou: `.\gradlew.bat --no-daemon :core:data:lintDebug :app:lintDebug` — **BUILD SUCCESSFUL**.
- O build emitiu o aviso conhecido de incompatibilidade de versão XML do Android SDK. A primeira execução após localizar o JDK 17 encontrou expectativas antigas no teste de strings; elas foram atualizadas para a mensagem compatível com intervalo configurável e o comando acima passou.

## 2026-11-15 — Atualizando todos os mangás monitorados

### Alterações

- A biblioteca oferece atualização por gesto Material 3 de pull-to-refresh e por uma ação explícita "Atualizar tudo".
- A atualização sequencial verifica apenas mangás com monitoramento ativo usando o `MangaCheckCoordinator` existente, preservando a serialização por mangá e o intervalo de 2 segundos entre requisições ao mesmo host. A UI não bloqueia e mostra a quantidade de verificações bem-sucedidas e com falha.
- O resumo é localizado em inglês e pt-BR. Não foram adicionadas permissões nem dependências.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug` — **BUILD SUCCESSFUL**; testes unitários do app e lint passaram. O teste de ViewModel cobre atualização assíncrona, exclusão de mangá pausado e resumo de sucesso/falha.
- O build emitiu o aviso conhecido de incompatibilidade de versão XML do Android SDK. Não foi realizado refresh contra sites ao vivo nem teste em dispositivo.

## 2026-11-15 — Corrigindo a normalização e o delta de capítulos

### Alterações

- A extração do número do capítulo e o cálculo do delta de janelas recentes foram movidos para regras puras em `:core:domain`; a camada de app agora delega a normalização ao domínio.
- Rótulos priorizam o número após `chapter`, `capítulo`, `cap.`, `ep.` e marcadores equivalentes; sem marcador, usa-se o último número isolado. Decimais com ponto ou vírgula são preservados para comparação e sufixos alfabéticos não são incorporados.
- A correspondência por `sourceKey` continua sendo a linha de base preferencial. Quando o site troca as chaves, o fallback numérico ignora capítulos sem número em vez de invalidar toda a checagem; capítulos especiais/extras continuam comparados por chave.
- Não houve alteração de schema Room nem de dados persistidos.

### Verificação

- Passou: `.\gradlew.bat --no-daemon :core:domain:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 64 testes JVM passaram (6 domain, 58 app), sem falhas, erros ou skips; lint debug e montagem do APK debug passaram.
- A execução usou JDK 17 e Android SDK configurados no ambiente. O build emitiu o aviso conhecido de incompatibilidade de versão XML do SDK. Não foi realizado teste em dispositivo nem refresh ao vivo.

## 2026-11-15 — Solicitando permissão de notificações em contexto

### Alterações

- Depois do primeiro cadastro bem-sucedido de mangá com monitoramento ativo, uma justificativa contextual precede a solicitação de `POST_NOTIFICATIONS` no Android 13+. A tentativa fica registrada localmente; uma recusa não dispara novos pedidos automáticos.
- A biblioteca exibe um aviso discreto quando há mangá monitorado e notificações do app ou o canal estão bloqueados, com ação para abrir as configurações de notificações do Android.
- As mensagens foram adicionadas em inglês e pt-BR. Não foram adicionadas permissões nem dependências.

### Verificação

- Passou: `gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest` — **BUILD SUCCESSFUL**; 56 testes unitários do app passaram, sem falhas, erros ou skips; lint, APK debug e compilação do APK de testes Android passaram.
- A execução do teste Compose requer um emulador/dispositivo; `adb devices -l` não listou dispositivos e o executável do emulador não está instalado. O teste Compose foi compilado, não executado. O build emitiu o aviso conhecido de incompatibilidade de versão XML do SDK.

## 2026-03-19 — Usando o capítulo informado como linha de base

### Alterações

- No cadastro por link, quando o capítulo informado é identificado em uma janela recente validada, ele passa a ser a linha de base e o app salva esse capítulo e os mais novos da janela como não lidos.
- Esses capítulos iniciais não geram notificações retroativas. Se o capítulo informado não estiver na janela ou a identidade da URL for ambígua, o comportamento anterior é mantido e a tela informa o fallback para o capítulo mais recente.
- Falhas de parsing não iniciam o cadastro nem alteram dados existentes. Não foi necessária migração Room.

### Verificação

- Passou: `gradlew.bat --no-daemon :app:testDebugUnitTest :core:data:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 94 testes passaram (54 app, 40 core/data), sem falhas, erros ou skips. Lint dos dois módulos e montagem do APK debug passaram.
- O build emitiu o aviso conhecido de incompatibilidade de versão XML entre ferramentas do Android SDK. Não foi realizado teste em dispositivo nem refresh ao vivo.

## 2026-11-15 — Preenchendo metadados em mangás existentes

### Alterações

- Checagens manuais e automáticas agora aproveitam metadados disponíveis na página para preencher título, capa original e URL da série ausentes em registros existentes, incluindo mangás restaurados de backup.
- Os campos já preenchidos não são substituídos; a URL da série precisa pertencer ao domínio acompanhado. O preenchimento ocorre mesmo quando o parser identifica os metadados, mas não consegue validar a lista de capítulos.
- A atualização local do repositório é observável pela biblioteca e pelos detalhes; não exige cadastrar o mangá novamente.
- Mangás pausados continuam sem checagens automáticas; a atualização manual permanece disponível. A execução depende da próxima checagem e dos limites do WorkManager.

### Verificação

- Passou: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :app:testDebugUnitTest :core:data:lintDebug :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 92 testes passaram (39 core/data, 53 app), sem falhas, erros ou skips. Lint debug dos módulos `core:data` e `app`, e montagem do APK debug também passaram.
- O build emitiu o aviso conhecido de incompatibilidade de versão XML entre ferramentas do Android SDK. Não foi realizado teste em dispositivo nem refresh ao vivo.

## 2026-11-15 — Retentando notificações pendentes

### Alterações

- Capítulos encontrados em uma checagem bem-sucedida agora entram em uma fila persistida localmente antes da publicação. Se a permissão ou o canal impedir a notificação, uma próxima checagem bem-sucedida tenta publicá-la novamente.
- Capítulos já lidos saem da fila; capítulos de baseline do cadastro e de backup importado não geram avisos retroativos. A fila é removida junto com o capítulo.
- Room foi atualizado para o esquema v3 com migração não destrutiva v2→v3; a cadeia v1→v2→v3 preserva os registros existentes.
- As checagens automáticas continuam usando a mesma cadeia de fetchers do cadastro para HiveToons, Mairimashita Iruma-Kun, Império da Britannia e RoliaScan. Mangás previamente pausados continuam pausados até a pessoa reativá-los nos detalhes.
- Atualizado `PROJECT_STATUS.md` e `KNOWN_ISSUES.md` com recuperação de avisos pendentes e limitações de execução/permissão.

### Verificação

- Passou: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :app:testDebugUnitTest` — **BUILD SUCCESSFUL**; 90 testes passaram (38 core/data, 52 app), sem falhas, erros ou skips.
- Passou: `gradlew.bat --no-daemon :parsers:site-adapters:test :core:data:lintDebug :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 22 testes de adaptadores, lint dos módulos `core:data` e `app`, e montagem do APK debug concluídos.
- Não foi feito teste em emulador/dispositivo ou atualização ao vivo nos sites; WorkManager continua sujeito às restrições e adiamentos do Android.

## 2026-11-15 — Corrigindo a resposta da API do Império

### Alterações

- A inspeção do cliente público do site revelou o cabeçalho `X-NoEncryptionBritta: 1`, usado pelo próprio cliente para solicitar JSON em vez da resposta opaca retornada sem ele. O app envia esse cabeçalho apenas ao host de API permitido; não executa JavaScript nem tenta decodificar respostas.
- Adicionado teste de regressão para garantir que cabeçalhos adicionais sejam enviados apenas ao host correspondente, além de teste do parser para o link de capítulo 185, capa e contagem declarada inconsistente.
- Atualizado `Manga-Tracker-source.zip` com os fontes e a documentação atuais; os 174 arquivos foram conferidos sem diretórios de build, `.git` ou credenciais locais.
- Atualizados `PROJECT_STATUS.md`, `SUPPORTED_SITES.md` e `KNOWN_ISSUES.md` com o comportamento observado e a limitação de não haver validação dentro do app.

### Verificação

- Passou: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 110 testes passaram (37 core:data, 22 site-adapters, 51 app), sem falhas, erros ou skips; lint debug e montagem do APK debug concluídos.
- Uma requisição pública no navegador ao endpoint do link 185, com o cabeçalho documentado e sem credenciais, retornou HTTP 200 JSON com capítulos 1–186, incluindo 185 e 186. A resposta declara `total_capitulos=148`, portanto não é marcada como arquivo completo. A imagem da capa carregou no navegador em 2667×4000.
- Não foi feito teste de adição, atualização automática ou renderização dentro do app/dispositivo.

## 2026-11-15 — Integrando a lista pública de capítulos da RoliaScan

### Alterações

- Adicionado um adaptador para a página de série e o endpoint público que a própria RoliaScan usa para carregar capítulos. A requisição é limitada a uma janela de até 500 itens por verificação, sem paginação adicional.
- A validação confirma IDs únicos, ordem decrescente, domínio, slug, número e ID nas URLs dos capítulos. A capa vem dos metadados da série; uma lista inválida ou indisponível não substitui capítulos locais.
- Adicionados fixtures e testes para a resposta recente, capa, capítulo mais novo, URL divergente, ordem inválida e falha do endpoint.
- A chamada inicial ao endpoint do Império, sem o cabeçalho de resposta plaintext usado pelo cliente público, retornava texto opaco. A correção e a verificação do cabeçalho estão registradas na entrada seguinte.
- Atualizados `PRODUCT_SPEC.md`, `SUPPORTED_SITES.md`, `PROJECT_STATUS.md` e `KNOWN_ISSUES.md` com evidências e limitações.

### Verificação

- Passou: `gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 72 testes passaram (21 site-adapters, 51 app), sem falhas, erros ou skips; lint debug e montagem do APK debug concluídos.
- A lista pública consultada uma vez para a amostra da RoliaScan retornou 286 capítulos com `has_more=false`; a URL da capa respondeu `200 image/jpeg` (96.528 bytes). Nenhum teste de interação em dispositivo/emulador ou refresh dentro do app foi executado.

## 2026-11-15 — Importando backup local

### Alterações

- Adicionado o botão **Carregar backup** nas Configurações, usando o seletor de documentos do Android e sem permissão ampla de armazenamento.
- O arquivo JSON é validado antes da importação e mesclado transacionalmente; dados atuais são preservados em conflitos e reimportações não duplicam histórico nem tentativas.
- Atualizados o requisito funcional e o status do projeto para incluir restauração não destrutiva.

### Verificação

- Passou: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 84 testes JVM (36 em core/data e 48 no app), sem falhas, erros ou skips; lint debug e montagem do APK debug concluídos.

## 2026-11-15 — Validando janelas recentes e organizando a interface

### Alterações

- Corrigida a validação do HiveToons: um conjunto recente ordenado não depende de contagem histórica declarada, e links que não são capítulos não invalidam a lista.
- Uma janela recente validada não mostra mais um aviso sobre arquivo histórico incompleto; o status de verificação agora diz que não foi possível validar capítulos recentes.
- Adicionado o botão localizado **Colar** ao campo de link e divisores entre grupos das Configurações.
- Registrada a limitação observada na chamada direta do endpoint do Império da Britannia sem o cabeçalho plaintext do cliente público: ela retornou conteúdo opaco `text/plain`, não o JSON esperado pelo adaptador. O app não executa scripts nem decodifica essa resposta.

### Verificação

- Passou: `gradlew.bat --no-daemon :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- A suíte de parsers do site passou com 17 testes; os 44 testes unitários do app, lint debug e montagem do APK debug também passaram.
- A página do Império foi inspecionada em um navegador: havia 42 correspondências de links `/capitulo/` e a capa renderizada em 600x804. O endpoint direto retornou `text/plain` opaco; o CDN da capa respondeu `200 image/webp`, 59.346 bytes. Isso não é uma verificação dentro do app nem comprova monitoramento automático.

## 2026-11-15 — Exporting the local library backup

### Changed

- Added a Room transaction-backed snapshot and versioned JSON export for manga, chapters, read states/history, monitoring settings, check attempts, and saved site configurations.
- Added a Settings action that opens Android's document picker so the user chooses the destination and file name. No broad storage permission or external service is required.
- Added localized in-progress, success, and error states. Import/restore is not included.
- Added repository, JSON-shape, and Settings ViewModel tests.
- Added backup behavior to `PRODUCT_SPEC.md` and documented the current validation limitation in `PROJECT_STATUS.md`.

### Verification

- Passed: XML parsing and localized backup resource-name checks for English and pt-BR.
- Installed JDK 17.0.21 and Android SDK Platform 35/Build Tools 35.0.0 under the current user so the project could be built.
- Passed: `gradlew.bat --no-daemon :app:assembleDebug :core:data:testDebugUnitTest :app:testDebugUnitTest` — **BUILD SUCCESSFUL**; all 78 targeted tests passed (core/data 34, app 44), with zero failures, errors, or skips.
- Verified debug APK at `app/build/outputs/apk/debug/app-debug.apk` (20,495,215 bytes); `apksigner verify` passed, and package/version/compile SDK metadata were confirmed. No device installation or interaction test was performed.

## 2026-11-15 — Supporting Mairimashita Iruma-Kun and compact navigation

### Changed

- Added a Mairimashita Iruma-Kun parser for its observed public series page, including title-matched original cover discovery and an ordered partial chapter window.
- Chapter URLs for the recognized series are fetched from the series page before registration, so the latest visible chapter becomes the monitoring baseline instead of making already-published chapters appear new later.
- Corrected generic grouping and series URL derivation for WordPress chapter-post slugs; decimal identifiers such as `443-5` are compared as `443.5`.
- Replaced the library's top-bar settings/add labels and the three back labels with accessible Material icons.
- Added the Compose Material extended-icons dependency for the requested gear icon.
- Corrected the sample domain in `PRODUCT_SPEC.md` and documented evidence and limitations in `SUPPORTED_SITES.md`.

### Verification

- Passed: `gradlew.bat --no-daemon :core:parser-engine:test :parsers:site-adapters:test` — **BUILD SUCCESSFUL**.
- App unit tests, lint, and APK assembly were not run: Gradle could not configure Android tasks because no Android SDK is installed or configured (`ANDROID_HOME`/`sdk.dir` missing). The app-level fetcher test is present but remains unexecuted.
- The series HTML was inspected publicly; this was not a live in-app fetch or monitoring test. Full-archive completeness and broad site compatibility are not claimed.

## 2026-11-15 — Integrating the Imperio da Britannia chapters API

### Changed

- Added a bounded JSON fetcher that restricts requests to explicitly allowed hosts, enforces HTTPS/443 in production, validates and pins public DNS results, refuses redirects, validates JSON media types, and limits response size.
- Added a site-specific adapter that obtains the observed public chapter API response for recognized series/chapter URLs and passes it through the existing discovery and monitoring pipelines.
- Added API parsing that validates the returned manga slug and chapter records, sorts the available chapters newest-first, and marks the latest chapter as known without treating the API's observed zero total as a complete archive.
- Preserved HTML fallback for registering a chapter link if the API is unavailable; a series URL reports the API failure instead of returning an empty success.
- Added offline parser fixtures and tests for API parsing, safe JSON fetching, app-level routing, and explicit failure behavior. Updated site support, known issues, project status, and README to distinguish test coverage from live compatibility.

### Verification

- Passed: `gradlew.bat --no-daemon :core:localization:test :core:parser-engine:test :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- All 102 JVM tests passed (app 39, core/data 33, site adapters 14, parser engine 15, localization 1), with zero failures, errors, or skipped tests. App and core-data debug lint passed.
- Debug APK rebuilt at `app/build/outputs/apk/debug/app-debug.apk` (14,165,214 bytes). No live in-app refresh or device interaction test was performed.
- Refreshed and verified `Manga-Tracker-source.zip` with 159 source/documentation files, including the new API adapter, tests, and fixture; generated build outputs and `.git` data are excluded.

## 2026-11-15 — Compacting library cards and broadening static discovery

### Changed

- Simplified library cards to show the manga title, reading badge, and one compact chapter/unread summary; verification and monitoring details remain in manga details.
- Added a conservative generic fallback for static HTML chapter links. It groups same-host links by inferred series path, filters common navigation and related-content links, and accepts only a strictly ordered recent window. It does not claim that the list is complete or that arbitrary sites are supported.
- Added offline parser tests for route variations, unrelated links, newest-chapter selection, and rejection of an out-of-order window. Updated the manual-configuration ViewModel test to use a series URL where no chapter is directly identifiable.
- Updated site-support evidence, project status, and known limitations to distinguish synthetic fixture coverage from live-site compatibility.
- Refreshed `Manga-Tracker-source.zip` with the current source and documentation, excluding build outputs and local credentials.

### Verification

- Passed: `gradlew.bat --no-daemon :core:localization:test :core:parser-engine:test :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Test result XML reports 92 JVM tests, with zero failures, errors, or skipped tests. Both debug lint tasks passed.
- Debug APK verified at `app/build/outputs/apk/debug/app-debug.apk` (14,165,214 bytes). No instrumented tests, live arbitrary-site checks, or device interactions were run.
- Source bundle verified at 154 entries; required code, project documentation, Gradle Wrapper, and Copilot instructions are included.

## 2026-11-15 — Tracking verified recent chapter windows

### Changed

- Fixed HiveToons validation so a correctly ordered, internally consistent recent chapter window is usable even when the page does not provide the full historical archive. The parser still rejects malformed records, invalid chapter order, duplicate identifiers, and mismatched links.
- Registration from a verified recent window saves only the latest chapter as the baseline. Later checks persist only entries newer than a matched saved chapter or comparable numeric baseline; ambiguous windows leave saved chapters unchanged.
- Added an Imperio da Britannia parser for the supplied series URL shape. It can identify series metadata but does not invent a current chapter or claim automatic monitoring for a JavaScript-rendered chapter list. A chapter URL can be saved with monitoring paused.
- Redesigned the add-manga form with a grouped card, larger URL field, clear preview, and concise site-specific guidance. Dynamic-series pages guide the user to provide a chapter link.
- Updated English and Brazilian Portuguese strings, tests, supported-site evidence, project status, known limitations, and the README.
- Refreshed the requested source bundle so it includes the current parsers, fixtures, and documentation while excluding generated build outputs.

### Verification

- Passed: `gradlew.bat --no-daemon :core:localization:test :core:parser-engine:test :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- JVM result files report 89 tests, 0 failures, 0 errors, and 0 skipped.
- Both debug lint tasks passed. Debug APK verified at `app/build/outputs/apk/debug/app-debug.apk` (14,164,594 bytes).
- Source bundle verified: `Manga-Tracker-source.zip` (154 entries; required parser, fixture, and documentation files present; no build outputs).
- No instrumented tests or live in-app site refresh were run; site compatibility remains unverified end-to-end.

## 2026-11-15 — Fixing HiveToons and adding library multi-select

### Changed

- Fixed HiveToons chapter-list completeness by reading and validating the chapter records already embedded in the server-delivered HTML. The parser checks the declared total, record count, unique slugs, matching chapter numbers, and same-host URLs; it does not execute site JavaScript.
- Added fixture coverage for partial responses, malformed records, decimal chapter identifiers, and a 427-record payload. Live response inspection confirmed 427 unique serialized records for the declared Eleceed total; the app itself was not run against that live page.
- Added long-press selection in library list and grid layouts, batch mark-read/mark-unread actions, and a removal confirmation explaining that associated chapters and reading history will also be deleted.
- Made batch reading changes and manga removal transactional. Successful removal also cancels the selected manga's scheduled checks and active notifications.
- Updated the product specification, project status, site evidence, and known limitations.

### Verification

- Passed: `gradlew.bat --no-daemon :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Test result totals: 69 JVM tests (33 app, 29 core/data, 7 site adapters), 0 failures, 0 errors, 0 skipped.
- Both lint tasks and debug assembly passed. App lint reported 19 non-blocking warnings: 18 dependency-version recommendations and one pre-existing pt-BR plural warning.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,161,086 bytes). No instrumented/device interaction test or live in-app refresh was performed.

## 2026-11-15 — Adding reading filters and manga status badges

### Changed

- Added library filters for all manga, manga with no unread chapters, and manga with unread chapters.
- Added a status badge to each manga in both list and grid views. It uses the established colors: blue for already read, green for a newly detected unread chapter, and red for other unread chapters.
- Reused the same status badge component on the chapter-details screen. The library summary now derives its new-unread count from the last successful check and saved reading state; no database schema migration was needed.
- Added localized empty states for filters with no matching manga.
- Added the filter and badge behavior to the product specification.

### Verification

- Passed: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Test result totals: 58 JVM tests (31 app, 27 core/data), 0 failures, 0 errors, 0 skipped. App and core-data debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,090,010 bytes).
- No device/emulator visual validation was performed; the existing source ZIP was not refreshed.

## 2026-11-15 — Correcting site checks and chapter presentation

### Changed

- Fixed automatic checks to use the saved same-host series page when no manual page configuration is active; previously the coordinator fetched the registered chapter URL.
- Added a HiveToons series-page parser and fixture-backed completeness check. The observed page declares 427 chapters but serves only 25 links, so it remains explicitly incomplete and cannot reconcile or remove saved chapters.
- Recorded incomplete chapter lists separately from general check failures and clarified the limitation in the library/details status.
- Improved chapter cards and added distinct blue “read”, green “new”, and red “unread” states; removed repeated manga title and technical series URL from the detail header.
- Updated site support, architecture, project status, and known-limitations documentation with the observed result.

### Verification

- Passed: `gradlew.bat --no-daemon :parsers:site-adapters:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; app and site-adapter tests passed, both lint tasks passed, and the debug APK assembled.
- Passed with forced execution: `gradlew.bat --no-daemon --rerun-tasks :core:data:testDebugUnitTest` — **BUILD SUCCESSFUL**.
- Test result totals: 57 JVM tests (26 app, 27 core/data, 4 site adapters), 0 failures, 0 errors, 0 skipped.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,087,695 bytes).
- No device/emulator visual validation was performed; the existing source ZIP was not refreshed for this change.

## 2026-11-15 — Simplifying the add screen

### Changed

- Removed the explanatory paragraph and parser details/URLs from the normal result; the screen now shows only the manga title and linked chapter.
- Replaced the long incomplete-list explanation with a short note and kept manual site setup collapsed until requested.
- Shortened the search/add actions and manual setup guidance in English and Brazilian Portuguese.

### Verification

- Passed: `gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; all 22 app JVM tests passed with zero failures, errors, or skips; app debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,086,743 bytes).
- No connected device was available for visual validation.

## 2026-11-15 — Adding a manga from a chapter link

### Changed

- Fixed registration being blocked whenever a site did not expose a complete chapter list. If the title, series page, and chapter from the submitted link are identified, the app can now add the manga and seed only that known chapter.
- Kept incomplete results out of automatic refresh reconciliation, which still requires a complete, validated chapter list; existing saved chapters remain protected.
- Renamed the library action to “Adicionar um mangá” and simplified the add-screen heading, instructions, and incomplete-list guidance in English and Brazilian Portuguese.
- Updated the site-discovery and repository tests, and documented that adding a manga does not imply full automatic site support.

### Verification

- Passed: `gradlew.bat --no-daemon :core:data:testDebugUnitTest :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 22 app and 27 core-data JVM tests passed with zero failures, errors, or skips; app and core-data debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,092,555 bytes).
- No connected device was available for visual/manual testing.

## 2026-11-15 — Simplifying interface text

### Changed

- Reworded automatic-search timing and status messages in English and Brazilian Portuguese to explain the feature without implementation terminology; clarified that Android may delay searches.
- Simplified notification and local-storage descriptions in Settings.
- Updated localization tests to check the user-facing wording and ensure the schedule description does not expose an implementation name.
- Refreshed `Manga-Tracker-source.zip` with the current source, documentation, and Copilot guidance.

### Verification

- Passed: `gradlew.bat --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; all 21 app JVM tests passed with zero failures, errors, or skips; app debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (14,091,695 bytes).
- No Android device was connected for visual validation.

## 2026-11-15 — Settings layout refinement

### Changed

- Replaced the widely spaced library-layout radio actions with a Material 3 single-choice segmented control inside a grouped settings card.
- Grouped theme options into compact, accessible selectable rows with descriptive supporting text, and made the settings content vertically scrollable for shorter displays.
- Added localized English and Brazilian Portuguese descriptions for the layout and theme groups.
- Used the open-source Now in Android settings dialog as a reference for compact radio rows, grouped choices, and scrolling; used Material 3 segmented-button guidance for switching the library view.

### Verification

- Passed: `gradlew.bat --no-daemon --rerun-tasks :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 62 JVM tests passed without failures, errors, or skips; app and core-data debug lint passed.
- Verified updated debug APK: `app/build/outputs/apk/debug/app-debug.apk` (13,621,625 bytes).
- No Android device was connected for visual interaction testing.

## 2026-11-15 — Language follows the system

### Changed

- Changed the default app language from fixed Portuguese (Brazil) to the Android system language. Brazilian Portuguese resources are used for pt-BR; English is the fallback for other locales.
- Localized parser, manual-configuration, site-adapter, fetch, and monitoring feedback dynamically for English and Brazilian Portuguese. Displayed dates continue to follow the system locale.
- Updated the specification and project documentation to describe system-language behavior and language coverage.
- Added Robolectric checks for English/pt-BR resource selection and made parser configuration tests independent of the host test locale.

### Verification

- Passed: `gradlew.bat --no-daemon --rerun-tasks :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 62 JVM tests passed with zero failures, errors, or skips; app and core-data debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (13,620,065 bytes).
- No device was connected for manual locale/theme validation. The refreshed source archive is `Manga-Tracker-source.zip`.

## 2026-11-15 — Dark theme and Portuguese (Brazil)

### Added

- Added persisted `SYSTEM`, `LIGHT`, and `DARK` theme preferences, with system theme as the default and a Settings selector.
- Added tests for theme preference persistence, SettingsViewModel state updates, and dark/light theme resolution.

### Changed

- Localized the default interface, site discovery/parser/fetch feedback, and displayed date/time formats to Portuguese (Brazil).
- Updated the functional specification, architecture, README, project status, and known limitations to include theme and language behavior.
- Refreshed `Manga-Tracker-source.zip` with the current source, documentation, and Copilot guidance; build outputs, local SDK settings, and signing files remain excluded.

### Verification

- Passed: `gradlew.bat --no-daemon --rerun-tasks :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; all 59 JVM tests passed with no failures or errors; app/core-data debug lint passed.
- Verified debug APK: `app/build/outputs/apk/debug/app-debug.apk` (13,614,850 bytes).
- Theme switching was not manually exercised on a device; no device was connected during this validation.

## 2026-11-15 — Android emulator smoke test

### Changed

- Installed the Android Emulator and API 35 Google APIs system image, created the `MangaTracker_API35` Pixel 6 AVD, and launched the existing debug APK.
- Confirmed `MainActivity` remained in the foreground and the app process stayed active with no AndroidRuntime crash marker. No application source or icon configuration changes were needed.

### Limitations

- This was a manual launch smoke test, not an instrumented/UI test. Notification interactions and end-to-end workflows remain unverified on a device.
- Emulator and API 35 system image were installed in the temporary Android SDK used for this workspace.

## 2026-11-15 — Debug and source handoff

### Added

- Prepared a source ZIP containing the project source, Gradle Wrapper, project documentation, and GitHub Copilot instructions/skills; generated build output, `.git`, local SDK settings, and signing credentials are excluded.
- Generated and verified the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

### Changed

- Expanded the README with Android Studio/Gradle build and test commands, artifact locations, and the exact final verification results.
- Updated project status with the final test, lint, APK, and source-bundle outcomes.

### Verification

- Passed: `gradlew.bat --no-daemon --rerun-tasks :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :core:data:lintDebug :app:assembleDebug` — **BUILD SUCCESSFUL**; 55 JVM tests passed with zero failures, errors, or skips; app and core-data debug lint passed; debug APK confirmed at 13,596,166 bytes.
- No instrumented tests or connected Android device were available. Two native libraries were packaged unstripped. The APK is a debug build; release signing is not configured.

## 2026-11-15 — Project preparation and documentation

### Added

- Repository guidance for GitHub Copilot and a specialized Manga Tracker custom agent.
- Nine Agent Skills covering Android architecture, Kotlin/Compose, manga parsing, site discovery, Room, notifications, background monitoring, testing, and Android release preparation.
- Project status, proposed architecture, supported-site verification register, and known-issues documentation.

### Changed

- Expanded the README with the product goal, intended technology stack, development prerequisites, Android Studio opening instructions, and the current non-runnable project state.

### Not implemented or verified

- No Android application code or user-facing features were added.
- No Android tests or Gradle build were run; this repository does not yet contain an Android Gradle project.
- No external site has been tested or declared compatible.

## 2026-11-15 — Functional specification

### Added

- `PRODUCT_SPEC.md` with the complete 25-point functional specification, including local persistence, manual and periodic monitoring, explicit reading actions, parser error invariants, site-access boundaries, and Android 8.0/API 26 minimum.
- Three user-provided chapter links as initial site-analysis examples, explicitly marked as untested and not supported.

### Changed

- Updated the README and project status to reflect the now-specified Android minimum and functional scope while keeping implementation status pending.
- Updated the architecture, site-verification register, and known-issues context to preserve the specification without claiming implemented behavior or successful site tests.
- Updated repository, Copilot, and custom-agent guidance to use `PRODUCT_SPEC.md` as the functional acceptance-criteria reference.

### Not implemented or verified

- No application functionality, site parser, or Android build/test was implemented or run as part of recording the specification.

## 2026-11-15 — Technical architecture plan

### Added

- Detailed `ARCHITECTURE.md` planning package/module boundaries, Room entities and DAOs, repositories, ViewModels, Compose screens/navigation, site discovery, independent parsers, WorkManager, notifications, reading history, tests, and build strategy.
- Static-first JavaScript-content handling: document OkHttp/Jsoup limits, disallow bypassing site protections, and reserve any future WebView rendering for a reviewed, constrained foreground flow; dynamic-only sources remain an explicit error for automatic background checks.

### Changed

- Updated `PROJECT_STATUS.md` to mark the technical plan complete while leaving Android project scaffolding, implementation, tests, and builds pending.

### Not implemented or verified

- No application modules, Kotlin/Room/Compose code, parser, worker, notification, test, or build were created or executed as part of this planning task.

## 2026-11-15 — Initial Android project scaffold

### Added

- Multi-module Gradle Kotlin DSL setup with an Android app, domain/data modules, parser API/engine, and a site-adapter module.
- Initial Android app shell: application class, MainActivity, Material 3 theme, one Navigation Compose destination, an empty library screen, and a ViewModel.
- Room schema v1 entities and DAOs for the local library, chapters, read state/history, parser configuration, monitoring state, and check attempts.
- Initial Room-backed library repository, DataStore layout-preference repository, parser contracts, and confidence-ordered parser registry.
- A focused JVM test for parser-candidate ordering and no-match behavior.

### Changed

- Updated the README, architecture, and project status to distinguish implemented scaffolding from planned product functionality.
- Configured Kotlin 2.1.21, AGP 8.10.1, Gradle 8.11.1, JDK 17, `minSdk` 26, and SDK 35; the initial build with this combination succeeded.

### Verification

- Passed `gradlew.bat :core:parser-engine:test :app:testDebugUnitTest :app:assembleDebug --stacktrace`; a forced test rerun also passed. The two parser registry tests and one ViewModel error-state test had no failures or errors.
- Generated `app/build/outputs/apk/debug/app-debug.apk`. It was not installed or exercised on a device/emulator; no site has been tested or declared compatible.

### Still pending

- Manga registration, site adapters, parsing/discovery workflows, monitoring workers, notifications, and end-to-end reading-history actions.

## 2026-11-15 — Room persistence and reading-state workflows

### Added

- Room schema v2 with manga, chapter, reading-state, reading-history, site-configuration, monitoring-settings, and check-attempt persistence.
- Non-destructive v1-to-v2 migration that renames the existing configuration and monitoring tables and adds a chapter ordering index.
- Repository workflows for idempotent chapter reconciliation, unread counts, site configuration, per-manga monitoring, and check attempts.
- Explicit read/unread transitions that record history in the same transaction. New chapters begin unread; passive chapter observation and metadata refresh do not change existing read state.
- A validated snapshot boundary that rejects incomplete parser results and prevents an empty valid refresh from deleting stored chapters.
- Seven Room/repository tests covering the read-state invariants, persistence, relations, incomplete parsing, and v1-to-v2 data preservation.

### Verification

- Passed: `gradlew.bat --rerun-tasks :core:data:testDebugUnitTest :app:testDebugUnitTest :core:parser-engine:test :app:assembleDebug --stacktrace --no-daemon` (**BUILD SUCCESSFUL**).
- All 10 JVM tests passed: 7 data/repository, 1 app ViewModel, and 2 parser-registry tests.
- Room schema v2 was exported and the debug APK was assembled. No emulator/device or live-site test was performed.

### Still pending

- Connect the repository workflows to complete user-facing manga registration, library/detail, monitoring, and notification flows.

## 2026-11-15 — Site discovery and static parsing foundation

### Added

- Parser document/preview models, confidence-ordered discovery, generic HTML/Open Graph/JSON-LD extraction, Schema.org `ItemList` validation, WordPress hints, and dynamic-shell detection.
- A HiveToons Article adapter based only on the metadata observed in the supplied Eleceed sample; sanitized fixture tests confirm its partial result.
- Manual per-host CSS/RE2/J configuration, validation, preview/test, JSON persistence, and a Compose discovery screen reachable from the library.
- OkHttp HTML fetching with public-address validation, pinned DNS results, strict redirect rules, bounded response size, timeouts, and explicit error classifications.
- Sanitized fixtures and offline tests for HiveToons and Imperio da Britannia, fetcher behavior, and configuration persistence gating.

### Changed

- Added the parser API as a direct app dependency because UI/ViewModel code consumes its public result types.
- Corrected invalid regex handling to report configuration errors rather than throwing during validation.
- Updated project status, architecture, README, known limitations, and site evidence. Neither sample is declared fully compatible; the Mairimashita sample remains untested after DNS resolution failed.

### Verification

- Passed: `gradlew.bat --rerun-tasks :core:parser-engine:test :core:data:testDebugUnitTest :parsers:site-adapters:test :app:testDebugUnitTest :app:assembleDebug --no-daemon`.
- 26 JVM tests passed across parser engine, data/network, site adapters, and app ViewModels; debug APK assembly succeeded.
- No emulator/device run or live end-to-end app/site integration test was performed.

## 2026-11-15 — Initial Manga Tracker UI workflows

### Added

- Responsive library list/grid presentation with a persisted DataStore layout preference, asynchronous Coil cover loading, unread/latest-chapter summaries, verification time, and monitoring state.
- Manga registration from a chapter URL, gated on a successful parse with an identified title/series/current chapter and a complete chapter list; registration seeds the local Room repository and detects an already tracked series.
- Manga details and chapter list, with independent open and explicit mark-read/mark-unread actions, unread count, monitoring preference, and a manual refresh action.
- Settings screen for the saved library layout and site discovery/configuration entry point.
- Chapter-label mapping for numbered, decimal, special, and extra chapters; added registration, incomplete-refresh, and mapper tests.

### Changed

- Manual refresh now persists only a complete successful parser snapshot and records failed/incomplete checks without interpreting them as an empty list.
- Updated README, project status, architecture, and known issues to distinguish the implemented UI from pending background scheduling and notifications.

### Verification

- Passed: `gradlew.bat --rerun-tasks :core:parser-engine:test :core:data:testDebugUnitTest :parsers:site-adapters:test :app:testDebugUnitTest :app:assembleDebug --no-daemon` (**BUILD SUCCESSFUL**).
- 30 JVM tests passed: 10 parser engine, 13 data/network, 2 site adapters, and 5 app ViewModels. Debug APK assembled successfully; no emulator/device run was performed.
- Validation used temporary JDK 17, Android SDK Platform 35, and Build Tools 35.0.0.

### Pending at the end of the UI milestone

- WorkManager scheduling/cancellation, periodic checks, and notification delivery/actions remained for the next implementation milestone.
- No site is declared fully compatible; static parsing limits and fixture evidence remain documented in `SUPPORTED_SITES.md`.

## 2026-11-15 — WorkManager monitoring implementation

### Added

- A unique one-hour periodic WorkManager dispatch that queues unique checks for enabled manga, using connected-network and battery-not-low constraints.
- Per-manga pause/resume integration, automatic check enqueueing after registration, retryable transient failure handling, exponential backoff, and diagnostic worker logs.
- A shared check coordinator for manual and background refresh, with per-manga serialization, a two-second in-process same-host request interval, persisted check outcomes, and complete-snapshot-only reconciliation.
- Tests for coordinator failure safety, retryable network classification, idempotent chapter discovery, pause during a check, and WorkManager unique scheduling/constraints/cancellation.

### Changed

- Newly registered manga now start with monitoring enabled so automatic checking begins without a separate setup action.
- UI and project documentation now state that Android may defer WorkManager runs and that one hour is not an exact execution guarantee.

### Verification

- Passed: `gradlew.bat --rerun-tasks :core:data:testDebugUnitTest :app:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:assembleDebug --no-daemon` (**BUILD SUCCESSFUL**).
- **36 JVM tests passed** across parser engine (10), data/network and Room (15), site adapters (2), and app (9), with zero failures, errors, or skipped tests. The debug APK assembled successfully; no emulator/device run was performed.

### Still pending

- Notification channel and chapter notification actions.
- Device/emulator validation, Compose/instrumented tests, and full site compatibility.

## 2026-11-15 — Chapter notifications

### Added

- Stable Android notification channel and a user-initiated Settings flow to request Android 13+ `POST_NOTIFICATIONS` permission and open the system's app-notification settings.
- Grouped per-chapter notifications with original cover art in an expandable BigPictureStyle when safely downloaded, and text-only fallback when the image is absent or unavailable.
- Separate immutable PendingIntents to open the validated chapter URL and to mark the chapter read through a non-exported receiver and the existing Room read/history transaction.
- Idempotent persistence of the time a notification was successfully posted. Notification delivery is connected to both manual and WorkManager-discovered chapters.
- Bounded public-host image fetching with pinned DNS, same-host redirects, image content-type checks, and response size limits.
- Tests for notification actions/PendingIntent payloads and flags, Android 8 notification channels, Android 13 permission denial, grouping, successful delivery wiring, and persistent read/notification state.
- Enabled Android resources in app unit tests for Robolectric notification channel/string checks and kept the WorkManager test on a neutral Application.

### Verification

- Passed: `gradlew.bat --rerun-tasks :core:data:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --no-daemon` — 19 `:core:data` tests and 15 `:app` tests passed with zero failures, errors, or skipped tests; the debug APK assembled successfully.
- Notification permission prompts, grouping, and chapter opening have not been exercised on an emulator or device.

### Still pending

- Device/emulator validation of permission prompts, notification rendering/grouping, and external chapter opening.
- Compose/instrumented tests and full site compatibility.

## 2026-11-15 — Comprehensive audit and corrective pass

### Changed

- Preserved already-known chapter publication dates when a refresh omits the date, and added a numeric tie-breaker for chapters sharing timestamps.
- Bounded JSON-LD script/aggregate size, nesting depth, and structure count; only treat an `ItemList` as complete when its declared count matches the valid unique entries.
- Corrected public IPv4/IPv6 address filtering and added bounded image HTTP handling. The app-wide Coil loader now uses the public-host-validated image client; tests cover disallowed hosts/ports, redirects, and response size.
- Invalidated/cancelled stale site-analysis and manual-test jobs after URL/configuration changes, and added a deterministic ViewModel race test.
- Exposed the last monitoring outcome in library and detail screens. Added the application launcher icon from the existing project artwork, pluralized notification grouping text, and removed impossible API guards under `minSdk 26`.
- Handled notification-summary `SecurityException` explicitly, fixing the permission-related lint failure found in the initial audit build.
- Replaced a deprecated Bundle accessor in the notification test.

### Verification

- Passed: `gradlew.bat --no-daemon --rerun-tasks build` (**BUILD SUCCESSFUL**, 230 actionable tasks), including debug/release build tasks, unit tests, and lint.
- Passed JVM tests: `:app` 16 tests per debug/release variant; `:core:data` 25 tests per debug/release variant; `:core:parser-engine` 12; `:parsers:site-adapters` 2. Zero failures/errors/skips (55 unique test cases; 96 executions including both app/data variants).
- After the final test-only Bundle accessor change, `:app:testDebugUnitTest` and `:app:testReleaseUnitTest` were rerun successfully (16 tests each).
- Lint has no remaining app findings other than 18 non-blocking Gradle/AGP/dependency-version recommendations; `:core:data` reports no lint issues. Two native libraries could not be stripped and were packaged unstripped.
- Debug APK and unsigned release APK were generated. No instrumented test source set or connected Android device was available; no APK/device or live-site test was performed.

### Remaining limitations

- WorkManager timing remains approximate; no site is fully compatible; JavaScript-rendered and potentially paginated chapter lists remain unverified.
- Coordinator mutex/throttle maps have no eviction policy; memory/battery impact has not been profiled.
- Notification behavior, API 26 runtime behavior, and UI interaction still need emulator/device validation. Release signing/distribution remains unconfigured.
