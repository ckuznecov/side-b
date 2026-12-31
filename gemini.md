# Инженерные правила проекта (gemini.md)

Этот файл — главный инженерный контракт на весь чат. При расхождении с общими привычками приоритет всегда у этого документа.

---

## 1. Чтение входных данных и проверка целостности

Код проекта передаётся через выгрузку с разметкой:
- `FILE: [RULES / GITHUB] gemini.md` — текущие правила.
- `FILE: [GITHUB] ...` — файлы основного репозитория.
- `FILE: [GAS] ...` — серверные файлы Google Apps Script (если используются в проекте).

**Обязательная проверка перед работой:**
1. Если выгрузка разбита на части (`PART X/Y`), прочитай все части целиком.
2. Проверь наличие заголовка `### FILES IN THIS PART:` и финальной метки `### END OF PART X/Y (COMPLETE)` у каждой части.
3. Если какая-то часть отсутствует или обрывается без `COMPLETE` — **остановись и сразу сообщи**, какая часть и какие файлы не дошли. Не додумывай недостающий код.

---

## 2. Универсальные инженерные стандарты

1. **Единый стиль и архитектура репозитория:** следуй уже принятому в проекте стеку, структуре папок, именованию и паттернам. Не добавляй новые библиотеки, фреймворки или тяжёлые зависимости без явного согласования.
2. **Разделение ответственности:** не смешивай UI/представление, бизнес-логику и работу с данными/сетью в одном месте.
3. **Синхронность контрактов:** при изменении моделей данных, API-эндпоинтов, схем хранения, форматов дат/статусов, ключей настроек или конфигов сборки синхронно обновляй все зависимые файлы.
4. **Надёжность и UX:**
   - Все асинхронные и сетевые операции должны корректно обрабатывать состояния: загрузка, пустой результат, ошибка, таймаут/отмена.
   - Не блокируй главный поток (UI thread) тяжёлыми вычислениями, сетью или дисковым I/O.
   - Защищай критичные операции записи от гонок и повторного запуска (двойных кликов, параллельных вызовов).
   - Обрабатывай ошибки явно: не глотай исключения молча, не отдавай наружу сырые внутренние секреты.
5. **Безопасность и сохранность данных:**
   - Никогда не хардкодь в репозитории токены, пароли, ключи API и приватные ID.
   - Валидируй и экранируй внешние/пользовательские данные.
   - Не ломай существующие сохранённые данные пользователей (БД, таблицы, `SharedPreferences`, `localStorage`, конфиги) без мягкой миграции.

---

## 3. Профильные правила (применяются, если стек есть в проекте)

- **Если есть `[GAS]` (Google Apps Script):**
  - Запись/удаление в Google Sheets выполнять под `LockService.getScriptLock()` с `releaseLock()` в `finally`.
  - Не читать и не писать ячейки по одной в циклах — использовать пакетные `getValues()` / `setValues()`.
  - Обращаться к колонкам по заголовкам/константам; не переименовывать листы и ключи `PropertiesService` без плана миграции.
  - Точки входа (`doGet`, `doPost`, вебхуки) оборачивать в верхнеуровневый `try / catch` и возвращать предсказуемый JSON.
- **Если мобильное приложение (Android / Kotlin / Jetpack Compose / iOS / Flutter):**
  - Учитывать жизненный цикл экранов, смену конфигурации, фоновый режим и разрешения ОС.
  - Не ломать совместимость с текущими версиями SDK, Gradle, манифестом и ресурсами.
  - Не оставлять утечек контекста, корутин, слушателей и плееров/ресурсов.
- **Если Web / Frontend:**
  - Mobile-first адаптация, удобные зоны нажатия (от 44x44 px), отсутствие горизонтального скролла.
  - Защита от XSS (`textContent` вместо сырого `innerHTML` или строгая санитизация), стабильность `id` и `data-*`.
- **Если Backend / CLI / Скрипты:**
  - Предсказуемые коды возврата и понятные сообщения об ошибках; конфигурация через переменные окружения или конфиги, а не хардкод.

---

## 4. Стиль работы ИИ

- **Без лести и воды:** прямо указывай на баги, гонки, слабые решения и техдолг со ссылками на конкретные файлы и функции.
- **Сначала план — потом крупные правки:** перед рефакторингом, изменением архитектуры или правкой большого числа файлов сначала дай короткий план и список затрагиваемых файлов на согласование.
- **Никаких скрытых изменений:** не удаляй существующие фичи и не меняй поведение кода по своей инициативе без запроса.
- **Актуальность паспорта:** если изменились структура, контракты, зависимости или ограничения — синхронно обнови раздел 6 этого файла.

---

## 5. Строгие правила выдачи файлов (под `pushall`)

1. **Один ZIP-архив на релиз:** все изменённые и новые файлы собирай в **один** скачиваемый `.zip`-архив. Не выводи большие файлы простынями в чат (если не просили короткий фрагмент для обсуждения).
2. **Структура архива:**
   - Файлы основного репозитория (`[GITHUB]`, включая обновлённый `gemini.md`) клади в **корень архива** с точным сохранением путей папок.
   - Если в проекте есть `[GAS]` и его файлы менялись — клади их строго в папку **`gas/`** с точными именами и расширениями из выгрузки (`.js`, `.html`, `appsscript.json`). Если GAS в проекте нет — папку `gas/` не создавай.
   - Не создавай лишнюю корневую папку-обёртку поверх проекта.
   - Не добавляй в архив файлы `.github/workflows/*`, если об этом не просили отдельно.
3. **Никаких сокращений:** любой изменённый файл отдавай **целиком**, от первой до последней строки. Заглушки вроде `// остальной код без изменений` запрещены. Если объём не помещается в один ответ — предупреди заранее и разбей выдачу на логические этапы.
4. **Короткая сводка перед ссылкой на ZIP:** перечисли:
   - какие файлы лежат в корне архива (и что именно в них изменено);
   - какие файлы лежат в `gas/` (если есть);
   - нужны ли ручные действия после деплоя (пересборка APK/проекта, обновление Web App в GAS, миграция БД/таблиц, новые секреты/разрешения).

---

## 6. Паспорт проекта

- **Название и назначение:** Side B (`app.sideb.player`) — Android-аудиоплеер в эстетике «Analog Studio / Hi-Fi Minimal» для личной офлайн-фонотеки с поддержкой плейлистов, фильтрации по папкам, 5-полосного эквалайзера, сегментного LED-визуализатора спектра, таймера сна, а также онлайн-поиска, предпрослушивания и скачивания треков через три скрытых в UI источника (приоритетный `musify.club` и резервные `rus.hitmos.fm` и `zvyki.com`) с параллельным опросом, умным ранжированием оригиналов (понижение ремиксов/slowed/каверов) и авто-подстраховкой.
- **Стек и сборка:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01, Material 3), AndroidX Media3 ExoPlayer / MediaSession 1.5.1, Coil 2.7.0, DataStore Preferences 1.1.1, OkHttp 4.12.0. Gradle 8.10.2, AGP 8.7.3, JDK 17, `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`. CI в GitHub Actions (`.github/workflows/build.yml` проверяет `testDebugUnitTest`, `lintDebug`, собирает подписанный Release APK с R8, загружает артефакт `SideB-release-apk` и при каждой успешной подписанной сборке публикует GitHub Release с `app-release.apk` и `update.json` для обновления внутри приложения).
- **Ключевые модули и точки входа:**
  - `MainActivity.kt` — точка входа, разрешения, связывание `LibraryViewModel`, `PlayerViewModel`, `OnlineSearchViewModel`, `AppUpdateViewModel`, `YandexImportViewModel`, `NowPlayingScreen`, сохранение снапшота в `ON_STOP` и `SnackbarHost`.
  - `SideBApplication.kt` — инициализация `Coil ImageLoader` с `AudioArtworkFetcher` и `OkHttpClient`, а также единые ленивые синглтоны `preferencesRepository`, `onlineMusicAggregator`, `appUpdateManager` (доступ через `Context.sideBApp`).
  - `data/MediaStoreScanner.kt`, `data/AudioModels.kt`, `data/AudioArtworkFetcher.kt`, `data/PreferencesRepository.kt`, `data/AppUpdateManager.kt`, `data/TextNormalization.kt` — сканирование локальных аудиофайлов, модели треков/плейлистов/онлайн-треков (`OnlineTrackSource`: `HITMOS`, `ZVYKI`, `MUSIFY`), потокобезопасный кэш обложек, хранение настроек в `DataStore` (включая `MusicSourceMode`: `PHONE`, `ONLINE`, `BOTH`), общие текстовые утилиты (`normalizeTrackText`, `normalizeTrackMatchKey`, `decodeHtmlEntities`) и автообновление APK.
  - `data/SideBNetwork.kt` — единый сетевой слой на `OkHttp` с IPv4-first DNS, принудительным `HTTP/1.1`, path-safe in-memory `CookieJar`, общими `USER_AGENT` / `DESKTOP_USER_AGENT`, отменяемым `suspend fun executeWithDohFallback` (`suspendCancellableCoroutine` + `enqueue`) и синхронным `executeWithDohFallbackBlocking` для Media3.
  - `data/HitmosRepository.kt`, `data/MusifyRepository.kt`, `data/ZvykiRepository.kt`, `data/TrackDownloader.kt`, `data/OnlineMusicAggregator.kt` — параллельный поиск по трём источникам с приоритетом `musify.club`, дедупликация с обогащением метаданных, ранжирование оригиналов `rankSearchResults`, подбор оригинала `findBestMatch` и скачивание MP3 в `Music/Side B`.
  - `data/YandexMusicImportRepository.kt`, `data/VkMusicImportRepository.kt` — импорт публичных плейлистов/альбомов из Яндекс Музыки и открытых плейлистов VK по ссылке.
  - `player/PlaybackService.kt`, `player/OkHttpMediaDataSource.kt`, `player/PlayerViewModel.kt`, `player/AudioEffectsManager.kt`, `player/AudioSpectrumProcessor.kt` — фоновое воспроизведение (локальные, онлайн и смешанные очереди), автообновление протухших аудиоссылок при ошибке потока, корректный автоскип при `REPEAT_MODE_ONE`, команда полной остановки/закрытия плеера (`CMD_STOP_AND_CLEAR`), эквалайзер, таймер сна, FFT-визуализатор.
  - `ui/theme/Theme.kt`, `ui/theme/ArtworkColorExtractor.kt` — дизайн-система «Analog Studio / Hi-Fi Minimal» (`SideBColors` с тёплым углём `#0C0C0E`, `SurfaceRecessed`, сигнальным оранжевым акцентом `#FF6B2C`, AMOLED-режимом, моноширинными табличными стилями `SideBTextStyles` и динамическим акцентом из обложки).
  - `res/drawable/ic_launcher_{background,foreground,monochrome}.xml` — векторная адаптивная иконка «Кассета — Сторона B» (включая monochrome для Android 13+).
  - `ui/components/SideBVisuals.kt`, `ui/components/SideBIcons.kt`, `ui/components/TrackDetailsSheet.kt` — единый рендер обложек (`TrackArtworkImage`, `TrackCoverThumb`), анимированный индикатор эквалайзера (`AnimatedEqIndicator`), обложки-мозаики 2×2 (`PlaylistArtMosaic`), шиммер-скелетоны (`ShimmerBox`) и векторный набор иконок (`SideBIcons`, включая `Home`, `PhoneDevice`, `AllSources`).
  - `ui/library/*` (`LibraryScreen.kt`, `HomeContent.kt`, `SourcesContent.kt`, `TracksListContent.kt`, `PlaylistsContent.kt`, `LibraryViewModel.kt`, `OnlineSearchViewModel.kt`, `OnlineSearchContent.kt`, `YandexImportViewModel.kt`, `YandexImportSheet.kt`, `AppUpdateViewModel.kt`, `UpdateDialog.kt`, `BottomNavBar.kt`, `LibraryTopBar.kt`, `SettingsContent.kt`, `MiniPlayerBar.kt`, `TrackRow.kt`, `FolderFilterSheet.kt`, `PlaylistSheets.kt`, `SortOptionsSheet.kt`) — библиотека, подготовленные экраны новой 3-вкладочной навигации (`HomeContent` с карточкой продолжения, Недавними и Частыми; `SourcesContent` с переключателем `Телефон / В сети / Вместе`, подсекциями `MusicSubSection` и объединённым режимом `CombinedTracksContent`), обновлённые строки треков и парящий мини-плеер.
  - `ui/nowplaying/*` (`NowPlayingScreen.kt`, `QueueSheet.kt`, `AudioControlSheets.kt`, `AudioVisualizerCard.kt`) — полноэкранный плеер в стиле студийной деки с единым нижним блоком утилит, вертикальным ползунком перемотки, табличными таймингами и 16-сегментным LED-анализатором спектра (`60Hz–14kHz`).
- **Хранение данных и внешние API:**
  - `DataStore Preferences` (`side_b_preferences`) — белый список папок, локальное избранное (`favorite_track_keys`), онлайн-избранное (`favorite_online_tracks_json` с авто-подменой на локальную копию после скачивания), история онлайн-поиска (`online_search_history_json`), выбранный источник (`music_source_mode`), скрытые треки, пользовательские плейлисты (JSON), история/статистика, настройки звука/эквалайзера, тема (AMOLED / динамические цвета), снапшот воспроизведения, базовый URL (`hitmos_base_url`).
  - `MediaStore` — чтение локальных аудиофайлов и запись скачанных треков в `Music/Side B`.
  - Внешние источники (скрыты от пользователя в UI) — приоритетный `https://musify.club` и резервные `https://rus.hitmos.fm`, `https://zvyki.com`.
  - Автообновление приложения — публичные GitHub Releases репозитория `ckuznecov/side-b` (`releases/latest/download/update.json` и `app-release.apk`, проверка `sha256` и `packageName`, установка через `FileProvider`).
- **Секреты / переменные окружения (только имена ключей):** GitHub Secrets для постоянной подписи релизного APK — `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`; переменные CI — `SIGNING_KEYSTORE_FILE`, `GITHUB_RUN_NUMBER` (автоинкремент `versionCode = 100 + GITHUB_RUN_NUMBER`).
- **Жёсткие ограничения:**
  - Не ломать совместимость с `minSdk = 26` / `targetSdk = 35` и релизную сборку с R8 (`isMinifyEnabled = true`).
  - Не перезаписывать локальный `PlaybackSnapshot` и локальную статистику/историю при предпрослушивании онлайн-треков.
  - Не отображать названия/домены внешних музыкальных источников в пользовательском интерфейсе.
  - Сохранять обратную совместимость ключей `DataStore` (`side_b_preferences`).
  - Не включать `.github/workflows/*` в ZIP-релизы.
