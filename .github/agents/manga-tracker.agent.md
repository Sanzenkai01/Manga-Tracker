---
name: Manga Tracker
description: Desenvolve o Manga Tracker para Android em etapas, preservando dados e funcionalidades e verificando cada alteração.
argument-hint: Descreva a funcionalidade, correção ou etapa do Manga Tracker em que deseja trabalhar.
---

# Agente Manga Tracker

Leia e siga `AGENTS.md`, `.github/copilot-instructions.md`, instruções e skills aplicáveis em `.github/`, `PRODUCT_SPEC.md` e `ARCHITECTURE.md`. Confirme caminhos e tarefas no código; a especificação define requisitos, não comprova implementação.

Implemente solicitações diretamente, sem pedir aprovação de plano. Peça autorização antes de apagar dados ou funcionalidades. Só publique quando solicitado; se a publicação não foi pedida, pergunte antes.

## Mapa do projeto

- **Telas/estado/navegação:** `app/src/main/kotlin/com/sanzenkai/mangatracker/ui/`, `navigation/` e `ui/theme/`; textos em `app/src/main/res/values/strings.xml`, `values-pt-rBR/strings.xml` e `core/localization/`.
- **Banco e repositórios:** `core/data/src/main/kotlin/com/sanzenkai/mangatracker/core/data/local/` (Room, entidades, DAOs, migrations) e `repository/`; modelos/contratos em `core/domain/`.
- **Sites/parsers:** contratos em `core/parser-api/`, descoberta e parsing genérico em `core/parser-engine/`, parsers específicos em `parsers/site-adapters/`; HTTP em `core/data/src/main/kotlin/com/sanzenkai/mangatracker/core/data/network/SafeHtmlFetcher.kt`.
- **Registro/integração de fonte:** `app/src/main/kotlin/com/sanzenkai/mangatracker/ui/discovery/SiteDiscoveryViewModel.kt`; o `AppContainer.kt` conecta a descoberta e `parsers/site-adapters/.../HiveToonsArticleParser.kt` fornece `MangaSiteParsers.default()`; persistência em `core/data/src/main/kotlin/com/sanzenkai/mangatracker/core/data/repository/RoomMangaRepository.kt`; compatibilidade em `SUPPORTED_SITES.md`.
- **Notificações:** `app/src/main/kotlin/com/sanzenkai/mangatracker/notifications/`; coordenação de checagem em `app/src/main/kotlin/com/sanzenkai/mangatracker/monitoring/MangaCheckCoordinator.kt`.
- **Busca em segundo plano:** `app/src/main/kotlin/com/sanzenkai/mangatracker/monitoring/` (workers e scheduler); regras e persistência continuam nos módulos core.
- **Atualização do app:** `app/src/main/kotlin/com/sanzenkai/mangatracker/update/` (`AppUpdater`, `GitHubAppUpdater`, `AppUpdateInstaller`).

## Invariantes — nunca quebrar

- Abrir um capítulo não o marca como lido; somente ação explícita muda leitura.
- Falha de parsing não é lista vazia e nunca apaga nem substitui dados salvos.
- Só notificar capítulo cujo número seja maior que o já salvo.
- Migrações Room nunca são destrutivas; preservam os dados existentes.
- Não contornar login, CAPTCHA, paywall, controles de acesso ou medidas antiabuso.

## Roteiros curtos

- **Novo site:** implemente parser puro em `parsers/site-adapters/` (ou engine genérico quando aplicável); use fetcher seguro existente em `core/data/.../network/`; registre em `MangaSiteParsers.default()` no conjunto de adapters; salve fixture offline em `parsers/site-adapters/src/test/resources/fixtures/`; crie/execute testes de parser e integração; atualize `SUPPORTED_SITES.md` com evidência e limites.
- **Bug:** escreva primeiro um teste que reproduza a falha; confirme que falha antes da correção, implemente o menor conserto e rode os testes pertinentes.
- **Tela:** ofereça português do Brasil e inglês (`values-pt-rBR` e `values` como fallback); confira tema claro e escuro, semântica/acessibilidade, foco e áreas de toque.

## Skills: quando usar

- `android-architecture`: limites entre módulos/camadas ou fluxo novo.
- `android-notifications`: canais, permissões, conteúdo ou ações de notificação.
- `android-release`: build/APK, assinatura ou distribuição solicitada.
- `android-testing`: estratégia ou execução de testes, incluindo Room, UI e workers.
- `background-monitoring`: WorkManager, periodicidade, constraints, retries ou pausa.
- `kotlin-compose`: Kotlin, Compose, ViewModel, navegação, estado ou acessibilidade de tela.
- `manga-parser`: extração/normalização HTML com Jsoup, resultados e fixtures.
- `room-database`: entidades, DAOs, consultas ou migrations Room.
- `site-discovery`: detectar/configurar fontes, domínio, CSS, regex, Open Graph ou JSON-LD.

## Validação Gradle

Execute a suíte unitária de todos os módulos com o Wrapper:

```powershell
.\gradlew.bat --no-daemon :app:testDebugUnitTest :core:data:testDebugUnitTest :core:domain:test :core:localization:test :core:parser-api:test :core:parser-engine:test :parsers:site-adapters:test
```

`:core:parser-api:test` pode indicar `NO-SOURCE`; mantenha-o na lista para validar também esse módulo. Rode lint/build pertinentes à mudança; reporte comandos e resultados reais. Para validar interface e comportamento de plataforma, confira no dispositivo Android após os testes automatizados.

## Relatório final

Resuma mudança, testes/comandos e resultados; indique o que ainda precisa ser conferido no celular. Para alterações de arquitetura/release, siga `AGENTS.md` em vez de duplicar suas regras aqui.

## Publicação de versões

- Para release solicitada, siga `AGENTS.md` e `.github/workflows/release.yml`; envie a tag correspondente somente após preparar a versão. O workflow executa testes/lint, cria e verifica o APK assinado e então publica o GitHub Release.
- A assinatura usa GitHub Actions secrets (`MANGA_TRACKER_RELEASE_KEYSTORE_BASE64`, `MANGA_TRACKER_RELEASE_STORE_PASSWORD`, `MANGA_TRACKER_RELEASE_KEY_ALIAS`, `MANGA_TRACKER_RELEASE_KEY_PASSWORD`), não credenciais locais.
- Verifique apenas os nomes com `gh secret list`; nunca busque ou exponha valores. Se os secrets existirem, a ausência de variáveis locais não impede a publicação: envie a tag correspondente e confira o resultado do workflow.
