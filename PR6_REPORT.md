| Міністерство освіти і науки України |
| ----- |
| ВСП «Одеський фаховий коледж комп'ютерних технологій Одеського національного університету імені І. І. Мечникова» |

Циклова комісія Програмної інженерії та комп’ютерних систем та мереж

# ЗВІТ

**Практична робота №6**

**Тема:** «Перший реальний мережевий виклик: ізольоване джерело даних (`data.remote`), DTO, маппер `toDomain()` та димова перевірка.»

**Виконала:**

здобувач освіти групи 23ПР1

Дар’я ОЖОГ

Одеса 2026

**Мета:** виконати перший реальний мережевий запит на читання списку основних сутностей (`Experiment`) з обраного джерела даних (**Supabase Postgrest**), ізолювати мережевий код у пакеті `data.remote`, забезпечити коректний розбір відповіді у DTO, перетворення у доменну модель через `toDomain()`, безпечну обробку помилок (`safeRemoteCall`) та перевірити роботу виклику через `Logcat` у debug-збірці.

---

## Хід роботи

### Крок 1. Перевірка поточного стану проєкту та опис першого виклику

Спочатку я перевірила, що проєкт збирається і тести з Пр5 та лабораторної роботи №4 проходять (`./gradlew testDebugUnitTest` — **BUILD SUCCESSFUL**).

Письмовий опис першого виклику:
- **Джерело даних:** Supabase (Postgrest через `supabase-kt`).
- **Запит:** `select` до таблиці `experiments` (`client.from("experiments").select().decodeList<ExperimentDto>()`).
- **Відповідність полів відповіді сервера доменній моделі `Experiment`:**

| Колонка в Supabase (`experiments`) | Поле в `ExperimentDto` | Поле в доменній моделі `Experiment` | Примітка щодо мапінгу |
|---|---|---|---|
| `id` (`UUID`) | `id: String` | `id: Int` | Перетворюється у стабільний додатний `Int` (`uuidToStableInt`) без зміни доменної моделі |
| `title` (`TEXT`) | `title: String?` | `title: String` | Якщо `null` або порожнє — `"Без назви"` |
| `subject` (`TEXT`) | `subject: String?` | `subject: Subject` | Розбір без урахування регістру (`chemistry`/`physics`), за замовчуванням `Subject.CHEMISTRY` |
| `grade_min`, `grade_max` (`SMALLINT`) | `gradeMin: Int?`, `gradeMax: Int?` | `grade: Int` | Береться `gradeMin` (або `gradeMax`) у межах `5..11`, за замовчуванням `8` |
| `duration_minutes` (`SMALLINT`) | `durationMinutes: Int?` | `durationMinutes: Int` | Якщо `null` або `<= 0` — `20` |
| `difficulty` (`TEXT`) | `difficulty: String?` | `difficulty: Difficulty` | Розбір без урахування регістру (`easy`/`medium`/`hard`), за замовчуванням `Difficulty.MEDIUM` |
| `description` (`TEXT`) | `description: String?` | `description: String` | Якщо `null` або порожнє — `""` |
| `safety_note` (`TEXT`) | `safetyNote: String?` | `safetyNote: String` | Якщо `null` або порожнє — `""` |
| — (окрема таблиця `experiment_equipment`) | — | `equipment: List<String>` | За замовчуванням `emptyList()` |
| — (локально / таблиця `favorites`) | — | `isFavorite: Boolean` | Локальне поле, маппер задає `false` |

---

### Крок 2. Налаштування джерела даних у Supabase

У Supabase розгорнуто SQL-схему проєкту (`experiment_templates`, `experiments`, `equipment`, `experiment_equipment`, `favorites` тощо). Приклад структури рядків таблиці `experiments` зафіксовано у файлі `docs/sample_response.json`.

---

### Крок 3. Залежності, дозвіл `INTERNET` та ключі доступу

- У `gradle/libs.versions.toml` додано `supabase-bom` (`3.1.4`), `supabase-postgrest` (`postgrest-kt`) та `ktor-client-android` (`3.1.2`).
- У `app/build.gradle.kts` увімкнено `buildFeatures { buildConfig = true }`, підключено залежності Supabase і Ktor та налаштовано передачу `SUPABASE_URL` і `SUPABASE_ANON_KEY` із файлу `local.properties` у `BuildConfig`.
- У `app/src/main/AndroidManifest.xml` додано дозвіл `<uses-permission android:name="android.permission.INTERNET" />`.
- Ключі доступу записано в `local.properties`, який додано до `.gitignore` і не потрапляє до Git.

---

### Крок 4. DTO у пакеті `data.remote.dto`

У файлі `data/remote/dto/ExperimentDto.kt` створено `@Serializable` клас `ExperimentDto`, який повторює формат рядка таблиці `experiments`:
- необов’язкові поля зроблено nullable зі значенням `null` за замовчуванням;
- поля у стилі `snake_case` позначено анотацією `@SerialName` (`grade_min`, `grade_max`, `duration_minutes`, `safety_note`, `is_published`).

---

### Крок 5. Маппер `toDomain()` у пакеті `data.remote.mapper`

У файлі `data/remote/mapper/ExperimentMapper.kt` реалізовано функцію-розширення `ExperimentDto.toDomain(): Experiment`:
- відсутні або порожні значення замінюються безпечними значеннями за замовчуванням;
- `UUID` рядка `id` перетворюється у стабільний додатний `Int`;
- локальні поля `isFavorite` та `equipment` встановлюються у `false` та `emptyList()` відповідно;
- доменна модель `Experiment` і весь пакет `domain` залишилися без змін.

---

### Крок 6. Інтерфейс `ExperimentRemoteDataSource`, `safeRemoteCall` і реалізація для Supabase

- У `data/remote/ExperimentRemoteDataSource.kt` створено інтерфейс `ExperimentRemoteDataSource` із методом `suspend fun fetchExperiments(): List<ExperimentDto>` та функцію `safeRemoteCall`, яка повертає `Result<T>`, перехоплює `Exception`, але повторно викидає `CancellationException`.
- У `data/remote/supabase/SupabaseExperimentRemoteDataSource.kt` реалізовано запит `client.from("experiments").select().decodeList<ExperimentDto>()`.

---

### Крок 7. Підключення в `AppContainer`

У `di/AppContainer.kt` додано властивість `val experimentRemoteDataSource: ExperimentRemoteDataSource by lazy { ... }` із створенням `SupabaseClient` через `createSupabaseClient(...)` (`defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true })`, `install(Postgrest)`). `InMemoryExperimentRepository`, `UseCase` та `ViewModel` залишено без змін.

---

### Крок 8. Димовий виклик у `MainActivity` та перевірка в Logcat

У `MainActivity.onCreate` всередині умови `if (BuildConfig.DEBUG)` через `lifecycleScope.launch` додано тимчасовий виклик із коментарем `// Видалити в Лаб5`, який логує результат із тегом `"RemoteCheck"`.

**Результат запуску на емуляторі:**
- У Logcat за фільтром `tag:RemoteCheck` отримано:
  `RemoteCheck D Отримано 0, перший: null`
- **Пояснення:** мережевий запит успішно дійшов до Supabase, пройшов авторизацію за `SUPABASE_ANON_KEY` і повернув порожній список `[]` без помилки — це типова поведінка Supabase при увімкненому RLS без політики `SELECT` для ролі `anon` (або при порожній таблиці `experiments`). Для отримання даних потрібно додати політику `SELECT` для `anon` (`is_published = true AND deleted_at IS NULL`) і заповнити таблицю `experiments` тестовими рядками, після чого також перевірити сценарії з режимом польоту та зіпсованим ключем/URL.

---

### Крок 9. Перевірка якості та додаткове завдання (модульні тести)

- **Ізоляція шарів:** у пакетах `domain` та `presentation` відсутні будь-які імпорти `supabase`, `ktor`, `dto` чи `remote`.
- **Безпека ключів:** через `git status` перевірено, що `local.properties` ігнорується Git.
- **Модульні тести (додаткове завдання):** у `app/src/test/java/com/example/chemicslab/data/remote/ExperimentMapperAndSafeCallTest.kt` написано 4 JUnit-тести:
  1. декодування `docs/sample_response.json` через `Json { ignoreUnknownKeys = true }` та мапінг у `Experiment`;
  2. перевірка `toDomain()` на `null`, порожніх рядках і невідомих значеннях полів;
  3. повернення `Result.failure` у `safeRemoteCall` при `IOException`;
  4. повторне викидання `CancellationException` у `safeRemoteCall`.
- Команда `./gradlew testDebugUnitTest assembleDebug` завершилася успішно (**BUILD SUCCESSFUL**).

---

## Висновки

У ході практичної роботи №6 я налаштувала ізольований мережевий шар `data.remote` для роботи з **Supabase (Postgrest)** без жодних змін у шарах `domain` та `presentation`. Описано `ExperimentDto`, безпечний маппер `toDomain()`, контракт `ExperimentRemoteDataSource` та обгортку `safeRemoteCall`, що коректно обробляє скасування корутин. Підключення перевірено як JVM-тестами маппера, так і першим димовим запуском на емуляторі, а також зафіксовано роль політик RLS у Supabase при поверненні порожнього списку.
