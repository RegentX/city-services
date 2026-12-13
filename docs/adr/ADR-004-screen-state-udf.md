# ADR-004. Состояние экранов: UDF, явные состояния и чистые функции

- **Статус:** принято
- **Дата:** 2026-10-25
- **Обратимость:** высокая для отдельного экрана. Каждый экран можно перевести на другой подход независимо.
- **Находки:** [отчёт §5](../analysis/report.md#5-циклические-зависимости), [§7](../analysis/report.md#7-зависимости-ui-от-инфраструктуры), [§9.2](../analysis/report.md#92-неиспользуемый-код), правила R2, R8, R10, проблемы П7, П8, П9
- **Связанные ADR:** [ADR-002](ADR-002-dependency-scopes.md), [ADR-003](ADR-003-offline-first-data-layer.md), [ADR-005](ADR-005-session-driven-navigation.md)

## 1. Контекст

### 1.1. Проблема

**Цикл через глобальное состояние.** Экраны → `ServiceLocator` → `AppState` → экраны. `AppState` пишут 2 файла и читают 4. `lastError` один на всё приложение: ошибку фонового опроса видит экран каталога.

**Невозможные состояния представимы.** `RequestsScreen` описывает экран тремя независимыми значениями: `loading`, `requests`, `filter`. Комбинация `loading = true` и непустой список возможна, но её смысл не определён. Код разбирает её через `when` с условием `loading && visible.isEmpty()`. `ServicesScreen` держит `loading` в `remember`, а данные – в `AppState`: эти значения обновляются независимо.

**Состояние разбросано по 4 механизмам:**

| Экран | Где состояние |
|---|---|
| `LoginScreen` | `remember` в Composable, ViewModel только передаёт вызов |
| `ServicesScreen` | `AppState` + `remember`; `ServicesViewModel` не используется |
| `ServiceDetailScreen` | `remember`, ViewModel нет, корутина в `rememberCoroutineScope` отменяется при уходе с экрана |
| `RequestsScreen` | ViewModel, но фильтр и сортировка в теле композиции (П9) |
| `NotificationsScreen` | `AppState`, изменение `var isRead` в элементе (П7) |

**Неверная модель производительности.** Комментарий в `RequestsScreen` говорит, что параметр `List` делает компонент нестабильным. С Kotlin 2.0.20 в Compose по умолчанию включён режим strong skipping: нестабильные параметры сравниваются по ссылке. Реальная причина лишних перерисовок другая: список `listOf("Все") + …` создаётся заново при каждой рекомпозиции, поэтому ссылка всегда новая.

### 1.2. Драйверы решения

1. **Невозможные состояния непредставимы** в типах.
2. **Один владелец** у каждого состояния.
3. **Тестируемость логики экрана** без Compose и без корутин, где это возможно.
4. **Порог входа** для разработчика, знакомого с Android.

## 2. Рассмотренные варианты

### 2.1. Вариант 1. MVVM + UDF: `StateFlow<UiState>` в ViewModel

ViewModel отдаёт одно неизменяемое состояние, принимает действия через методы.

### 2.2. Вариант 2. MVI с редьюсером (Orbit MVI или своя реализация)

Действия – классы `Intent`. Новое состояние вычисляет `reduce(state, intent)`. Побочные эффекты – отдельный канал.

### 2.3. Вариант 3. Презентеры на Compose Runtime (Slack Circuit, Cash App Molecule)

Презентер – `@Composable` функция, которая возвращает состояние. Логика пишется в стиле Compose: `remember`, `LaunchedEffect`, `collectAsState`.

### 2.4. Сравнение

| Драйвер | Вариант 1 | Вариант 2 | Вариант 3 |
|---|---|---|---|
| Невозможные состояния | + через `sealed` | + | + |
| Один владелец | + | + | + |
| Тестируемость | ± нужен `runTest` | + `reduce` – чистая функция | ± нужен тестовый рантайм Compose |
| Порог входа | + стандарт Android | ± `Intent`, `Effect`, редьюсер | − новая модель мышления |
| Объём кода на экран | + | − ×1.5–2 | + |

## 3. Решение

Выбран вариант 1, но с идеей из варианта 2: **построение состояния – чистая функция**.

ViewModel – тонкая оболочка. Она собирает входные `Flow` и передаёт их в чистую функцию, которая возвращает `UiState`. Логика экрана тестируется вызовом функции, без корутин.

```kotlin
sealed interface RequestsUiState {
    data object Loading : RequestsUiState
    data class Empty(val filter: StatusFilter, val syncError: DataError?) : RequestsUiState
    data class Content(
        val items: List<RequestItem>,
        val filter: StatusFilter,
        val filters: List<StatusFilter>,
        val isRefreshing: Boolean,
        val syncError: DataError?,
    ) : RequestsUiState
}

// Чистая функция: вся логика экрана заявок
internal fun requestsUiState(
    requests: List<ServiceRequest>?,
    filter: StatusFilter,
    sync: SyncStatus,
): RequestsUiState = …

class RequestsViewModel(requests: RequestRepository, sync: RequestSync) : ViewModel() {
    private val filter = MutableStateFlow(StatusFilter.ALL)

    val uiState: StateFlow<RequestsUiState> =
        combine(requests.observeMine(), filter, sync.status, ::requestsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RequestsUiState.Loading)

    fun onFilterSelect(value: StatusFilter) { filter.value = value }
}
```

Правила:

1. **Состояние экрана – `sealed interface`** с вариантами `Loading`, `Empty`, `Content` и полями, которые имеют смысл только в своём варианте.
2. **Логика экрана – `internal` чистая функция** `xxxUiState(inputs…)`. ViewModel не содержит `if`.
3. **Экран делится на 2 функции.** `XxxRoute` получает ViewModel и вызывает `collectAsStateWithLifecycle()`. `XxxScreen(state, onAction)` – без ViewModel, для Preview и UI-тестов.
4. **Результат, после которого нужен переход** (заявка поставлена в очередь), – поле состояния. Экран вызывает навигацию и сообщает ViewModel об обработке. Канал одноразовых событий не используем: при смене конфигурации событие из канала теряется.
5. **Ошибка принадлежит экрану.** UI выбирает текст по типу `DataError` ([ADR-003](ADR-003-offline-first-data-layer.md)) из ресурсов.
6. **У элементов `LazyColumn` есть `key`** – `RequestId`, `ServiceId`, id уведомления (П8). Списки для параметров создаются в ViewModel один раз, а не в композиции.

## 4. Обоснование

- **Невозможные состояния исключены типом.** `Content` без элементов не создать: пустой список – это `Empty`. Комбинации флагов из текущего `RequestsScreen` нет.
- **Логика тестируется таблицей входов и выходов.** `requestsUiState(requests = emptyList(), filter = All, sync = Failed(Offline))` → `Empty(syncError = Offline)`. Тест – одна строка, без `runTest` и `Turbine`.
- **ViewModel не зависит от Compose.** Используется только `kotlinx.coroutines.flow`. R8 выполняется.
- **Стандарт Android.** Подход совпадает с официальным руководством по архитектуре и понятен без новых библиотек.

Почему не вариант 2: на 5 экранах большинство действий – ввод в поле и нажатие кнопки. `Intent`-классы удваивают объём кода экрана. Главное преимущество MVI – чистая функция состояния – мы забираем, а церемонию оставляем.

Почему не вариант 3: Circuit и Molecule выразительны для Compose-приложений. Но они переносят логику экрана в Compose Runtime: тестам нужен тестовый рантайм, а разработчику – понимание рекомпозиции в бизнес-логике. Для курсового проекта, где важна проверяемость решений, это лишний риск.

Компромисс: побочные эффекты (отправка, обновление) остаются в методах ViewModel, а не в чистой функции. Их тестируем через `runTest` с фейковыми репозиториями.

## 5. Последствия

**Что получаем:**

- `AppState` удалён. R2 и R10 выполняются. Цикл из [§5 отчёта](../analysis/report.md#5-циклические-зависимости) исчезает: данные идут репозиторий → ViewModel → экран, действия – в обратную сторону.
- П7, П8, П9 закрыты.
- Неиспользуемые `ServicesViewModel` и `AppState.newUserId` удалены.

**Что становится сложнее:**

- Каждый экран – это `UiState`, чистая функция, ViewModel, `Route` и `Screen`. 5 сущностей вместо одного Composable.
- Нужна зависимость `lifecycle-runtime-compose` для `collectAsStateWithLifecycle()`.

**Фитнес-функции:**

- Новое правило `analyze.py` R15: в `:feature:*` нет импортов `androidx.compose.runtime.mutableStateOf` вне файлов `*Screen.kt`. Состояние экрана живёт в ViewModel.
- Юнит-тесты чистых функций состояния: минимум 3 случая на экран – загрузка, пусто, данные.
- Отчёт компилятора Compose (`composeCompiler { reportsDestination }`): в `*Screen` нет пропусков рекомпозиции из-за новых экземпляров списков.

**Риски и меры:**

| Риск | Мера |
|---|---|
| Чистая функция обрастает логикой данных | функция принимает только доменные модели и возвращает только `UiState`; доступ к репозиториям у неё отсутствует по сигнатуре |
| Ввод в поля теряется при остановке процесса | поля формы хранятся в `SavedStateHandle` |

**Когда пересмотреть:** если появится экран со сложной логикой переходов (многошаговая форма, черновики) – для этого экрана перейти на MVI-редьюсер.
