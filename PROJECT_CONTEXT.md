# ChemicsLab — Project Context & Implementation Summary

## 1. Tech Stack & Build Configuration
- **Language / UI:** Kotlin `2.2.10`, Jetpack Compose (Material 3), Navigation Compose
- **Local Database:** Room `2.7.1` (`room-runtime`, `room-ktx`, `room-compiler` via KSP `2.2.10-2.0.2`, `exportSchema = true`, schema dir `app/schemas/`)
- **Networking & Serialization:** Supabase `supabase-kt` (`3.1.4` BOM + `postgrest-kt`), Ktor `3.1.2` (`ktor-client-android`), `kotlinx-serialization-json`
- **Background Sync:** WorkManager `2.10.1` (`work-runtime-ktx`)
- **Build & Secrets:** `buildConfig = true` in `app/build.gradle.kts`; `SUPABASE_URL` and `SUPABASE_ANON_KEY` read from gitignored `local.properties`; `android.disallowKotlinSourceSets=false` in `gradle.properties` for AGP 9 + KSP compatibility.

---

## 2. Architecture Overview
Three-layer Clean Architecture (`presentation` → `domain` ← `data`) with Manual DI in `AppContainer`:

- **`domain/` (Pure Kotlin — no `android.*` or Compose imports):**
  - **Models:** `Experiment`, `Subject`, `Difficulty`, `Measurement`, `ExperimentAttempt`
  - **Contracts:** `ExperimentRepository`, `AttemptRepository`
  - **Simulation Engines:** `ExperimentEngine<S, A>`, `TitrationEngine`, `OhmsLawEngine`, `ReactionRateEngine`
  - **UseCases:** `ObserveExperimentsUseCase`, `ObserveExperimentUseCase`, `AddExperimentUseCase`, `SetFavoriteUseCase`, `GetRecommendedExperimentsUseCase`, `StartExperimentUseCase`, `PerformLabActionUseCase`, `EvaluateExperimentResultUseCase`, `SaveExperimentProgressUseCase`, `ObserveAttemptsUseCase`, `ObserveAttemptUseCase`

- **`data/` (Offline-First + Supabase + Room):**
  - **Remote (`data/remote/`):**
    - `ExperimentDto` (`@Serializable`, `UUID` `id`, `snake_case` `@SerialName` mappings matching Supabase `experiments` table)
    - `ExperimentRemoteDataSource` (`fetchExperiments()`, `pushExperiment(item)`)
    - `SupabaseExperimentRemoteDataSource` (`client.from("experiments").select()` and `.upsert()`, mapping `UnauthorizedRestException`, `RestException`, and `HttpRequestException` to `DataError`)
    - `DataError` (`NoConnection`, `Timeout`, `Server`, `Unauthorized`, `Unknown`), `Throwable.toDataError()` (`SocketTimeoutException` checked before `IOException`), and `safeCall` (rethrows `CancellationException`)
  - **Local (`data/local/`):**
    - `AppDatabase` (Room **version 2**, `MIGRATION_1_2`, exported schemas `1.json` and `2.json` in `app/schemas/`)
    - `ExperimentEntity` (`SyncStatus.SYNCED` / `SyncStatus.PENDING`, `updatedAt`, `remoteId`, `templateId`) & `ExperimentDao`
    - `AttemptEntity` & `AttemptDao` (persists completed simulation scores, accuracy, and serialized measurements)
  - **Mappers (`data/mapper/ExperimentMappers.kt`):**
    - `ExperimentDto.toEntity()`, `ExperimentEntity.toDomain()`, `ExperimentEntity.toDto()`, `Experiment.toEntity(status, updatedAt)`
  - **Repositories (`data/repository/`):**
    - `OfflineFirstExperimentRepository`: Room as single source of truth (`channelFlow` + `combine`), local writes stored as `PENDING` before remote push, `refresh()` pushes pending changes first then pulls remote rows without overwriting pending local edits.
    - `RoomAttemptRepository`: persists and observes `ExperimentAttempt` records in Room.
  - **Background Sync (`data/sync/SyncWorker.kt`):**
    - `CoroutineWorker` scheduled as unique work `"experiment-sync"` (`ExistingWorkPolicy.KEEP`, `NetworkType.CONNECTED`, exponential backoff).

- **`di/` (`AppContainer.kt`, `App.kt`):**
  - `AppContainer(context)` provides `AppDatabase`, `SupabaseExperimentRemoteDataSource`, `OfflineFirstExperimentRepository`, `RoomAttemptRepository`, simulation engines, and all UseCases.

- **`presentation/` & Navigation:**
  - `CatalogRoute` / `CatalogViewModel` / `CatalogScreen`
  - `ExperimentDetailRoute` / `ExperimentDetailViewModel` / `ExperimentDetailScreen`
  - `AddExperimentRoute` / `AddExperimentViewModel` / `AddExperimentScreen`
  - `SimulationRoute` / `SimulationViewModel` / `SimulationScreen`
  - `JournalRoute` & `AttemptDetailRoute` (backed by Room `AttemptDao`)
  - `AppNavigation.kt` & `Routes.kt`

---

## 3. Implemented Interactive Lab Simulations

1. **Acid-Base Titration (`TitrationEngine`)**
   - **Science:** Strong acid (`25.0 mL`, `0.10 M HCl`) + strong base (`0.10 M NaOH`) pH curve; indicator color resolution (`Phenolphthalein`, `Methyl orange`, `Universal indicator`).
   - **Controls & UI:** Burette drop volume slider (`0.1–2.0 mL`), indicator selector chips, `Add Drop`, `Swirl Flask`, `Reset`, `Finish`, animated Compose `Canvas` (burette level + flask solution color + swirl tilt).
   - **Goal:** Reach equivalence point (`pH 7.0 ± 0.2`).

2. **Ohm's Law Circuit Builder (`OhmsLawEngine`)**
   - **Science:** $I = V / R$, $P = V \cdot I$; overheating detection when $P > 2.0\text{ W}$.
   - **Controls & UI:** Voltage slider (`0–12 V`), resistance slider (`10–1000 Ω`), switch toggle, `Record Point`, `Reset`, `Finish`, animated circuit `Canvas` (live wire state, switch, overheating resistor glow).
   - **Goal:** Record 3 distinct valid `(V, I)` data points without overheating.

3. **Reaction Rate and Temperature (`ReactionRateEngine`)**
   - **Science:** $Q_{10} = 2$ kinetics: $t(T) = 30 \cdot 2^{-(T - 25)/10}$ seconds.
   - **Controls & UI:** Temperature slider (`5–80 °C`), `Drop Tablet`, real-time timer tick via `LaunchedEffect`, `Record Trial`, `Next Temp`, `Reset`, `Finish`, animated beaker `Canvas` (temperature-tinted water, shrinking tablet, rising $\text{CO}_2$ bubbles) + scalding warning $\ge 60\ ^\circ\text{C}$.
   - **Goal:** Record 3 trials at distinct water temperatures.

---

## 4. Tests & Build Verification
- **Unit Tests (`app/src/test/java/com/example/chemicslab/`):**
  - `ExperimentMapperAndSafeCallTest`: `docs/sample_response.json` decoding, `null`/unknown field defaults, `SocketTimeoutException` → `DataError.Timeout`, `IOException` → `DataError.NoConnection`, `CancellationException` rethrow.
  - `OfflineFirstExperimentRepositoryTest`: offline `addExperiment` keeps `PENDING` + schedules sync, empty cache offline emits `DataError.NoConnection`, cached data emits offline, `setFavorite` + `syncPending`.
  - `TitrationEngineTest`, `OhmsLawEngineTest`, `ReactionRateEngineTest`.
  - Existing `AddExperimentUseCaseTest`, `GetRecommendedExperimentsUseCaseTest`.
- **Latest Verification:** `.\gradlew.bat testDebugUnitTest assembleDebug` — **BUILD SUCCESSFUL**.

---

## 5. Pending Manual Setup / Verification
- **Supabase Dashboard:** Ensure `experiments` table has RLS enabled with `SELECT`, `INSERT`, and `UPDATE` policies for `anon` (note: `experiments.template_id` in the SQL schema is `NOT NULL REFERENCES experiment_templates(id)`).
- **Secrets:** Set real `SUPABASE_URL` and `SUPABASE_ANON_KEY` in `local.properties`.
- **Emulator Checks:** Verify online/offline caching, Database Inspector (`experiments` + `attempts`), Network Inspector, and Background Task Inspector (`SyncWorker`).
