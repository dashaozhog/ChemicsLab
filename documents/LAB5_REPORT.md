| Міністерство освіти і науки України |
| ----- |
| ВСП «Одеський фаховий коледж комп'ютерних технологій Одеського національного університету імені І. І. Мечникова» |

Циклова комісія Програмної інженерії та комп’ютерних систем та мереж

# ЗВІТ

**Лабораторна робота №5**

**Тема:** «Інтеграція мережі, локальної бази даних Room та реалізація offline-first репозиторію (Supabase, Room, WorkManager, DataError).»

**Виконала:**

здобувач освіти групи 23ПР1

Дар’я ОЖОГ

Одеса 2026

**Мета:** замінити `InMemoryExperimentRepository` реальною реалізацією `OfflineFirstExperimentRepository`, яка поєднує віддалене джерело даних (**Supabase / PostgREST**) із локальною базою **Room**, працює за принципом **offline-first** («спочатку кеш, синхронізація у фоні») та уніфікує мережеві збої через типізований клас `DataError`.

---

## Хід роботи

### Крок 1. Перевірка стану проєкту та опис джерела даних

Перед інтеграцією мережі й локальної БД я перевірила збірку та тести після лабораторної роботи №4.

**Специфікація джерела даних (варіант — Supabase):**
- **Джерело даних і стек:** Supabase (`io.github.jan-tennert.supabase:postgrest-kt` через `supabase-kt` BoM `3.1.4`, HTTP-двигун `ktor-client-android` `3.1.2`, серіалізація `kotlinx-serialization-json`).
- **Адреса API:** задається через `BuildConfig.SUPABASE_URL` і `BuildConfig.SUPABASE_ANON_KEY` (читаються з локального `local.properties`).
- **Таблиця в Supabase:** `experiments` (з посиланням `template_id` на `experiment_templates`).
- **Поля `ExperimentDto`:** `id`, `template_id`, `title`, `subject`, `grade_min`, `grade_max`, `difficulty`, `duration_minutes`, `description`, `safety_note`, `is_published`, `updated_at`.
- **Відповідність методів `ExperimentRepository` операціям джерела:**

| Метод `ExperimentRepository` | Операція `ExperimentRemoteDataSource` | Операція Supabase / Room |
|---|---|---|
| `observeExperiments()` | `fetchExperiments()` | Room `observeAll()` + паралельний `refresh()` (`client.from("experiments").select()`) |
| `observeExperiment(id)` | — | Лише Room `observeById(id)` |
| `addExperiment(experiment)` | `pushExperiment(item)` | Room `upsert(PENDING)` → `client.from("experiments").upsert(item)` → `markSynced` або `SyncWorker` |
| `setFavorite(id, favorite)` | `pushExperiment(item)` | Room `upsert(PENDING)` → `client.from("experiments").upsert(item)` → `markSynced` або `SyncWorker` |
| `deleteExperiment(id)` *(додатково)* | `deleteExperiment(remoteId)` | Room `deleteById(id)` → `client.from("experiments").delete { filter { eq("id", remoteId) } }` |

---

### Крок 2. Залежності та дозвіл `INTERNET`

У `gradle/libs.versions.toml` та `app/build.gradle.kts` я підключила:
- плагіни `ksp` (`2.2.10-2.0.2`), `kotlin-serialization` та `androidx.room` (`2.7.1`);
- бібліотеки `androidx-room-runtime`, `androidx-room-ktx`, `ksp(androidx-room-compiler)`, `androidx-work-runtime-ktx` (`2.10.1`), `kotlinx-serialization-json`, `supabase-bom` (`3.1.4`), `supabase-postgrest`, `ktor-client-android` (`3.1.2`);
- експорт схем Room: `room { schemaDirectory("$projectDir/schemas") }`;
- у `app/src/main/AndroidManifest.xml` додано дозвіл `<uses-permission android:name="android.permission.INTERNET" />`.

---

### Крок 3. DTO та інтерфейс `ExperimentRemoteDataSource`

У пакеті `data.remote`:
- У `data/remote/dto/ExperimentDto.kt` описано `@Serializable data class ExperimentDto` з анотаціями `@SerialName(...)` для відповідності `snake_case`-колонкам таблиці `experiments` (`template_id`, `grade_min`, `grade_max`, `duration_minutes`, `safety_note`, `is_published`, `updated_at`).
- У `data/remote/ExperimentRemoteDataSource.kt` створено інтерфейс із методами `fetchExperiments(): List<ExperimentDto>`, `pushExperiment(item: ExperimentDto)` (і додатково `deleteExperiment(remoteId: String)` для режиму викладача).

---

### Крок 4. Типізована обробка помилок (`DataError` і `safeCall`)

У файлі `data/remote/DataError.kt` реалізовано:
- запечатаний клас `DataError : Exception` із підкласами `NoConnection`, `Timeout`, `Server(code)`, `Unauthorized`, `Unknown` та зрозумілими українськими повідомленнями;
- функцію `Throwable.toDataError()`, у якій `SocketTimeoutException` перевіряється **раніше** за `IOException`;
- функцію `safeCall`, яка повертає `Result<T>` і обов’язково прокидає `CancellationException` далі, щоб скасування корутини не перетворювалося на фальшиву помилку.

---

### Крок 5. Реалізація `SupabaseExperimentRemoteDataSource`

У `data/remote/supabase/SupabaseExperimentRemoteDataSource.kt` реалізовано `ExperimentRemoteDataSource` на основі `client.from("experiments")`:
- `fetchExperiments()` викликає `.select().decodeList<ExperimentDto>()`;
- `pushExperiment(item)` викликає `.upsert(item)`;
- приватна обгортка `mapSupabase` перетворює `UnauthorizedRestException` → `DataError.Unauthorized`, `RestException` → `DataError.Server(e.statusCode, e)`, `HttpRequestException` → `DataError.NoConnection`.

---

### Крок 6. Локальний шар Room (`data.local`)

У пакеті `data.local` створено:
- `SyncStatus` (`SYNCED`, `PENDING`) та `ExperimentEntity` (таблиця `experiments`) з технічними полями `remoteId`, `templateId`, `updatedAt: Long` і `syncStatus: SyncStatus`;
- `ExperimentDao` з методами спостереження (`observeAll`, `observeById`) та `suspend`-операціями (`getById`, `getPending`, `upsert`, `upsertAll`, `markSynced(id, updatedAt)`, `deleteById`);
- `AppDatabase` з `exportSchema = true` та `ExperimentConverters` для списку обладнання. Після компіляції KSP згенерував реалізації DAO та JSON-схеми в `app/schemas/com.example.chemicslab.data.local.AppDatabase/` (`1.json`, а після додавання таблиці `attempts` з `MIGRATION_1_2` — `2.json`).

---

### Крок 7. Мапери (`data/mapper/ExperimentMappers.kt`)

У `data/mapper/ExperimentMappers.kt` реалізовано функції-розширення:
- `ExperimentDto.toEntity(...)`
- `ExperimentEntity.toDomain()`
- `ExperimentEntity.toDto()`
- `Experiment.toEntity(status, updatedAt, ...)`

Перевіркою імпортів підтверджено, що жоден файл пакета `domain` не імпортує класи з `data`, `android.*` чи `androidx.*` — технічні поля `updatedAt` та `syncStatus` ізольовані в шарі `data`.

---

### Крок 8. `OfflineFirstExperimentRepository`

У `data/repository/OfflineFirstExperimentRepository.kt` реалізовано `ExperimentRepository`:
- `observeExperiments()` у `channelFlow` запускає `refresh()` паралельно з `dao.observeAll()` і через `combine` віддає:
  - дані з Room, якщо кеш не порожній (кеш завжди в пріоритеті);
  - очікування (`Loading`), якщо кеш порожній і оновлення ще триває;
  - помилку (`DataError`), якщо кеш порожній і мережевий запит завершився збоєм.
- `observeExperiment(id)` читає виключно з Room.
- `addExperiment` і `setFavorite` спочатку зберігають зміну локально зі статусом `SyncStatus.PENDING`, після чого викликають `pushOrSchedule`: при успіху `markSynced(id, updatedAt)` переводить запис у `SYNCED`, при збої планується `SyncWorker`.
- `refresh()` працює за принципом **«спочатку віддати, потім забрати»**: спершу надсилає всі `PENDING`-записи (`pushAllPending()`), потім завантажує дані з Supabase і записує їх у Room, пропускаючи записи з `pendingIds`, щоб сервер не перезаписав локальні ненадіслані зміни.
- `syncPending()` повертає `Result<Unit>` для повторної синхронізації з воркера.

---

### Крок 9. Фонова синхронізація (`SyncWorker`)

У `data/sync/SyncWorker.kt` створено `SyncWorker : CoroutineWorker`, який отримує `offlineFirstExperimentRepository` з `(applicationContext as App).container`, викликає `syncPending()` і повертає `Result.success()` або `Result.retry()`.

У `SyncWorker.enqueue(context)` задача планується як унікальна (`"experiment-sync"`, `ExistingWorkPolicy.KEEP`) з обмеженням `NetworkType.CONNECTED` та експоненційною затримкою повтору (`BackoffPolicy.EXPONENTIAL`, 30 с).

---

### Крок 10. Оновлення `AppContainer` та `App`

- У `di/AppContainer.kt` конструктор приймає `Context`, створює `AppDatabase` через `Room.databaseBuilder(..., "chemicslab.db").addMigrations(AppDatabase.MIGRATION_1_2)`, налаштовує `SupabaseExperimentRemoteDataSource` у `createRemoteDataSource()` та ініціалізує `OfflineFirstExperimentRepository` із `scheduleSync = { SyncWorker.enqueue(appContext) }`.
- У `App.kt` передано `AppContainer(this)`.
- `InMemoryExperimentRepository` більше не використовується в `AppContainer`.

---

### Крок 11. Перевірка меж між шарами

Перевірено, що для самої заміни джерела даних (`InMemoryExperimentRepository` → `OfflineFirstExperimentRepository`) мережеві моделі, Room-сутності, `SyncStatus`, `updatedAt` та `DataError` повністю локалізовані в `data` і `di`, а `domain` залишається чистим Kotlin-шаром без залежностей від `data` або Android SDK.

*(Примітка: у проєкті додатково реалізовано інтерактивні симуляції, вибір шаблону експерименту та режим «Викладач / Студент» із видаленням експериментів, що розширило функціонал застосунку понад базові вимоги ЛР5.)*

---

### Крок 12. Модульні тести та перевірка збірки

У `app/src/test/java/com/example/chemicslab/` реалізовано та запущено тести:
- `OfflineFirstExperimentRepositoryTest` (`FakeExperimentDao` на `MutableStateFlow<Map<Int, ExperimentEntity>>` і `FakeExperimentRemoteDataSource` із прапорцем `shouldFail`):
  - `addExperiment` без мережі зберігає запис зі статусом `PENDING` і викликає `scheduleSync`;
  - `observeExperiments` із порожнім кешем без мережі повертає `DataError.NoConnection`;
  - `observeExperiments` із наявним кешем без мережі віддає кешовані дані;
  - `setFavorite` офлайн → `PENDING`, а після відновлення мережі `syncPending()` переводить у `SYNCED`;
  - `deleteExperiment` видаляє запис локально і віддалено.
- `ExperimentMapperAndSafeCallTest`:
  - декодування `docs/sample_response.json` і мапінг у доменну модель;
  - безпечні значення за замовчуванням для `null` і невідомих полів;
  - `SocketTimeoutException` → `DataError.Timeout` (раніше за `IOException`), `IOException` → `DataError.NoConnection`, прокидання `CancellationException`.
- Усі попередні тести з ЛР4 (`AddExperimentUseCaseTest`, `GetRecommendedExperimentsUseCaseTest` із `FakeExperimentRepository`) також проходять без змін.

Команда перевірки: `.\gradlew.bat testDebugUnitTest assembleDebug` — **BUILD SUCCESSFUL**.

**Ручна перевірка на емуляторі (виконується локально в Android Studio):**
- заповнити реальні `SUPABASE_URL` і `SUPABASE_ANON_KEY` у `local.properties` та переконатися, що в Supabase Dashboard для таблиці `experiments` увімкнено RLS із політиками `SELECT`, `INSERT`, `UPDATE` (і `DELETE` для режиму викладача);
- перевірити сценарії а–є (Database Inspector, Network Inspector, режим польоту, Background Task Inspector для `SyncWorker`, очищення даних та поворот екрана).

---

## Висновки

У ході лабораторної роботи №5 я замінила `InMemoryExperimentRepository` на `OfflineFirstExperimentRepository` із локальним кешем **Room**, віддаленим джерелом **Supabase (PostgREST)**, фоновою синхронізацією через **WorkManager (`SyncWorker`)** та уніфікованою обробкою збоїв (`DataError`, `safeCall`). Room виступає єдиним джерелом істини для UI, локальні зміни зберігаються зі статусом `PENDING` і гарантовано синхронізуються після відновлення мережі, а коректність логіки підтверджена JVM-тестами та успішною збіркою проєкту.
