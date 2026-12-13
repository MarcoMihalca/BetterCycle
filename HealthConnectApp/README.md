# CycleHealth

Aplicație Android (Kotlin + Jetpack Compose Material 3) pentru **ciclism și telemetrie fiziologică**, construită pe trei piloni integrați:

1. **Google Health Connect (Ciclism)** — citește date reale direct de pe dispozitiv (distanță pedalată, viteză medie, timp pe bicicletă, ritm cardiac, calorii, pași și sesiuni de ciclism).
2. **Rețea Neuronală MLP On-Device (`Analiză ML`)** — model antrenat prin backpropagation pe setul real `archive/cycling_master_dataset.csv` (`ml/train_effort_model.py` -> `app/src/main/assets/cycling_effort_model.json`) cu inferență nativă în Kotlin pur (`CyclingEffortMlEngine.kt`), plus simulare live **„Ce-ar fi dacă?”**.
3. **Antrenor AI (`Google AI Studio / Gemini`)** — chat contextual pentru ciclism ghidat de un fișier editabil de comportament (`app/src/main/assets/ai_coach_persona.md`), care combină automat telemetria Health Connect și predicția ML în `systemInstruction` pentru `gemini-2.5-flash`.

---

## Capturi de ecran

| Ciclism (Health Connect) | Analiză ML (On-Device) | Antrenor AI (Gemini) |
| :---: | :---: | :---: |
| ![Ciclism](../docs/screenshots/01_ciclism_dashboard.png) | ![Analiză ML](../docs/screenshots/02_analiza_ml.png) | ![Antrenor AI](../docs/screenshots/03_antrenor_ai.png) |

---

## 1. Structura proiectului

```text
HealthConnectApp/
├── build.gradle.kts                                         # Plugin-uri Gradle root (AGP 8.5.2, Kotlin 1.9.22)
├── settings.gradle.kts                                      # Configurație proiect și repository-uri
├── gradle.properties                                        # Configurații JVM și AndroidX
├── local.properties                                         # Calea Android SDK + opțional GEMINI_API_KEY
├── ml/
│   └── train_effort_model.py                                # Trainer MLP în Python pur (6 -> 12 -> 6 -> 4)
└── app/
    ├── build.gradle.kts                                     # Compose Material 3, Health Connect SDK, BuildConfig, JUnit
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml                          # Permisiuni Health Connect + INTERNET, PrivacyRationaleActivity
        │   ├── assets/cycling_effort_model.json             # Greutăți MLP și statistici de normalizare exportate
        │   ├── assets/ai_coach_persona.md                   # Ghid editabil de comportament și personalitate pentru Antrenorul AI
        │   ├── res/values/strings.xml                       # Numele aplicației (CycleHealth)
        │   └── java/ro/utcn/healthconnectapp/
        │       ├── MainActivity.kt                          # Activity principală + conectare HealthViewModel
        │       ├── data/
        │       │   ├── HealthModels.kt                      # Modele ciclism/sănătate, stări UI, ChatMessage, AiCoachUiState
        │       │   ├── HealthConnectClientWrapper.kt        # Wrapper HealthConnectClient + date test ciclism pe emulator
        │       │   └── ApiKeyStore.kt                       # Stocare locală cheie Gemini (SharedPreferences + BuildConfig fallback)
        │       ├── ml/
        │       │   ├── CyclingMlModels.kt                   # EffortLevel, CyclingMlInput, CyclingEffortPrediction
        │       │   └── CyclingEffortMlEngine.kt             # Inferență MLP on-device (Kotlin pur) + zone cardiace
        │       ├── ai/
        │       │   └── GeminiCoachClient.kt                 # Client REST Google AI Studio (Gemini) cu context ciclism + ML
        │       └── ui/
        │           ├── HealthViewModel.kt                   # StateFlow-uri pentru Health Connect, ML (inclusiv What-If) și AI Coach
        │           ├── theme/Theme.kt                       # Sistem vizual Light & Dark (clinical-teal + rose HR)
        │           ├── components/MetricCard.kt             # Metrici cycling-first, MlEffortPreviewStrip și skeleton loading
        │           ├── components/ExerciseRow.kt            # Rând listă pentru sesiuni de ciclism și exerciții
        │           ├── components/StatusBanner.kt           # Stări acționabile: indisponibil, permisiuni, gol, eroare
        │           └── screens/
        │               ├── DashboardScreen.kt               # Scaffold cu 3 tab-uri: Ciclism, Analiză ML, Antrenor AI
        │               ├── MlEffortScreen.kt                # Predicție MLP, tabel metrici 2x2 și simulare „Ce-ar fi dacă?”
        │               ├── AiCoachScreen.kt                 # Configurare cheie API, chip-uri rapide și chat cu Gemini
        │               └── PrivacyRationaleActivity.kt      # Ecran de confidențialitate cerut de Health Connect
        └── test/
            └── java/ro/utcn/healthconnectapp/
                ├── HealthModelsTest.kt                      # Teste unitare formatare și agregare Health Connect
                ├── CyclingEffortMlEngineTest.kt             # Teste unitare inferență MLP, monotonie și edge cases
                └── GeminiCoachPromptTest.kt                 # Teste unitare prompt contextual și parsare răspunsuri
```

---

## 2. Configurare Google AI Studio (Gemini API Key)

Antrenorul AI folosește o cheie gratuită din **Google AI Studio**:

1. Generează o cheie API gratuită la `https://aistudio.google.com/apikey`.
2. Alege una dintre cele două variante:
   - **Direct în aplicație (recomandat):** deschide tab-ul **Antrenor AI**, lipește cheia în bara de configurare și apasă **„Salvează cheia”** (cheia este stocată exclusiv local pe dispozitiv).
   - **La compilare (opțional):** adaugă în `HealthConnectApp/local.properties`:
     ```properties
     GEMINI_API_KEY=AIza...
     ```
     Dacă lipsește din `local.properties`, proiectul compilează fără erori și permite introducerea cheii direct în aplicație.

---

## 3. Antrenarea modelului ML pe setul real de date (opțional)

Modelul MLP (`6 -> 12 -> 6 -> 4`, ReLU + Sigmoid) este antrenat direct pe setul real de ciclism `archive/cycling_master_dataset.csv` și inclus în `app/src/main/assets/cycling_effort_model.json` împreună cu metadatele de proveniență și eroarea de validare (`valMse`).

Pentru a reantrena local modelul cu Python 3 (fără dependențe externe):

```bash
python ml/train_effort_model.py
```

Pipeline-ul `archive/cycling_master_dataset.csv` -> `ml/train_effort_model.py` -> `app/src/main/assets/cycling_effort_model.json` citește CSV-ul în streaming, stratifică turele pe tipuri de teren și intensități realiste, aplică split 80/20 train/validation, rulează backpropagation și exportă greutățile finale.

---

## 4. Personalizarea comportamentului Antrenorului AI (`ai_coach_persona.md`)

Modul în care vorbește, raționează și prioritizează siguranța Antrenorul AI este definit în fișierul Markdown:

- `HealthConnectApp/app/src/main/assets/ai_coach_persona.md`

Poți edita direct acest fișier (ton, structură, reguli fiziologice pentru oboseală, limite medicale sau exemple „Așa DA / Așa NU”). La rulare, `GeminiCoachClient.fromAssets(context)` îl încarcă în UTF-8 și îl trimite alături de telemetria live Google Health Connect și predicția ML în câmpul oficial `systemInstruction` al API-ului Gemini.

---

## 5. Rulare și testare pe Android Emulator (API 34+)

1. Deschide `HealthConnectApp/` în **Android Studio** și selectează un emulator cu **Android 14+ (API 34+)**.
2. Rulează aplicația (`Run 'app'`) sau din terminal:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
3. În tab-ul **Ciclism**, apasă **„Conectează Google Health Connect”** și acordă permisiunile.
4. Din meniul `⋮` -> **„Date test ciclism (Emulator)”** (sau butonul din starea goală) poți insera o tură realistă de ciclism prin API-ul oficial `HealthConnectClient.insertRecords()`, care alimentează instant toate cele 3 tab-uri (**Ciclism**, **Analiză ML** și **Antrenor AI**).
5. În tab-ul **Analiză ML**, poți mișca sliderele **„Ce-ar fi dacă?”** (Puls mediu, Distanță, Durată) pentru a observa recalcularea live a rețelei neuronale pe dispozitiv.
