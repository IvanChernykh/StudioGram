# Devgram

Devgram — специализированный клиент Telegram для разработки и отладки ботов и мини-приложений. В Android-клиенте доступны вход и чаты Telegram, а в **Настройки → Инструменты Devgram** находится рабочий раздел для разработчика.

- **Мини-приложения** — собрать ссылку из имени бота, короткого имени приложения и параметра запуска. Открыть её в клиенте или скопировать.
- **Боты** — открыть чат с ботом по его имени. Команды управления открываются как черновики в официальном чате BotFather. Отправьте выбранную команду в чате.
- **MCP** — проверить Android-устройство и установленный клиент, открыть Devgram Lab, запустить Mini App тестового бота и проверить статус Bot API.

Devgram использует Telegram API и основан на [Telegram Android](https://github.com/TelegramMessenger/Telegram-Android). Базовый протокол и интерфейс чатов сохраняются из этого проекта. [TDLib](https://core.telegram.org/tdlib) входит в дерево зависимостей Telegram Android. [Условия Telegram API](https://core.telegram.org/api/terms).

## Установка

APK публикуются в [GitHub Releases](https://github.com/IvanChernykh/Devgram/releases). Пакет приложения — `dev.devgram.android`. Его можно устанавливать рядом с официальным клиентом.

## Сборка

Для сборки нужны JDK 21, Android SDK Platform 36, Build Tools 36.0.0, NDK 27.2.12479018 и CMake 3.22.1. Gradle использует версию из wrapper. Получите все зависимости на зафиксированных коммитах.

```sh
git clone --recurse-submodules https://github.com/IvanChernykh/Devgram.git
cd Devgram
git submodule update --init --recursive
```

Укажите `ANDROID_HOME` или путь `sdk.dir` в локальном `local.properties`. Перед сборкой, предназначенной для входа в Telegram, настройте `DEVGRAM_API_ID` и `DEVGRAM_API_HASH` для своего приложения. Публикуемый APK следует подписывать отдельным ключом приложения Devgram.

```sh
./gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone
```

На Windows вместо `./gradlew` можно запустить `java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain` с той же задачей. Для подписи задайте `DEVGRAM_SIGNING_FILE` и `DEVGRAM_SIGNING_PASSWORD`. Псевдоним в хранилище — `devgram`. `DEVGRAM_ANDROID_ABI` позволяет собрать APK для одной архитектуры. Поддерживаются `arm64-v8a`, `armeabi-v7a`, `x86` и `x86_64`. Для FCM сборка использует собственный `TMessagesProj_AppStandalone/src/standalone/google-services.json`, если он предоставлен.

## Инструменты на компьютере

Нужны Node.js 22 или новее и Android Platform Tools. Подключите устройство через USB или беспроводную отладку. Если устройств несколько, задайте `DEVGRAM_DEVICE`. Путь к ADB можно указать в `DEVGRAM_ADB`.

```sh
cd Tools/devgram-mcp
npm ci
npm test
npm run smoke
```

Для запуска MCP по stdio настройте команду `node` с абсолютным путём к `Tools/devgram-mcp/server.mjs` в вашем MCP-клиенте.

| Инструмент | Действие |
| --- | --- |
| `devgram_devices` | Показывает устройства и состояние подключения |
| `devgram_installation` | Проверяет наличие APK Devgram |
| `devgram_open_lab` | Открывает экран инструментов |
| `devgram_open_mini_app` | Открывает ссылку Mini App через клиент |
| `devgram_verify_mini_app` | Проверяет появление доступного текстового маркера внутри WebView тестового Mini App |
| `devgram_bot_status` | Показывает имя бота, наличие вебхука и ожидающие обновления |

`DEVGRAM_TEST_BOTS` — список имён собственных тестовых ботов через запятую. `DEVGRAM_BOT_TOKEN` передаётся серверу MCP через его окружение. Диагностика использует `getMe` и `getWebhookInfo` и возвращает состояние без адреса вебхука. Открытие ссылки проверяет, что Android принял запуск. Для проверки WebView требуется авторизация в Devgram и тестовый бот. Поместите в тестовую страницу доступный текстовый маркер, например `QA ready`, и передайте его в `devgram_verify_mini_app`. Инструмент вернёт результат проверки.

## Лицензия

Код распространяется под [GNU General Public License v2.0](LICENSE). Авторские уведомления и лицензии исходного проекта и его зависимостей сохраняются.
