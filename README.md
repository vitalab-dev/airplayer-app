# AirPlayer

Офлайн-аудиоплеер для Android на **Kotlin**, **Jetpack Compose** и **Material 3** с неоморфным интерфейсом.

- **100% офлайн** — без разрешения на интернет (`INTERNET` отсутствует), без рекламы, трекеров и аналитики
- **Аудиодвижок** — AndroidX Media3 (ExoPlayer) и фоновый `MediaSessionService` (управление из шторки, с экрана блокировки, гарнитуры и Bluetooth)
- **Медиатека** — автосканирование MediaStore + выбор произвольных папок и SD-карт через SAF
- **Форматы** — MP3, FLAC, WAV, OGG, M4A, AAC, OPUS, WMA, ALAC (`audio/*`, `application/ogg`)
- **Звук** — 5-полосный биполярный эквалайзер (±12 dB), 5 пресетов («Рок», «Поп», «Джаз», «Классика», «Электро») со сбросом, переключатели «Бас» (`BassBoost`) и «Бас +» (`LoudnessEnhancer`)
- **Очередь и таймер сна** — повтор очереди/одного трека, перемешивание с сохранением состояния; таймер сна на 15, 30, 45, 60 минут или «До конца трека»
- **Резервные копии** — экспорт и импорт плейлистов, избранного и настроек в `airplayer_backup.json` через SAF
- **Виджет рабочего стола** — адаптивные размеры 4×1 (с прогресс-баром), 4×2 и 4×3 (с обложкой и управлением)
- **Интерфейс** — светлая, тёмная и системная темы, вращающийся виниловый диск с обложкой, скраббер-волна, шрифты Manrope, Inter и JetBrains Mono

## Скриншоты

### Светлая тема

<p align="center">
  <img src="screenshots/01-folders-light.jpg" width="31%" alt="Папки — светлая тема" />
  <img src="screenshots/02-player-light.jpg" width="31%" alt="Плеер — светлая тема" />
  <img src="screenshots/03-list-light.jpg" width="31%" alt="Список — светлая тема" />
</p>

### Тёмная тема

<p align="center">
  <img src="screenshots/04-folders-dark.jpg" width="31%" alt="Папки — тёмная тема" />
  <img src="screenshots/05-player-dark.jpg" width="31%" alt="Плеер — тёмная тема" />
  <img src="screenshots/06-list-dark.jpg" width="31%" alt="Список — тёмная тема" />
</p>

## Установка и обновления

1. Скачай последний подписанный APK (`AirPlayer-v*.apk`) в разделе [Releases](https://github.com/vitalab-dev/airplayer-app/releases).
2. При желании проверь контрольную сумму по файлу `SHA256SUMS`.
3. Для автоматических обновлений можно добавить ссылку `https://github.com/vitalab-dev/airplayer-app` в **Obtainium**.

## Информация

- **Package ID:** `dev.vitalab.airplayer`
- **Минимальная версия Android:** Android 10 (API 29)
- **Политика конфиденциальности:** https://vitalab-dev.github.io/airplayer-privacy/
- **Разработчик:** `vitalab-dev` (`vitalab.dev@gmail.com`)
- **Лицензия:** MIT
