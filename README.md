<div align="center">

# 🏙️ Городские услуги

**Заявки в городские службы · Android · учебный проект РУТ (МИИТ)**

[![CI](https://github.com/RegentX/city-services/actions/workflows/ci.yml/badge.svg?branch=coursework)](https://github.com/RegentX/city-services/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)

Житель выбирает услугу, отправляет заявку и следит за её выполнением.
Проект показывает переход от общего состояния и ServiceLocator к восьми модулям, ViewModel и очереди доставки.

[Материалы](#materials) · [Экраны](#screens) · [Запуск](#run) · [Архитектура](#architecture) · [Проверки](#checks)

</div>

<a id="materials"></a>
## 📚 Материалы курсовой

Актуальная версия находится в ветке **`coursework`**. Ссылки ниже ведут на файлы этой ветки.

| Материал | Что внутри |
|---|---|
| [📄 Отчёт Word](https://github.com/RegentX/city-services/blob/coursework/%D0%9A%D1%83%D1%80%D1%81%D0%BE%D0%B2%D0%B0%D1%8F_%D0%93%D0%BE%D1%80%D0%BE%D0%B4%D1%81%D0%BA%D0%B8%D0%B5_%D1%83%D1%81%D0%BB%D1%83%D0%B3%D0%B8_%D0%90%D1%82%D0%B0%D0%B2%D0%B8%D0%BD%D0%90%D0%92.docx?raw=true) | Редактируемая курсовая: исследование, дефекты, ADR, схемы и рассказ о реорганизации |
| [📕 Отчёт PDF](https://github.com/RegentX/city-services/blob/coursework/%D0%9A%D1%83%D1%80%D1%81%D0%BE%D0%B2%D0%B0%D1%8F_%D0%93%D0%BE%D1%80%D0%BE%D0%B4%D1%81%D0%BA%D0%B8%D0%B5_%D1%83%D1%81%D0%BB%D1%83%D0%B3%D0%B8_%D0%90%D1%82%D0%B0%D0%B2%D0%B8%D0%BD%D0%90%D0%92.pdf?raw=true) | Версия курсовой для чтения и печати |
| [🧭 Схемы архитектуры и их исходники](https://github.com/RegentX/city-services/blob/coursework/docs/diagrams/README.md) | Шесть схем в HTML, SVG и PNG. В том числе сравнение до и после и два сценария потери ответа |
| [🖼️ Руководство со снимками экранов](https://github.com/RegentX/city-services/blob/coursework/docs/guide.html) | Сценарии приложения и пояснения к реализации |

HTML-руководство нужно скачать вместе с папкой `docs/guide`, затем открыть `docs/guide.html` в браузере. После клонирования проекта все снимки будут доступны локально.

**Для знакомства с работой:** начните с PDF. Затем посмотрите [сравнение архитектуры](docs/diagrams/04-before-after.png), [старый сценарий отправки](docs/diagrams/05-sequence-before.png) и [новый сценарий](docs/diagrams/06-sequence-after.png). Обоснования решений находятся в [ADR](docs/adr/README.md).

<a id="screens"></a>
## 📱 Как выглядит приложение

<table>
<tr><th>Каталог услуг</th><th>История заявок</th><th>Уведомления</th></tr>
<tr>
<td align="center"><img src="docs/guide/05_catalog.png" width="230" alt="Каталог городских услуг"></td>
<td align="center"><img src="docs/guide/10_requests.png" width="230" alt="История заявок со статусами"></td>
<td align="center"><img src="docs/guide/12_notifications.png" width="230" alt="Уведомления об изменениях статусов"></td>
</tr>
</table>

## ✨ Что можно сделать

Пользователь входит в приложение, выбирает услугу из каталога и указывает адрес с комментарием. История показывает заявки и позволяет фильтровать их по статусу.

**Создана → Принята → В работе → Выполнена**

| Возможность | Как работает |
|---|---|
| 💾 Сохранение заявки | Room записывает заявку до отправки. Экран показывает «Ожидает отправки» |
| 🔁 Повтор доставки | WorkManager запускает отправку при наличии сети. Повтор использует тот же `clientRequestId` |
| 🚫 Отказ сервера | Заявка получает отметку «Отклонена» и причину отказа |
| 🔔 Обновление статусов | Опрос работает, пока приложение видно и есть незавершённые заявки. Кнопка «Обновить» запускает отдельный запрос |
| 👤 Разделение данных | Хранилища ограничивают заявки и уведомления текущим пользователем |
| 📦 Локальное хранение | Заявки и уведомления находятся в Room. Сеанс хранится в DataStore |

> **Демонстрационный сервер:** `FakeApi` работает внутри приложения. Он имитирует задержки, сбои и смену статусов. Внешний сервер не нужен. При этом WorkManager ждёт подключения устройства к сети. Ключи идемпотентности FakeApi хранит в памяти и теряет после перезапуска приложения.

<a id="run"></a>
## 🚀 Быстрый запуск

### Требования

| Инструмент | Версия |
|---|---|
| JDK | 21 |
| Android SDK | 37 |
| Устройство или эмулятор | Android 12 / API 31 и выше |
| Python для анализатора | 3.10+; CI использует 3.12 |

```bash
git clone --branch coursework https://github.com/RegentX/city-services.git
cd city-services
```

Откройте каталог проекта в Android Studio. Дождитесь синхронизации Gradle. Выберите устройство и нажмите **▶ Run**.

### Демо-доступ

| Логин | Пароль | Для чего |
|---|---|---|
| `RUT` | `RUT` | Основной сценарий |
| `user2` | `user2` | Проверка разделения данных |

Для проверки откройте каталог, выберите услугу и отправьте заявку с номером дома в адресе. Посмотрите историю и уведомления. Затем войдите под вторым пользователем и проверьте его список заявок.

<a id="architecture"></a>
## 🧩 Как устроен проект

![Восемь модулей проекта и зависимости между ними](docs/diagrams/03-modules.png)

Модули экранов используют доменный слой и общие элементы интерфейса. Они не подключают `:core:data` и не зависят друг от друга. Модуль `:app` собирает компоненты приложения.

| Модуль | Ответственность |
|---|---|
| `:app` | `AppGraph`, `UserGraph`, `SessionManager` и корень навигации |
| `:core:domain` | Модели, интерфейсы хранилищ, сценарии использования и правила статусов. Чистый Kotlin |
| `:core:data` | Room, DataStore, FakeApi, хранилища, очередь доставки и синхронизация. Точка сборки – `DataGraph` |
| `:core:designsystem` | Тема, общие компоненты, подписи статусов и тексты ошибок |
| `:feature:auth` | Вход |
| `:feature:catalog` | Каталог, карточка услуги и форма заявки |
| `:feature:requests` | История и фильтр заявок |
| `:feature:notifications` | Уведомления |

### Что изменилось после реорганизации

| До | После |
|---|---|
| ServiceLocator совмещал создание объектов и логику приложения | AppGraph и UserGraph собирают зависимости. Хранилища и сценарии выполняют операции |
| AppState хранил общее состояние экранов | Каждый экран получает состояние от своей ViewModel |
| После потери ответа появлялись разные локальный и серверный идентификаторы | UUID сохраняется до отправки. Повтор использует тот же ключ |
| Границы пакетов не запрещали прямой доступ к данным | Зависимости Gradle, `internal` и анализатор ограничивают доступ |

Подробности: [исходные проблемы А1–А6 и П1–П12](docs/analysis/report.md) · [ADR-001–008](docs/adr/README.md) · [описание архитектуры](docs/design/architecture.md).

<a id="checks"></a>
## 🧪 Сборка и проверки

Все команды выполняются из корня проекта.

**Собрать APK и запустить модульные тесты:**

```bash
./gradlew assembleDebug testDebugUnitTest :core:domain:test
```

Тесты `:core:domain` запускает отдельная задача, поскольку это JVM-модуль. Проверки Room и WorkManager используют Robolectric. APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

**Проверить границы архитектуры:**

```bash
python3 tools/arch/analyze.py --strict --out build/arch
```

Анализатор проверяет правила R1–R10 и R16. При нарушении команда завершается с ненулевым кодом. Отчёты сохраняются в `build/arch`. Без `--out` анализатор записывает их в `docs/analysis/generated`.

**Запустить тесты анализатора:**

```bash
python3 -m unittest tools/arch/test_analyze.py
```

[GitHub Actions](https://github.com/RegentX/city-services/actions/workflows/ci.yml) выполняет сборку, модульные тесты и проверку архитектуры. Статус последнего запуска отображается в начале README.
