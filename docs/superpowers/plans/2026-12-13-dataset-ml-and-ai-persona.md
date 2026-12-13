# CycleHealth — Real Dataset ML Training & AI Coach Persona Plan

> **For agentic workers:** User requested **superpowers + impeccable + swarm** execution to train the on-device MLP model on `archive/cycling_master_dataset.csv` and define an explicit Markdown persona/behavior guide for the Gemini AI Coach.

**Goal:** Retrain the on-device `CycleHealth` MLP effort/fatigue/cadence/readiness model directly on the user's real 806,189-row `archive/cycling_master_dataset.csv` dataset (with train/validation split and recorded provenance), and author `app/src/main/assets/ai_coach_persona.md` wired into `GeminiCoachClient`'s `systemInstruction` so Gemini acts as an authentic, disciplined Romanian cycling coach.

**Architecture:**
- `HealthConnectApp/ml/train_effort_model.py`: Streams `archive/cycling_master_dataset.csv` (pure Python 3 stdlib, zero external dependencies), filters valid finished rides (`data_quality_flag == "OK"`, `race_status == "finished"`), extracts stratified samples across `flat`, `hilly`, `mountainous`, and `mixed` terrains (plus scaled everyday-length cycling sessions derived from real terrain/speed/power profiles), splits 80/20 train/validation, trains the `6 -> 12 ReLU -> 6 ReLU -> 4 Sigmoid` MLP, and exports weights + real dataset provenance + validation MSE into `app/src/main/assets/cycling_effort_model.json`.
- `HealthConnectApp/app/src/main/assets/ai_coach_persona.md`: Complete, editable Markdown specification of the AI Coach's identity, tone, response structure, data-citation rules, safety/medical boundaries, and good-vs-bad Romanian coaching examples.
- `GeminiCoachClient.kt`: Loads `ai_coach_persona.md` from `assets/` (injectable for JVM unit tests) and passes it + live Health Connect & ML telemetry as Gemini's official `systemInstruction` JSON object, keeping `contents` clean for actual conversation turns.

**Tech Stack:** Python 3.14 stdlib (`csv`, `math`, `random`, `json`), Kotlin 1.9.22, AndroidX Compose Material 3, JUnit 4.

## Global Constraints

- Keep the existing `CyclingEffortMlEngine` 6-input -> 4-output interface (`CyclingMlInput` -> `CyclingEffortPrediction`) 100% compatible with the app UI and Health Connect telemetry.
- Do not add heavy Python or Android dependencies.
- Keep `ai_coach_persona.md` in `HealthConnectApp/app/src/main/assets/ai_coach_persona.md` so it is both bundled into the APK and easy for the user to inspect/edit.
- All unit tests (`HealthModelsTest`, `CyclingEffortMlEngineTest`, `GeminiCoachPromptTest`) and `:app:assembleDebug` must pass with 0 errors and 0 Kotlin warnings.

## Review Focus

1. **Real dataset streaming performance & hygiene:** `cycling_master_dataset.csv` is ~340 MB (806,189 rows). The trainer must stream row-by-row with `csv.DictReader` (never load all 806k rows into RAM at once), skip malformed/incomplete rows safely, and complete training in under ~30 seconds.
2. **Generalization from pro races to amateur Health Connect rides:** Pro races average 120–200 km at 38–44 km/h, whereas Health Connect users ride 10–60 km at 18–30 km/h. Training must derive physics-grounded power/HR/calories from real dataset rows AND include realistic recreational-scale rides anchored in the dataset's empirical terrain/gradient/weather distributions so the MLP stays accurate and strictly monotonic on 10–60 km rides too.
3. **Gemini `systemInstruction` JSON schema:** Gemini REST API expects top-level `"systemInstruction": { "parts": [{ "text": "..." }] }` separate from `"contents"` — verify this in `GeminiCoachPromptTest` so the persona is always respected without polluting chat turns.
4. **Persona file loading safety:** `GeminiCoachClient.fromAssets(context)` must safely read `ai_coach_persona.md` with UTF-8 encoding and fall back cleanly if an asset read ever fails in tests.
5. **UI transparency:** `MlEffortScreen`'s footer should honestly reflect that the model was trained on `cycling_master_dataset.csv` with its real validation MSE.

---

### Task 1: Retrain MLP on `archive/cycling_master_dataset.csv` (`dataset-ml-trainer`)

**Files:**
- Modify: `HealthConnectApp/ml/train_effort_model.py`
- Regenerate: `HealthConnectApp/app/src/main/assets/cycling_effort_model.json`
- Modify: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ml/CyclingEffortMlEngine.kt` (parse & expose `datasetSource` and `valMse` in `modelSummary`)
- Modify: `HealthConnectApp/app/src/test/java/ro/utcn/healthconnectapp/CyclingEffortMlEngineTest.kt` (assert `modelSummary` mentions `cycling_master_dataset.csv`, plus keep all monotonicity, zero-input, and bounds tests green)

- [ ] **Step 1: Update `train_effort_model.py` to stream `archive/cycling_master_dataset.csv`, compute physics-grounded HR/power/calories from real speed, gradient, elevation, weather & rider age, stratify across terrain types + amateur-scale rides, train with 80/20 train/val split, and export `cycling_effort_model.json` with provenance metadata**
- [ ] **Step 2: Run `python HealthConnectApp/ml/train_effort_model.py` and verify validation MSE < 0.015 and calibrated bands (Recovery < Endurance < Tempo < Threshold)**
- [ ] **Step 3: Update `CyclingEffortMlEngine.kt` to include dataset provenance (`cycling_master_dataset.csv`) & `valMse` in `modelSummary`, and update `CyclingEffortMlEngineTest.kt`**

---

### Task 2: Author `ai_coach_persona.md` & Upgrade `GeminiCoachClient` (`ai-persona-engineer`)

**Files:**
- Create: `HealthConnectApp/app/src/main/assets/ai_coach_persona.md`
- Modify: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ai/GeminiCoachClient.kt` (accept `personaMarkdown: String`, add `companion object { fun fromAssets(context: Context): GeminiCoachClient }`, send persona + live telemetry via official top-level `"systemInstruction"` in `buildRequestJson()`)
- Modify: `HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ui/HealthViewModel.kt` (instantiate `GeminiCoachClient.fromAssets(application)`)
- Modify: `HealthConnectApp/app/src/test/java/ro/utcn/healthconnectapp/GeminiCoachPromptTest.kt` (load real `app/src/main/assets/ai_coach_persona.md`, verify `systemInstruction` contains persona rules + cycling telemetry + ML prediction, and `contents` has clean turn alternation)
- Modify: `HealthConnectApp/README.md` (document the real `cycling_master_dataset.csv` training pipeline and `ai_coach_persona.md`)

---

### Task 3: Impeccable Critique, Build Verification & Polish (`persona-critic` + coordinator)

- [ ] **Step 1: Run `:app:assembleDebug :app:testDebugUnitTest` and verify 0 errors, 0 Kotlin warnings, all tests green**
- [ ] **Step 2: Run Impeccable Critique on `ai_coach_persona.md` + `MlEffortScreen.kt` + `AiCoachScreen.kt` (clarity, copy quality, trust/provenance, and UX alignment)**
- [ ] **Step 3: Apply any priority polish fixes and re-verify `:app:assembleDebug :app:testDebugUnitTest`**
