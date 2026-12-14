| Міністерство освіти і науки України |
| ----- |
| ВСП «Одеський фаховий коледж комп'ютерних технологій Одеського національного університету імені І. І. Мечникова» |

Циклова комісія Програмної інженерії та комп’ютерних систем та мереж

# ЗВІТ

**Лабораторна робота №4**

**Тема:** «Рефакторинг застосунку на тришарову архітектуру (Presentation / Domain / Data, UDF, ViewModel, UseCase, Repository, Manual DI).»

**Виконала:**

здобувач освіти групи 23ПР1

Дар’я ОЖОГ

Одеса 2026

**Мета:** перенести застосунок **ChemicsLab** на тришарову архітектуру (`presentation` → `domain` ← `data`) з однонапрямленим потоком даних (UDF), винести стан і логіку екранів у `ViewModel`, бізнес-правила — у `UseCase`, а роботу з даними — за інтерфейс `Repository` з ручним впровадженням залежностей (Manual DI).

---

## Хід роботи

### Крок 1. Фіксація стану в Git, гілка та таблиця архітектури

Спочатку я перевірила, що проєкт збирається і поточні тести проходять (`./gradlew testDebugUnitTest`), після чого зафіксувала стан у Git комітом **`до рефакторингу`** і створила окрему гілку **`lab4-refactoring`**.

Також я склала таблицю зв’язків між шарами для екранів, що працюють із даними:

| Екран | ViewModel | UseCase | Метод Repository | Дані, дії та бізнес-правила |
|---|---|---|---|---|
| Каталог (`CatalogScreen`) | `CatalogViewModel` | `ObserveExperimentsUseCase` | `observeExperiments()` | Показує список експериментів і позначку `★` для обраних. Пошук за назвою/предметом (без урахування регістру) і кнопка повтору. |
| Деталі (`ExperimentDetailScreen`) | `ExperimentDetailViewModel` | `ObserveExperimentUseCase`, `SetFavoriteUseCase` | `observeExperiment(id)`, `setFavorite(id, favorite)` | Читає `id` із `SavedStateHandle`, показує деталі або `NotFound`, перемикає «Обране» (одразу видно в каталозі). |
| Додавання (`AddExperimentScreen`) | `AddExperimentViewModel` | `AddExperimentUseCase` | `addExperiment(experiment)` | Форма створення експерименту. У `UseCase`: `trim()` та перевірка через `require(...)` (назва 2–50 символів, клас 5–11, тривалість 5–120 хв, опис ≥ 5 символів). |
| Рекомендації (з Пр5) | — | `GetRecommendedExperimentsUseCase` | `observeExperiments()` | Адаптувала під новий інтерфейс репозиторію. |

---

### Крок 2. Залежності, структура пакетів і доменна модель

У `gradle/libs.versions.toml` та `app/build.gradle.kts` я підключила залежності `lifecycle-viewmodel-compose` та `lifecycle-runtime-compose` (версії `2.8.7`).

Створила потрібні пакети: `domain` (`model`, `repository`, `usecase`), `data` (`local`, `repository`), `presentation` (`list`, `details`, `add`) та `di`. У модель `Experiment` (`domain/model/Experiment.kt`) додала поле `val isFavorite: Boolean = false` і переконалася, що в пакеті `domain` немає імпортів `android.*` чи `androidx.*`.

---

### Крок 3. Інтерфейс репозиторію в `domain.repository`

В інтерфейсі `ExperimentRepository` описала чотири методи, які оперують лише доменною моделлю `Experiment`:
- `fun observeExperiments(): Flow<List<Experiment>>`
- `fun observeExperiment(id: Int): Flow<Experiment?>`
- `suspend fun addExperiment(experiment: Experiment)`
- `suspend fun setFavorite(id: Int, favorite: Boolean)`

---

### Крок 4. Локальні дані (`data.local`) та `InMemoryExperimentRepository`

Я перенесла список `sampleItems` (8 експериментів) у `data/local/SampleData.kt`, а старий `data/SampleData.kt` з функцією `findItemById` видалила.

У `data/repository/InMemoryExperimentRepository.kt` реалізувала `ExperimentRepository` поверх `MutableStateFlow(sampleItems)` як єдиного джерела істини:
- в `observeExperiments()` додала `onStart { delay(500); if (shouldFail) throw IOException(...) }`, щоб було видно стан завантаження та можна було перевірити помилку;
- в `observeExperiment(id)` повернула потік з пошуком по `id`;
- в `addExperiment()` додала `delay(300)` і генерацію нового `id`;
- в `setFavorite()` — оновлення елемента через `.copy(isFavorite = favorite)`.

---

### Крок 5. Класи `UseCase`

У `domain/usecase/` я створила окремі класи з єдиним публічним методом `operator fun invoke(...)`:
- `ObserveExperimentsUseCase`
- `ObserveExperimentUseCase`
- `SetFavoriteUseCase`
- `AddExperimentUseCase` — виконує `trim()` для текстових полів і перевіряє коректність введених значень через `require(...)` зі зрозумілими повідомленнями українською мовою.

Також адаптувала `GetRecommendedExperimentsUseCase` з Пр5 до нового `ExperimentRepository` (через `observeExperiments().first()`).

---

### Крок 6. `ViewModel` екрана списку (`CatalogViewModel`)

Створила `CatalogUiState` (`Loading`, `Error(message)`, `Success(items, query)`). У `CatalogViewModel` об’єднала потік експериментів із приватним `MutableStateFlow` пошукового запиту через `combine`, перенесла туди фільтрацію без урахування регістру, додала `onRetry()` через `flatMapLatest` та перетворила потік на `StateFlow` через `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState.Loading)`.

---

### Крок 7. `ViewModel` екрана деталей (`ExperimentDetailViewModel`)

Описала `ExperimentDetailUiState` (`Loading`, `NotFound`, `Error(message)`, `Success(item)`). У `ExperimentDetailViewModel` отримую `id` із `SavedStateHandle`, спостерігаю за елементом через `ObserveExperimentUseCase` (`null` перетворюється на `NotFound`), а метод `onToggleFavorite(favorite)` викликає `SetFavoriteUseCase` у `viewModelScope`. Стан обраного більше не зберігається в `rememberSaveable` — він іде з моделі.

---

### Крок 8. Екран додавання та обґрунтування заглушок

Створила `AddExperimentUiState` (поля форми, `error: String?`, `isSaving: Boolean`) та `AddExperimentViewModel`. При натисканні «Зберегти» у `viewModelScope` викликається `AddExperimentUseCase`: якщо виникає `IllegalArgumentException`, текст помилки записується у стан і показується під полем назви; при успіху надсилається одноразова подія в `Channel<Unit>`, а кнопка «Зберегти» блокується на час збереження.

Решту екранів із `Screens.kt` (`OnboardingScreen`, `AboutScreen`, `SettingsScreen` із локальним `teacherMode`, а також заглушки `SetupScreen`, `SimulationScreen`, `JournalScreen`, `AttemptDetailScreen`, `TeacherHomeScreen` тощо) я залишила без змін, оскільки вони або статичні, або ще не мають власних даних у репозиторії.

---

### Крок 9. Розділення екранів на `Route` і stateless `Screen`, компоненти станів

- У `ui/components/StateComponents.kt` додала `LoadingState` та `ErrorState` з `@LightDarkPreviews`.
- Старі `ui/CatalogScreen.kt` та `ui/ExperimentDetailScreen.kt` перенесла в `presentation/list/` та `presentation/details/`, розділила на `Route` (отримує `ViewModel`, збирає стан через `collectAsStateWithLifecycle()`) і stateless `Screen` (приймає лише `state` і колбеки).
- Для `CatalogScreen`, `ExperimentDetailScreen` та `AddExperimentScreen` додала `@LightDarkPreviews` для станів `Loading`, `Error`, `Success`, `Empty`/`NotFound`.

**Проблема, яка виникла:** у старих прев’ю екрани імпортували `sampleItems` із пакета `data`. Якби я залишила це в `presentation`, порушилося б правило залежностей на кроці 12. Тому в прев’ю я створила тестові екземпляри `Experiment` локально прямо у файлах екранів. Також для стану `NotFound` в `EmptyState` не було окремої кнопки «Назад», тому я додала в `EmptyState` опційні параметри `actionText` та `onAction`.

---

### Крок 10. Manual DI та оновлення навігації

- Створила `di/AppContainer.kt` (тримає один екземпляр `InMemoryExperimentRepository` та всі `UseCase`) і `App : Application()`, зареєструвала `android:name=".App"` в `AndroidManifest.xml`.
- У `Route`-функціях отримую `ViewModel` через `viewModel(factory = viewModelFactory { initializer { ... } })`, а для деталей використовую `createSavedStateHandle()`.
- У `Routes.kt` додала маршрут `ADD = "add"`, а в `AppNavigation.kt` прибрала всі згадки `sampleItems` та `findItemById` і підключила `CatalogRoute`, `ExperimentDetailRoute` та `AddExperimentRoute`.

---

### Крок 11. Модульні тести (JVM)

Оновила `FakeExperimentRepository.kt` під новий контракт `ExperimentRepository` і додала `AddExperimentUseCaseTest.kt` із 4 тестами:
- перевірка нормалізації (`trim`) і збереження коректних даних;
- викидання `IllegalArgumentException` при надто короткій назві, некоректному класі та надто короткому описі.

Усі тести разом із тестами `GetRecommendedExperimentsUseCaseTest` з Пр5 запустила командою `./gradlew testDebugUnitTest assembleDebug` — **BUILD SUCCESSFUL**.

---

### Крок 12. Перевірка та фіксація результату

- Через пошук по проєкту перевірила, що в пакеті `domain` немає імпортів `android.*` та `androidx.*`, а в `presentation` та `AppNavigation.kt` немає звернень до `data.local` чи `sampleItems`.
- Під час збірки виникло лише незначне попередження компілятора у `AppNavigation.kt` про застарілу іконку `Icons.Default.List` (на збірку не впливає), а перший запуск Gradle тривав трохи довше через завантаження дистрибутива Gradle 9.9.4.
- Інтерактивну перевірку на емуляторі (а–є: затримки, поворот екрана, `shouldFail = true`) у цьому середовищі не запускала — її потрібно виконати локально в Android Studio.
- Усі зміни зафіксувала комітом **`після рефакторингу`** у гілці `lab4-refactoring`.

---

## Висновки

У ході лабораторної роботи №4 я перенесла застосунок **ChemicsLab** на тришарову архітектуру (`presentation` → `domain` ← `data`) з UDF, `ViewModel`, `UseCase`, `Repository` та ручним DI через `AppContainer`. Бізнес-логіка тепер ізольована в чистому Kotlin-шарі `domain` і покрита JVM-тестами, `InMemoryExperimentRepository` виступає єдиним джерелом істини для всіх екранів, а екрани розділені на `Route` та stateless `Screen` зі зручними `@Preview`.
