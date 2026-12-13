# ADR-005. Навигация как функция состояния сессии

- **Статус:** принято
- **Дата:** 2026-10-25
- **Обратимость:** высокая. Маршруты внутри сессии можно перенести на другую библиотеку, не меняя экраны.
- **Находки:** [отчёт §5](../analysis/report.md#5-циклические-зависимости), [§7](../analysis/report.md#7-зависимости-ui-от-инфраструктуры), [§8](../analysis/report.md#8-места-с-большим-радиусом-изменений), проблема П6
- **Связанные ADR:** [ADR-002](ADR-002-dependency-scopes.md), [ADR-004](ADR-004-screen-state-udf.md)

## 1. Контекст

### 1.1. Проблема

Навигация – переменная `screen: String` и `when` в `CityServicesApp`. Решение о том, какой экран показать, принимают 3 разных места:

1. **После старта** – `LaunchedEffect` проверяет `restoreSession()` и пишет `"services"` или `"login"`.
2. **После входа** – `LoginScreen` вызывает `onLoggedIn()`, и корень пишет `"services"`.
3. **После выхода** – корень запускает `logout()` в корутине и **сразу** пишет `"login"`, не дожидаясь очистки сессии ([CityServicesApp.kt:68](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L68)). Если `logout()` упадёт, экран входа показан, а сессия сохранена.

Каждое место вручную синхронизирует экран с состоянием сессии. Это 3 возможности для рассогласования.

Другие дефекты:

- Аргумент перехода лежит в глобальном `AppState.selectedService`. Если его нет, код меняет состояние во время композиции (П6, [строка 84](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L84)).
- Стека нет. Системная кнопка «Назад» закрывает приложение с любого экрана.
- `screen` хранится в `remember` и теряется при повороте экрана.
- Новый аргумент экрана меняет 3 файла: `CityServicesApp`, `AppState`, экран ([§8](../analysis/report.md#8-места-с-большим-радиусом-изменений)).

### 1.2. Драйверы решения

1. **Экран не может рассогласоваться с сессией.**
2. **Типизированные маршруты и аргументы.**
3. **Стек и «Назад» по правилам платформы**, включая предиктивный жест.
4. **Связь со скоупами** [ADR-002](ADR-002-dependency-scopes.md): ViewModel экранов сессии живут не дольше сессии.

## 2. Рассмотренные варианты

### 2.1. Вариант 1. Один `NavHost`, вход и выход – команды навигации

`navigate(Catalog) { popUpTo(0) }` после входа, `navigate(Login) { popUpTo(0) }` после выхода. Проверка сессии – на стартовом экране.

### 2.2. Вариант 2. Корень выбирает граф по `SessionState`, внутри сессии – Navigation Compose

Корневой Composable подписан на `SessionManager.state`. Для `LoggedOut` он показывает граф входа, для `LoggedIn` – `NavHost` сессии. Смена состояния сессии заменяет граф целиком.

### 2.3. Вариант 3. Navigation 3: стек – список ключей в состоянии приложения

Стек – `SnapshotStateList<NavKey>`, которым владеет наш код. Смена сессии – замена списка.

### 2.4. Сравнение

| Драйвер | Вариант 1 | Вариант 2 | Вариант 3 |
|---|---|---|---|
| Нельзя рассогласовать с сессией | − команды в 3 местах | + | + |
| Типизированные маршруты | + | + | + |
| Стек и «Назад» | + | + | + |
| ViewModel не переживают сессию | − общий `NavHost` | + `NavHost` уничтожается | ± нужна своя привязка |
| Зрелость и документация | + | + | ± |

## 3. Решение

Выбран вариант 2.

```mermaid
stateDiagram-v2
  [*] --> Restoring
  Restoring --> LoggedOut: сессии нет
  Restoring --> LoggedIn: сессия восстановлена
  LoggedOut --> LoggedIn: login() успешен
  LoggedIn --> LoggedOut: logout() завершён
  state LoggedIn {
    [*] --> Catalog
    Catalog --> ServiceDetail: serviceId
    Catalog --> Requests
    Catalog --> Notifications
    ServiceDetail --> Requests: заявка в очереди
  }
```

```kotlin
@Composable
fun CityServicesRoot(sessionManager: SessionManager) {
    when (val state = sessionManager.state.collectAsStateWithLifecycle().value) {
        SessionState.Restoring -> SplashScreen()
        SessionState.LoggedOut -> AuthFlow(sessionManager.appGraph)
        is SessionState.LoggedIn -> key(state.graph.userId) {
            // ViewModel сессии хранятся в ViewModelStore графа сессии, а не Activity
            CompositionLocalProvider(LocalViewModelStoreOwner provides state.graph) {
                SessionNavHost(state.graph)   // свой NavController
            }
        }
    }
}

class UserGraph(…) : ViewModelStoreOwner, Closeable {
    override val viewModelStore = ViewModelStore()
    override fun close() {
        sessionScope.cancel()
        viewModelStore.clear()            // onCleared() у всех ViewModel сессии
    }
}
```

Почему нужен свой `ViewModelStoreOwner`. `NavHost` хранит ViewModel экранов в `NavControllerViewModel`, а его кладёт в `ViewModelStore` из `LocalViewModelStoreOwner`. По умолчанию это хранилище Activity. Оно переживает `NavHost`: если просто убрать `NavHost` из композиции через `key(userId)`, ViewModel прошлой сессии останутся в памяти до закрытия Activity. Очистка через `DisposableEffect` тоже не подходит: она срабатывает при повороте экрана и уничтожила бы ViewModel без выхода из сессии.

Поэтому хранилище принадлежит `UserGraph`:

- поворот экрана не трогает `UserGraph`, и ViewModel сохраняются;
- выход вызывает `UserGraph.close()`, и ViewModel очищаются вместе с остальными объектами сессии ([ADR-002](ADR-002-dependency-scopes.md));
- если пользователь закрыл Activity кнопкой «Назад» (`isFinishing`), `MainActivity.onDestroy()` очищает `viewModelStore` графа без закрытия сессии.

Правила:

1. **Экраны не переходят между входом и сессией.** `LoginScreen` не знает о каталоге. Успешный вход меняет `SessionState`, и корень показывает другой граф.
2. **`key(userId)` создаёт новый `NavHost` для нового пользователя, а `UserGraph` владеет `ViewModelStore` сессии.** ViewModel сессии не переживают сессию, но переживают поворот экрана.
3. **Маршруты внутри сессии – `@Serializable` классы.** Аргумент – идентификатор: `ServiceDetail(serviceId: Long)`. ViewModel читает его через `SavedStateHandle.toRoute()` и загружает услугу из `CatalogRepository`.
4. **Feature-модули не знают маршрутов друг друга.** Модуль отдаёт `NavGraphBuilder.catalogScreens(onOpenRequests: () -> Unit, …)`. Граф собирает `:app` ([ADR-008](ADR-008-modularization.md)).
5. **Выход – команда сессии, а не навигации.** Кнопка «Выйти» вызывает `SessionManager.logout()`. Экран входа появится, только когда сессия действительно закрыта.

## 4. Обоснование

- **Рассогласование невозможно.** Источник решения один – `SessionState`. 3 ручных перехода заменены одной функцией от состояния.
- **Скоупы совпадают с UI.** ViewModel сессии хранятся в `UserGraph` и очищаются в его `close()`. Это закрывает риск из [ADR-002](ADR-002-dependency-scopes.md): ViewModel не держит ссылку на закрытый граф.
- **Аргументы переживают остановку процесса.** Navigation сохраняет маршрут в `SavedStateHandle`. Глобальное `selectedService` не нужно.
- **Navigation Compose** – зрелая библиотека с типизированными маршрутами и поддержкой предиктивного «Назад».

Почему не вариант 1: команды входа и выхода остаются в разных местах. Общий `NavHost` хранит ViewModel прошлой сессии в стеке, пока стек не очищен.

Почему не вариант 3: Navigation 3 естественно сочетается с UDF, потому что стек – обычное состояние. Но вариант 2 уже даёт главное – навигация по сессии как функция состояния – на библиотеке с большим числом примеров. Внутренний граф сессии можно перенести на Navigation 3 позже, не меняя корень.

Компромисс: в приложении 2 механизма навигации – `when` в корне и `NavHost` внутри сессии. Мы принимаем это: они отвечают за разные вопросы – «какой пользователь» и «какой экран».

## 5. Последствия

**Что получаем:**

- П6 закрыт. `AppState.selectedService` удалён.
- Выход и вход не могут оставить экран и сессию в разных состояниях.
- Новый аргумент экрана – поле маршрута и чтение в ViewModel: 2 файла в одном модуле.
- «Назад» работает на всех экранах сессии.

**Что становится сложнее:**

- Зависимости `navigation-compose` и плагин `kotlinx.serialization`.
- Переход «уведомление → заявка» из системного уведомления (если появится) потребует deep link, который учитывает состояние сессии.

**Фитнес-функции:**

- Новое правило `analyze.py` R16: `:feature:auth` не импортирует маршруты других feature-модулей.
- Инструментальный тест: вход → выход → вход другим пользователем; в стеке нет экранов первого пользователя.
- Тест `UserGraph`: после `close()` у ViewModel, созданной через `viewModelStore` графа, вызван `onCleared()`; после смены конфигурации – не вызван.
- Прототип до начала этапа 4: корень с двумя пользователями и одним экраном. Проверяет, что `NavHost` берёт хранилище из `LocalViewModelStoreOwner`, до переноса всех экранов.
- Тест `SessionManager`: `logout()` переводит состояние в `LoggedOut` только после очистки DataStore.

**Риски и меры:**

| Риск | Мера |
|---|---|
| Мигание сплэша при каждом старте | состояние `Restoring` длится до первого чтения DataStore; при наличии сессии сразу `LoggedIn` |
| Потеря позиции в стеке при смене пользователя | это целевое поведение: новая сессия начинается с каталога |
| ViewModel сессии остаются в памяти после выхода | `ViewModelStore` принадлежит `UserGraph` и очищается в `close()`; тест на `onCleared()` |

**Когда пересмотреть:** если появятся экраны, доступные и гостю, и пользователю (например, публичный каталог), – граф каталога выносится из сессии.
