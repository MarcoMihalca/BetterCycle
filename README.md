# CycleHealth — Smart Cycling Telemetry, On-Device ML & AI Coach

> Aplicație Android nativă (Kotlin + Jetpack Compose Material 3) pentru ciclism, construită pe date reale din **Google Health Connect**, o rețea neuronală **MLP on-device** antrenată pe `806.189` înregistrări reale de ciclism și un **Antrenor AI** conectat la **Google AI Studio (Gemini 2.5 Flash)** cu ghid de comportament editabil în Markdown.

---

## Capturi de Ecran (Android Emulator — Live)

| 1. Ciclism (Google Health Connect) | 2. Analiză ML (On-Device MLP) | 3. Antrenor AI (Google AI Studio) |
| :---: | :---: | :---: |
| ![Dashboard Ciclism](docs/screenshots/01_ciclism_dashboard.png) | ![Analiză ML Efort](docs/screenshots/02_analiza_ml.png) | ![Antrenor AI Gemini](docs/screenshots/03_antrenor_ai.png) |
| Distanță pedalată, viteză medie, timp pe bicicletă, puls & zonă cardiacă Z1–Z5, preview ML, calorii, pași și ture recente. | Scor efort (0–100), risc oboseală, ore recuperare, cadență optimă (RPM), pregătire și simulare live *„Ce-ar fi dacă?”*. | Chat contextual în română alimentat de Gemini 2.5 Flash + date reale Health Connect & ML + ghid editabil `ai_coach_persona.md`. |

---

## Structura Repository-ului

```text
Calcul Mobil/
├── HealthConnectApp/                        # Aplicația principală CycleHealth (curată, self-explanatory)
│   ├── ml/train_effort_model.py             # Antrenare MLP în Python pur (streaming pe 806k+ rânduri reale)
│   └── app/src/main/
│       ├── assets/
│       │   ├── cycling_effort_model.json    # Ponderile antrenate ale rețelei MLP 6→12→6→4 + metrici validare
│       │   └── ai_coach_persona.md          # Manualul de personalitate, ton și siguranță al Antrenorului AI
│       └── java/ro/utcn/healthconnectapp/
│           ├── data/                        # HealthConnectClientWrapper, HealthModels, ApiKeyStore
│           ├── ml/                          # CyclingEffortMlEngine (inferență locală MLP), CyclingMlModels
│           ├── ai/                          # GeminiCoachClient (HTTPS Gemini 2.5 Flash + systemInstruction)
│           ├── ui/                          # HealthViewModel, Theme, componente și cele 3 ecrane
│           └── MainActivity.kt              # Entry point + permisiuni Health Connect
├── demo_ai/                                 # Prototipul inițial + prezentare PowerPoint
├── docs/
│   ├── screenshots/                         # Capturi reale din aplicație
│   └── superpowers/plans/                   # Planurile de implementare Superpowers
└── README.md
```

---

## Ce face fiecare modul

### 1. Google Health Connect (100% real, on-device)
- Citește direct din sistemul oficial **Google Health Connect** (`aggregate()` + `readRecords()`): **Distanță**, **Sesiuni de ciclism & exerciții**, **Puls (Medie / Min / Max + Zonă cardiacă Tanaka Z1–Z5)**, **Calorii arse** și **Pași**.
- Include `PrivacyRationaleActivity` (obligatoriu pe Android 14+) și un helper de emulator (`⋮ → Date test ciclism (Emulator)`) care scrie o tură realistă (*Tură Ciclism — Feleacu*, 24,6 km, 58 min, 116–168 BPM) prin API-ul oficial `HealthConnectClient.insertRecords(...)`.

### 2. Model ML On-Device (Rețea Neuronală MLP)
- Antrenat direct pe setul real UCI/Figshare `archive/cycling_master_dataset.csv` prin [train_effort_model.py](HealthConnectApp/ml/train_effort_model.py) (zero dependențe externe Python):
  - **806.189** rânduri scanate în streaming → **654.954** curse valide filtrate (`flat`, `hilly`, `mountainous`, `mixed`)
  - **4.944** eșantioane de antrenare / **1.236** de validare (split 80/20), 240 epoci
  - **Arhitectură**: `MLP 6 → 12 (ReLU) → 6 (ReLU) → 4 (Sigmoid)`
  - **Performanță validare**: `Val MSE = 0.000409` · `Val MAE Efort = 1,89 puncte` (din 100)
- Rulează 100% local pe dispozitiv în [CyclingEffortMlEngine.kt](HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ml/CyclingEffortMlEngine.kt), estimând: **Scor Efort**, **Nivel Efort**, **Risc Oboseală (%)**, **Recuperare recomandată (ore)**, **Cadență optimă (RPM)** și **Pregătire (Readiness)**.

### 3. Antrenor AI (Google AI Studio — Gemini 2.5 Flash)
- Conectat prin HTTPS în [GeminiCoachClient.kt](HealthConnectApp/app/src/main/java/ro/utcn/healthconnectapp/ai/GeminiCoachClient.kt), injectând automat telemetria reală Health Connect + predicția ML.
- Comportamentul, tonul, structura răspunsurilor (90–160 cuvinte, text simplu, anti-linguşeală) și limitele medicale sunt definite în fișierul editabil [ai_coach_persona.md](HealthConnectApp/app/src/main/assets/ai_coach_persona.md), trimis în câmpul oficial `systemInstruction`.
- Cheia gratuită de la [aistudio.google.com/apikey](https://aistudio.google.com/apikey) poate fi lipită direct în aplicație (salvată local în `SharedPreferences`) sau configurată în `HealthConnectApp/local.properties` (`GEMINI_API_KEY=...`).

---

## Rulare Rapidă (Android Studio / Emulator)

1. Deschide folderul **`HealthConnectApp/`** în Android Studio (JDK 17, Gradle 8.7).
2. Pornește un emulator **Android 14+ (API 34+)** — Google Health Connect vine preinstalat.
3. Rulează aplicația, acordă permisiunile Health Connect și apasă `⋮ → Date test ciclism (Emulator)` pentru a popula imediat tura demo prin `insertRecords()`.
4. *(Opțional)* Lipește cheia ta Google AI Studio în tab-ul **Antrenor AI** pentru a testa chat-ul contextual.

### Teste Unitare & Build
```bash
cd HealthConnectApp
gradle :app:assembleDebug :app:testDebugUnitTest
```
Include 3 suite de teste unitare: `HealthModelsTest`, `CyclingEffortMlEngineTest` și `GeminiCoachPromptTest`.
