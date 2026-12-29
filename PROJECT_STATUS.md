# Status do projeto

## Estado atual

- Versão no código: `0.3.5` (`versionCode` 14), conforme `app/build.gradle.kts`.
- Última release publicada: `v0.3.4`. A versão `0.3.5` está no código, mas não foi publicada; esta sequência de manutenção não altera versão nem publica release.
- O Manga Tracker é um app Android local-first com interface Jetpack Compose, persistência Room, preferências locais e buscas adiáveis por WorkManager.
- Cadastro e acompanhamento de mangás, histórico de leitura, backup JSON mesclado sem apagar registros, notificações de capítulos e atualização do app estão implementados.
- A descoberta combina parsing estático, configuração manual e adaptadores específicos para os sites descritos em [SUPPORTED_SITES.md](./SUPPORTED_SITES.md). A compatibilidade ao vivo não é garantida; falhas ou janelas incompletas preservam os dados locais.
- As buscas automáticas respeitam o intervalo salvo, limites de repetição e decisões do Android; WorkManager não garante execução em horário exato. Falhas de rede e parsing não limpam capítulos.
- O CI e o workflow de release executam também `:core:domain:test`, que cobre as regras de acompanhamento.

## Validação desta manutenção

- Passou: `.\gradlew.bat :core:domain:test :core:localization:test :core:data:testDebugUnitTest :core:parser-engine:test :parsers:site-adapters:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Passou: `git diff --check`.
- Instalação, notificações, temas e idiomas ainda precisam de conferência em um celular ou emulador; `adb` não está disponível neste ambiente.
- Histórico de versões, alterações e releases: [CHANGELOG.md](./CHANGELOG.md).
