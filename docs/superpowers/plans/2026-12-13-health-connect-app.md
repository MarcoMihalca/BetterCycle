# HealthConnectApp Implementation Plan

> **For agentic workers:** REQUIRED EXECUTION METHOD: User requested **swarm** execution with **impeccable** design craft and an **impeccable critique** pass after implementation. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a simplistic, complete, self-explanatory Android app in `HealthConnectApp/` that reads and displays real user health metrics (Steps, Heart Rate, Total Calories, Distance, Exercise Sessions) directly from Google Health Connect on-device, with zero overengineering and no fake mock data.

**Architecture:** Clean, flat 2-layer MVVM (`data/` + `ui/`) using Kotlin, Jetpack Compose Material 3, Coroutines/`StateFlow`, and the official AndroidX Health Connect SDK (`1.1.0-alpha07`). No DI framework, no database, no multi-module boilerplate — just 10 focused, single-responsibility Kotlin files that anyone can read and explain in minutes.

**Tech Stack:** Kotlin 1.9.22, Android Gradle Plugin 8.5.2, Gradle 8.7, Jetpack Compose BOM 2024.02.02, Material 3, `androidx.health.connect:connect-client:1.1.0-alpha07`, JUnit 4.

**Spec:** User request in conversation (`HealthConnectApp/` standalone folder, real Google Health Connect connection, simplistic & self-explanatory structure, Impeccable Operate-mode UI + Impeccable Critique).

## Global Constraints

- Location: standalone Android project in `HealthConnectApp/` (do not modify `demo_ai/` or `Dezvoltare/`).
- SDK versions: `compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`, Java/Kotlin JVM target `17` (matches cached toolchain in `demo_ai/`).
- No mock/fake health data in the UI: 100% real reads via `HealthConnectClient`.
- All UI copy in clear, natural Romanian (consistent with the user's coursework).
- Impeccable Operate-mode design: restrained palette (clean neutral ground + single purposeful accent + semantic status colors), clear typographic hierarchy, tabular numerals for metrics, skeleton/loading states, actionable empty/permission states, Light & Dark theme support.
- Package name: `ro.utcn.healthconnectapp`.

## Review Focus

1. **Health Connect unavailable or needs update (Android ≤ 13 without app installed):** Must detect `SDK_UNAVAILABLE` vs `SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED` and show a clear action button opening Play Store (`com.google.android.apps.healthdata`) instead of crashing.
2. **Partial or denied permissions:** If the user grants only some permissions (e.g., Steps but not Heart Rate) or denies all, the app must never crash with `SecurityException`; it must cleanly prompt for missing permissions or show granted metrics safely.
3. **Android 14+ Privacy Rationale requirement:** Android 14+ requires both `ACTION_SHOW_PERMISSIONS_RATIONALE` and `android.intent.action.VIEW_PERMISSION_USAGE` with `HEALTH_PERMISSIONS` category in `AndroidManifest.xml`, otherwise Health Connect refuses permission requests.
4. **Empty data in selected time window (0 records):** Must distinguish between "connected with 0 records today" (helpful empty state + shortcut to Health Connect Settings to connect Google Fit/Samsung Health) and "error / not connected".
5. **Heart rate aggregation & formatting edge cases:** Empty samples list, single sample, large step counts (`12.450`), zero distance (`0,0 km`), and unknown exercise session types must format cleanly without `NaN`, `0` min BPM, or uncaught exceptions.

---

## File Structure

```text
HealthConnectApp/
├── build.gradle.kts                                         # Root Gradle plugins (AGP 8.5.2, Kotlin 1.9.22)
├── settings.gradle.kts                                      # Project name & repositories
├── gradle.properties                                        # AndroidX & JVM settings
├── local.properties                                         # Local Android SDK path
├── gradle/wrapper/                                          # Gradle 8.7 wrapper (reused from demo_ai)
├── README.md                                                # Ghid simplu: structură + conectare cu Google Health real
└── app/
    ├── build.gradle.kts                                     # Minimal dependencies (Compose M3, Health Connect, JUnit)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml                          # Permisiuni Health Connect, <queries>, PrivacyRationaleActivity
        │   ├── res/values/strings.xml                       # App name & strings
        │   ├── res/values/themes.xml                        # Base XML theme
        │   └── java/ro/utcn/healthconnectapp/
        │       ├── MainActivity.kt                          # Activity principală + launcher permisiuni Health Connect
        │       ├── data/
        │       │   ├── HealthModels.kt                      # Modele simple + funcții pure de agregare/formatare
        │       │   └── HealthConnectClientWrapper.kt        # Wrapper curat peste HealthConnectClient (citire reală)
        │       └── ui/
        │           ├── HealthViewModel.kt                   # StateFlow + logică refresh & filtrare Azi / 7 Zile
        │           ├── theme/Theme.kt                       # Sistem vizual Impeccable (Operate mode, Light & Dark)
        │           ├── components/MetricCard.kt             # Card metrică reutilizabil (numere tabulare, ierarhie clară)
        │           ├── components/ExerciseRow.kt            # Rând sesiune exercițiu (tip, durată, oră/dată)
        │           ├── components/StatusBanner.kt           # Stări acționabile: indisponibil, permisiuni, gol, eroare
        │           └── screens/
        │               ├── DashboardScreen.kt               # Ecranul principal: header, filtru timp, grid metrici, sesiuni
        │               └── PrivacyRationaleActivity.kt      # Ecran informativ de confidențialitate cerut de Android
        └── test/
            └── java/ro/utcn/healthconnectapp/
                └── HealthModelsTest.kt                      # Unit tests pentru agregare, formatare și edge cases
```

---

### Task 1: Project Scaffold, Gradle Config & Android Manifest

**Files:**
- Create: `HealthConnectApp/build.gradle.kts`
- Create: `HealthConnectApp/settings.gradle.kts`
- Create: `HealthConnectApp/gradle.properties`
- Create: `HealthConnectApp/local.properties`
- Create: `HealthConnectApp/gradle/wrapper/gradle-wrapper.properties` (and copy `gradle-wrapper.jar`, `gradlew`, `gradlew.bat` from `demo_ai/`)
- Create: `HealthConnectApp/app/build.gradle.kts`
- Create: `HealthConnectApp/app/src/main/AndroidManifest.xml`
- Create: `HealthConnectApp/app/src/main/res/values/strings.xml`
- Create: `HealthConnectApp/app/src/main/res/values/themes.xml`

**Interfaces:**
- Produces: Compilable Gradle Android project (`ro.utcn.healthconnectapp`) with Health Connect SDK `1.1.0-alpha07`, Jetpack Compose Material 3, and all required manifest declarations (`READ_STEPS`, `READ_HEART_RATE`, `READ_TOTAL_CALORIES_BURNED`, `READ_DISTANCE`, `READ_EXERCISE`, `<queries>`, `PrivacyRationaleActivity` intent filters).

- [ ] **Step 1: Create root Gradle files and copy Gradle 8.7 wrapper from `demo_ai/`**
- [ ] **Step 2: Create `app/build.gradle.kts` with minimal dependencies (no Room, no Hilt, no TFLite, no Maps) plus `junit:junit:4.13.2` for unit tests**
- [ ] **Step 3: Create `AndroidManifest.xml` with all 5 Health Connect read permissions, `<queries>` for `com.google.android.apps.healthdata`, `MainActivity`, and `PrivacyRationaleActivity` (both Android ≤ 13 `ACTION_SHOW_PERMISSIONS_RATIONALE` and Android 14+ `VIEW_PERMISSION_USAGE` alias)**
- [ ] **Step 4: Create `strings.xml` and `themes.xml`**

---

### Task 2: Data Models, Pure Formatters/Aggregators & Unit Tests (TDD)

**Files:**
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/data/HealthModels.kt`
- Test: `HealthConnectApp/app/src/test/java/ro/utcn/healthconnectapp/HealthModelsTest.kt`

**Interfaces:**
- Produces:
  - `enum class TimeRange(val label: String, val days: Long)` (`TODAY`, `LAST_7_DAYS`)
  - `enum class HealthConnectAvailability` (`AVAILABLE`, `NOT_INSTALLED`, `UPDATE_REQUIRED`, `NOT_SUPPORTED`)
  - `data class HeartRateSummary(val averageBpm: Int, val minBpm: Int, val maxBpm: Int, val sampleCount: Int)`
  - `data class ExerciseItem(val title: String, val typeLabel: String, val durationMinutes: Long, val startTimeFormatted: String)`
  - `data class HealthDashboardData(val steps: Long, val heartRate: HeartRateSummary?, val totalCaloriesKcal: Double, val distanceMeters: Double, val exercises: List<ExerciseItem>, val lastUpdatedLabel: String)`
  - `sealed interface HealthUiState` (`Loading`, `Unavailable(val availability: HealthConnectAvailability)`, `NeedsPermissions(val grantedCount: Int, val totalCount: Int)`, `Ready(val data: HealthDashboardData, val timeRange: TimeRange, val isRefreshing: Boolean)`, `Error(val message: String)`)
  - Pure helper functions: `summarizeHeartRate(samples: List<Long>): HeartRateSummary?`, `formatSteps(steps: Long): String`, `formatDistanceKm(meters: Double): String`, `formatCalories(kcal: Double): String`, `formatDuration(minutes: Long): String`, `mapExerciseTypeLabel(exerciseType: Int): String`, `HealthDashboardData.isEmpty(): Boolean`

- [ ] **Step 1: Write `HealthModelsTest.kt` covering all Review Focus edge cases**
  - `summarizeHeartRate_emptyList_returnsNull`
  - `summarizeHeartRate_singleSample_returnsEqualMinAvgMax`
  - `summarizeHeartRate_multipleSamples_computesExactStats`
  - `formatSteps_formatsThousandsCleanly`
  - `formatDistanceKm_handlesZeroAndDecimals`
  - `formatDuration_formatsMinutesAndHours`
  - `mapExerciseTypeLabel_mapsKnownAndUnknownTypes`
  - `dashboardData_isEmpty_trueWhenAllZeroAndNoExercises`
- [ ] **Step 2: Implement `HealthModels.kt` with clean, self-explanatory Kotlin types and pure functions**
- [ ] **Step 3: Run unit tests**
  - Run: `.\gradlew.bat :app:testDebugUnitTest` inside `HealthConnectApp/`
  - Expected: `BUILD SUCCESSFUL` and all tests in `HealthModelsTest` pass.

---

### Task 3: Real Google Health Connect Wrapper & ViewModel

**Files:**
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/data/HealthConnectClientWrapper.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/HealthViewModel.kt`

**Interfaces:**
- Consumes: `HealthModels.kt`
- Produces:
  - `class HealthConnectClientWrapper(private val context: Context)`:
    - `val requiredPermissions: Set<String>` (5 read permissions: Steps, HeartRate, TotalCaloriesBurned, Distance, ExerciseSession)
    - `fun checkAvailability(): HealthConnectAvailability`
    - `suspend fun getGrantedPermissions(): Set<String>`
    - `suspend fun readDashboardData(timeRange: TimeRange): HealthDashboardData` (uses `aggregate()` for Steps, TotalCaloriesBurned, Distance and `readRecords()` for HeartRateRecord & ExerciseSessionRecord; wraps individual metric reads safely so missing/partial data never crashes the whole screen)
  - `class HealthViewModel(application: Application) : AndroidViewModel(application)`:
    - `val uiState: StateFlow<HealthUiState>`
    - `val requiredPermissions: Set<String>`
    - `fun checkAndLoad()`
    - `fun onPermissionsResult(granted: Set<String>)`
    - `fun selectTimeRange(range: TimeRange)`
    - `fun refresh()`

- [ ] **Step 1: Implement `HealthConnectClientWrapper.kt` with clear comments explaining each Health Connect API call (`getSdkStatus`, `getOrCreate`, `aggregate`, `readRecords`)**
- [ ] **Step 2: Implement `HealthViewModel.kt` managing `StateFlow<HealthUiState>` cleanly without overengineering**

---

### Task 4: Impeccable Operate-Mode UI, Components & Activities

**Files:**
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/theme/Theme.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/components/MetricCard.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/components/ExerciseRow.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/components/StatusBanner.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/screens/DashboardScreen.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/screens/PrivacyRationaleActivity.kt`
- Create: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/MainActivity.kt`
- Create: `HealthConnectApp/README.md`

**Interfaces:**
- Consumes: `HealthModels.kt`, `HealthViewModel.kt`
- Produces:
  - Complete, cohesive Operate-mode Jetpack Compose UI (following `impeccable/reference/operate.md` and `impeccable/reference/craft-floor.md`):
    - Restrained neutral canvas (warm slate-white in Light, deep charcoal in Dark — not pure black/neon slop), crisp hairline borders, single calm clinical-teal accent (`#0D9488` / `#2DD4BF`), semantic heart-rate rose only for pulse indicators.
    - Tabular numerals (`fontFeatureSettings = "tnum"`) on every metric value so numbers align cleanly and don't jitter on refresh.
    - Segmented time-range toggle (`Azi` / `Ultimele 7 zile`), hero Steps + Heart Rate section, 2-column compact metric grid (Calories, Distance), recent Exercise Sessions list, subtle skeleton loading state, and clear actionable states for Unavailable / Permissions / Empty Data (with direct shortcut to Health Connect Settings).
  - `MainActivity.kt` wiring `PermissionController.createRequestPermissionResultContract()` and opening Play Store or Health Connect Settings via standard Android `Intent`.
  - `README.md` with step-by-step instructions in Romanian on how to connect the user's real phone & Google Health Connect.

- [ ] **Step 1: Read `impeccable/reference/craft-floor.md` before writing UI code**
- [ ] **Step 2: Implement `Theme.kt`, `MetricCard.kt`, `ExerciseRow.kt`, and `StatusBanner.kt`**
- [ ] **Step 3: Implement `DashboardScreen.kt`, `PrivacyRationaleActivity.kt`, and `MainActivity.kt`**
- [ ] **Step 4: Write `HealthConnectApp/README.md` explaining the folder structure and how to connect real Google Health Connect data**
- [ ] **Step 5: Compile full debug APK & run unit tests**
  - Run: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` inside `HealthConnectApp/`
  - Expected: `BUILD SUCCESSFUL` with 0 compilation errors and all unit tests passing.

---

### Task 5: Impeccable Critique & Polish Pass

**Files:**
- Review: All files in `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/` and `MainActivity.kt`
- Polish: Any priority issues surfaced by the Impeccable Critique.

- [ ] **Step 1: Run `impeccable` Critique (Assessment A — native Android method) across the built UI**
  - Evaluate Design Specificity, Holistic Design, Cognitive Load, Emotional Journey, and score all 10 Nielsen Heuristics (0–4).
- [ ] **Step 2: Fix any priority issues (score ≥ 2 or high-impact UX gaps) found during the critique**
- [ ] **Step 3: Re-verify `:app:assembleDebug` and `:app:testDebugUnitTest` pass cleanly**
- [ ] **Step 4: Present the final Impeccable Critique report & setup guide to the user**
