# Antara (अन्तरा) — Pre-Therapy Clinical Intake & NLP Intelligence Platform
# Antara (अन्तरा) — Private, Offline Reflection App for Women

[![Python](https://img.shields.io/badge/Python-3.10+-3776AB?style=flat-square&logo=python&logoColor=white)](https://www.python.org/)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.100+-009688?style=flat-square&logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com/)
[![Clinical NLP](https://img.shields.io/badge/NLP-Clinical%20Linguistics-8A2BE2?style=flat-square)](#)
[![Privacy First](https://img.shields.io/badge/Privacy-Volatile%20Memory%20Erasure-success?style=flat-square)](#)
[![Platform](https://img.shields.io/badge/Platform-Android%20Native-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![Offline First](https://img.shields.io/badge/Privacy-100%25%20Offline%20%26%20Private-2D5A43?style=flat-square)](#)
[![Java](https://img.shields.io/badge/Language-Java%208-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](#)
[![Python NLP](https://img.shields.io/badge/NLP-Computational%20Linguistics-8A2BE2?style=flat-square&logo=python&logoColor=white)](#)
[![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

> **Mandatory Clinical Ethics Notice**:
> *Antara generates automated observational insights strictly from self-reported intake dialogue to assist licensed therapists during pre-consultation review. It does not issue clinical or psychiatric diagnoses, nor does it replace professional therapeutic interventions.*
> **Gentle Note & Non-Clinical Disclaimer**:
> *Antara is a quiet, self-guided reflection companion designed for personal emotional awareness and mindful pauses. It is **not** a clinical diagnostic tool, pre-therapy assessment instrument, or psychiatric medical substitute. Emotional observations in the app are gentle reflections, never clinical diagnoses.*

---

## 🌸 Overview

Entering a first therapy session is intimidating. Patients—particularly women navigating burnout, anxiety, or relational distress—frequently enter therapy carrying conversational facades, minimizing their lived pain (`"it's fine"`, `"probably just in my head"`), or holding back vulnerable thoughts.
**Antara** is a private, on-device mobile reflection space for women. Life can feel hurried, crowded, or heavy. Antara provides a safe, peaceful space to untangle thoughts, acknowledge emotions without pressure or judgment, and take a softer next step.

**Antara** is an ethical, privacy-preserving pre-therapy intake platform that bridges the gap between patient vulnerability and clinical consultation:
Built with an **offline-first, privacy-by-design architecture**, everything you write, feel, and reflect upon remains strictly on your device. There are no user accounts, no cloud servers, no analytics trackers, and no external data leaks.

1. **Patient Intake Interface (`/`)**: A calm, pacing-aware conversational partner that guides the user through 8 calibrated inquiry stages, tracks draft edits to detect self-censorship, and incorporates an immediate crisis safety circuit-breaker.
2. **Therapist Intelligence Portal (`/therapist`)**: An advanced Clinical NLP pipeline that extracts linguistic hedging, emotion trajectory curves, semantic inconsistencies, retracted vulnerabilities, and recurring life triggers—generating an exportable, high-resolution clinical PDF report.
3. **Cryptographic Erasure Protocol**: Zero-knowledge persistent storage. Client dialogue exists only transiently in RAM and is permanently deallocated with memory zeroization (`0x00`) and a SHA-256 audit proof upon session closure.

---

## 🏛️ System Architecture
## ✨ Core Features & Screens

```mermaid
flowchart TD
    subgraph ClientFlow ["Module 1: Patient Conversational Intake (/)"]
        A[Informed Consent & Privacy Check] --> B[8-Stage Adaptive Intake Dialogue]
        B -->|Live Text Stream| C{Crisis Classifier}
        C -->|Trigger Detected| C1[Emergency Circuit-Breaker: Tele-MANAS / KIRAN Helpline]
        C -->|Safe| D[Draft & Edit Diff Tracker]
        D --> E[Completed Intake Transcript]
    end
Antara's interface is crafted with a soothing botanical aesthetic across 7 intuitive screens:

    subgraph NLPEngine ["Module 2: Clinical NLP Analytics Engine"]
        E --> F[Report Synthesizer]
        F --> G1[Linguistic Hedging & Minimization Detector]
        F --> G2[Multi-Stage Emotion & Trajectory Analyzer]
        F --> G3[Cross-Stage Semantic Inconsistency Detector]
        F --> G4[Self-Censorship & Token Edit-Diff Analyzer]
        F --> G5[Domain & Situational Trigger Extractor]
    end
### 1. 🏡 Home (`01 - Home`)
* **Daily Rhythm**: Displays dynamic weekday dates and personalized greetings (`Hi, Athira.`).
* **Gentle Reminders**: Calming daily perspective (*"You don't have to figure it all out today. A little space for yourself is enough."*).
* **Showing Up Streak**: A non-pressuring 7-day circular tracker (*"Your pace is the right pace"*).
* **Reflection Setup**: Select session duration (**2 min**, **5 min**, or **10 min**) and choose focus topics (*Daily routine*, *Stress and overwhelm*, *Low energy or sadness*, *Relationships*, or *General reflection*).
* **Calming Music Shortcut**: Opens your preferred music app for soothing soundscapes.
* **Quick Support Access**: A discrete *Get support* shortcut linking directly to verified human care.

    subgraph OutputsVault ["Outputs & Privacy Preservation"]
        G1 & G2 & G3 & G4 & G5 --> H[Structured 6-Section Clinical Report]
        H --> I[Therapist Interactive Dashboard]
        H --> J[Clinical PDF Generator - ReportLab]
        I & J --> K[Volatile Erasure Vault]
        K --> L[Buffer Overwrite 0x00 + SHA-256 Audit Certificate]
    end
```
### 2. 💭 Reflection (`02 - Reflection`)
* **Arrival Motif**: Gentle breathing focus ring helping you ground before you begin (*"Arrive as you are. Take a breath. There's no rush here."*).
* **Empathetic Conversational Partner**: Pacing-aware on-device NLP that listens with warmth, validates feelings, and adapts dynamically.
* **Suggested Response Starters**: Horizontal quick-reply pills (*"A place to start"*) to ease expression when words are hard to find.
* **Session Pace & Countdown**: Subtle progress indicators and session timer keeping reflection gentle and bounded.
* **Safety Hold Mode**: Automated conversational circuit-breaker that gently pauses and surfaces emergency contacts and crisis helplines if acute distress is detected.

---
### 3. 🌿 Session Summary (`03 - Session summary`)
* **Noticing Space**: A quiet debrief acknowledging the pause you took (*"You made space for yourself. That's something worth noticing."*).
* **Emotional Tone Badge**: Recognizes the dominant tone of your reflection (*Calm & grounded*, *Joy & lightness*, *Tender or low*, or *Stress & overwhelm*).
* **Session Metrics**: Time spent and reflections shared.
* **Personalized Reflection Summary**: Synthesizes the core thoughts shared during the session.
* **Gentle Affirmation & Journal Shortcut**: Encouraging takeaway note with direct access to your local journal.

## 🧠 Key NLP & Clinical Intelligence Components
### 4. 📊 Insights (`04 - Insights`)
* **Quiet Progress**: Observational patterns of your reflections over time.
* **Timeframe Filters**: View your reflections across `All time`, `Past 7 days`, or `Today`.
* **Reflection KPIs**: Total minutes spent reflecting and days showing up.
* **Tones Noticed**: Normalized distribution bars illustrating emotional states without scores, grades, or judgment (*"Feelings aren't scores. Every one belongs."*).
* **Moving with Your Cycle**: Contextual insights and recommendations tailored to your menstrual cycle phase.

### 1. Linguistic Hedging & Minimization Detector (`nlp_engine/hedging_detector.py`)
* **Clinical Purpose**: Identifies conversational downplaying common in patients struggling with perfectionism, imposter syndrome, or relational conditioning.
* **Tracked Categories**:
  * *Downplayers*: `"it's fine"`, `"not a big deal"`, `"probably nothing"`, `"i just overreact"`.
  * *Epistemic Modals & Approximators*: `"i guess"`, `"i suppose"`, `"sort of"`, `"maybe"`.
  * *Diminutives & Reducers*: `"just"`, `"merely"`, `"a tiny bit"`, `"a little"`.
* **Output**: Computes hedging density, answers-hedged ratio, and clinical significance markers.
### 5. 📖 Journal (`05 - Journal`)
* **Quiet Local Archive**: Secure chronological log of your past reflections.
* **Emotion & Topic Filters**: Filter journal entries by emotional tone (*All reflections*, *Calm*, *Reflective*).
* **Reflection Cards**: Clean cards detailing date, time, reflection title, excerpt, duration, and emotion bubbles.
* **100% On-Device**: Stored strictly in local SQLite; never uploaded to any cloud.

### 2. Multi-Stage Emotion & Valence Trajectory (`nlp_engine/emotion_analyzer.py`)
* **Clinical Purpose**: Tracks how the client's internal affective state evolves from polite arrival to deep somatic and relational reflections.
* **Dimensions Analyzed**: *Anxiety/Fear*, *Sadness/Despair*, *Overwhelm/Burnout*, *Guilt/Shame*, *Anger/Resentment*, *Numbness/Detachment*, *Hope/Readiness*, and *Positive/Calm*.
* **Output**: Valence score trajectory ($-1.0$ to $+1.0$), peak distress phase identification, and emotional progression arc.
### 6. ⚙️ Settings (`06 - Settings`)
* **Profile & Identity**: Manage your preferred display name locally.
* **Atmosphere Themes**: Choose between **Light** (warm botanical off-white & forest green), **Dark** (deep forest night & luminous sage), and **Soft Pastel** (gentle sage mist), or follow the device's system appearance.
* **Cycle & Rhythm**: Optional menstrual cycle phase selection (*Period / Menstrual*, *Follicular*, *Ovulation*, *Luteal*, or *Not tracking*) to adapt reflection prompts.
* **Trusted Person Setup**: Save a close friend or family member's contact for immediate one-tap support.
* **Privacy & Local Verification**: Direct verification that zero network requests leave the device.
* **Evaluator Dashboard**: Hidden 5-tap developer tool for academic grading and demonstration.

### 3. Cross-Stage Semantic Inconsistency Detector (`nlp_engine/inconsistency_detector.py`)
* **Clinical Purpose**: Flags discrepancies between an initial socially compliant answer and severe somatic/functional distress revealed later in the session.
* **Detection Archetypes**:
  * *Stated Mood vs. Somatic Reality*: Initial claim of being *"completely fine"* contrasted with subsequent reports of *"chest tightness, trembling, cold sweats"*.
  * *Stated Mood vs. Daily Disruption*: Reporting being *"happy"* followed by *"haven't slept in weeks, wake up at 3 AM crying"*.
  * *Concessive Inversions*: Polite reassurance overturned by adversative transitions (`"Everything is going well, BUT I feel like I'm drowning"`).
### 7. 🤝 Human Support (`07 - Human support`)
* **Urgent Help**: Direct dialer shortcut to emergency services (`112`).
* **Reach Someone You Trust**: One-tap phone connection to your designated trusted contact.
* **Verified 24/7 Helplines in India**:
  * **Tele-MANAS** (Government of India): `14416` or `1800-891-4416` (Toll-Free, 24/7)
  * **Vandrevala Foundation**: `+91 9999 666 555` (Free Mental Health Support, 24/7)
* **Clear Distinction**: Clearly identifies offline features from external phone carrier dialer actions.

### 4. Self-Censorship & Token Edit-Diff Analyzer (`nlp_engine/edit_analyzer.py`)
* **Clinical Purpose**: Uncovers words the patient typed in moments of vulnerability but erased or sanitized before submitting.
* **NLP Technique**: Token-level sequence matching (`difflib.SequenceMatcher`) tracking character additions, deletions, and semantic shifts.
* **Output**: Highlights retracted vulnerability tokens (e.g., *"suffocating"*, *"broken"*, *"terrified"*) replaced with sanitized corporate or polite language.
---

### 5. Life Domain & Trigger Entity Extractor (`nlp_engine/theme_extractor.py`)
* **Clinical Purpose**: Isolates recurring stressors and environmental patterns.
* **Domains**: *Work & Performance Pressure*, *Interpersonal Conflict & Isolation*, *Somatic Dysregulation*, *Perfectionism & Guilt*.
* **Triggers**: Temporal and situational patterns (e.g., *"Sunday evenings"*, *"messages after 8 PM"*, *"before client presentations"*).
## 🎨 Design System & Atmospheres

Antara features three bespoke, WCAG-accessible botanical themes implemented via Android design tokens:

| Atmosphere | Background | Cards / Surface | Primary Tint | Aesthetic Character |
| :--- | :--- | :--- | :--- | :--- |
| **Light** | `#F8F9F5` (Soft Chalk) | `#FFFFFF` (Pure White) | `#2D5A43` (Deep Forest) | Crisp, organic, airy daylight |
| **Dark** | `#121815` (Forest Night) | `#1B241F` (Dark Slate) | `#A3C9A8` (Luminous Sage) | Calming, low-light evening reflection |
| **Soft Pastel** | `#EFF5EE` (Sage Mist) | `#FFFFFF` (Soft Surface) | `#325D45` (Earthy Pine) | Gentle, muted, peaceful morning warmth |

---

## 📑 The 6-Section Clinical Summary
## 🏛️ System Architecture

The synthesizer compiles intake findings into a standardized 6-section structure tailored for therapist review:
1. **Client's Primary Concerns (Verbatim)** — Raw, unedited client quotes capturing core pain points.
2. **Emotional Profile & Session Trajectory** — Numerical valence arc and primary affective shifts.
3. **Key Themes & Contextual Triggers** — Life domains, physical manifestations, and situational triggers.
4. **Clinical Observations & Behavioral Markers** — Inconsistencies, hedging density, self-censored edits, and skipped topics.
5. **Client's Stated Goals & Hopes for Therapy** — In her own words, what she hopes to achieve.
6. **Unfiltered Annotated Transcript** — Complete chronological dialogue with timestamps, skip badges, and token edit annotations.
```mermaid
flowchart TD
    subgraph UI ["Native Android Interface (Java / XML)"]
        A[MainActivity - Home] --> B[ChatActivity - Reflection]
        B --> C[SessionSummaryActivity - Summary]
        A --> D[AnalyticsActivity - Insights]
        A --> E[HistoryActivity - Journal]
        A --> F[SettingsActivity - Atmosphere & Cycle]
        A --> G[HumanSupportActivity - Helplines]
    end

---
    subgraph Logic ["On-Device Intelligence & Processing"]
        B --> H[ConversationalEngine]
        B --> I[CrisisClassifier & Safety Hold]
        B --> J[NLPEmotionAnalyzer]
        B --> K[DraftSessionManager]
    end

## 🛡️ Ephemeral Privacy & Data Erasure Protocol (`storage/erasure_vault.py`)
    subgraph Storage ["100% Local Storage (Zero Cloud)"]
        H & I & J & K --> L[(SQLite: AntaraDatabaseHelper)]
        F --> M[(SharedPreferences: Atmosphere & Session)]
    end

Mental health intake data demands the highest standard of ethical protection:
* **No Persistent Disk Storage**: Transcripts and generated clinical reports exist exclusively within volatile in-memory data structures.
* **Memory Zeroization**: Upon therapist finalization or manual erasure trigger, underlying memory buffers are overwritten with zeroes (`0x00`) and unreferenced.
* **Cryptographic Proof**: The server issues a verifiable SHA-256 audit receipt containing the timestamp, session hash, and status token without exposing any identifiable dialogue.
    subgraph External ["External Phone Actions (Disclosed to User)"]
        G -->|Intent.ACTION_DIAL| N[System Phone Dialer - 112 / 14416]
        A -->|Intent.CATEGORY_APP_MUSIC| O[User Music App]
    end
```

---

## 📁 Repository Structure
## 📂 Project Structure

```
Antara/
├── nlp_engine/                  # Core NLP & Computational Linguistics Modules
│   ├── crisis_classifier.py     # Safety circuit-breaker & emergency triage
│   ├── question_bank.py         # 8-stage calibrated conversational questions
│   ├── hedging_detector.py      # Minimization & epistemic modal analysis
│   ├── emotion_analyzer.py      # Multi-dimensional emotion & valence trajectory
│   ├── inconsistency_detector.py# Cross-stage facade & semantic inversion detection
│   ├── edit_analyzer.py         # Difflib-based retracted vulnerability detector
│   ├── theme_extractor.py       # Life domain & environmental trigger extraction
│   └── report_synthesizer.py    # 6-section clinical synthesizer
├── pdf_engine/                  # High-Resolution Clinical PDF Generation
│   └── pdf_generator.py         # ReportLab clinical document formatting
├── storage/                     # Ephemeral Storage & Cryptographic Destruction
│   └── erasure_vault.py         # Volatile memory buffer zeroization & SHA-256 receipts
├── static/                      # Styling & Client-Side Scripts
│   ├── css/
│   │   ├── intake.css           # Calm, accessible patient chat interface
│   │   └── portal.css           # Professional clinical dashboard styling
│   └── js/
│       ├── intake.js            # Chatbot flow, micro-editing tracker, crisis handler
│       └── portal.js            # Live session loader, analytics charts, PDF exporter
├── templates/                   # Frontend Views
│   ├── intake.html              # Patient conversational intake portal (/)
│   └── therapist_portal.html    # Therapist intelligence dashboard (/therapist)
├── main.py                      # FastAPI application server & REST API
├── requirements.txt             # Python dependencies
└── README.md                    # Project documentation
├── android/                             # Native Android Application (Production)
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── java/com/antara/app/
│   │   │   │   ├── MainActivity.java           # Screen 01: Home dashboard & streak
│   │   │   │   ├── ChatActivity.java           # Screen 02: On-device NLP reflection
│   │   │   │   ├── SessionSummaryActivity.java # Screen 03: Reflection summary
│   │   │   │   ├── AnalyticsActivity.java      # Screen 04: Insights & tone charts
│   │   │   │   ├── HistoryActivity.java        # Screen 05: Private journal archive
│   │   │   │   ├── SettingsActivity.java       # Screen 06: Atmosphere & preferences
│   │   │   │   ├── HumanSupportActivity.java   # Screen 07: Helplines & trusted contact
│   │   │   │   ├── data/                       # Local SQLite Database Helper & Drafts
│   │   │   │   ├── nlp/                        # On-device emotion & crisis classifiers
│   │   │   │   └── utils/                      # ThemeHelper (Light, Dark, Soft Pastel)
│   │   │   └── res/
│   │   │       ├── values/                     # Colors, themes, styles, attrs
│   │   │       ├── values-night/               # Dark atmosphere tokens
│   │   │       └── layout/                     # Botanical screen layouts
│   │   └── build.gradle                        # Gradle build configuration
├── nlp_engine/                          # Research & Prototype NLP Modules (Python)
│   ├── crisis_classifier.py             # Crisis detection & de-escalation rules
│   ├── question_bank.py                 # Empathetic conversational questions
│   ├── emotion_analyzer.py              # Emotion & valence trajectory engine
│   └── hedging_detector.py              # Linguistic hedging & minimization tracker
├── ANDROID_APK_GUIDE.md                 # Step-by-step APK build & installation guide
├── requirements.txt                     # Optional Python dependencies
└── README.md                            # Project documentation
```

---

## 🚀 Quickstart Guide
## 📱 Building the Android APK

### Prerequisites
* Python 3.10 or higher
* `pip` package manager
### Option A: Automated GitHub Actions (Recommended)
1. Fork or push changes to your GitHub repository.
2. Navigate to the **Actions** tab.
3. Select the **Build Antara APK** workflow and click **Run workflow**.
4. Once completed, download the `app-debug.apk` directly from the workflow artifacts.

### 1. Clone the Repository
### Option B: Build Locally via Gradle
```bash
git clone https://github.com/<your-username>/Antara.git
cd Antara
cd android
./gradlew assembleDebug
```
*(On Windows: `gradlew.bat assembleDebug`)*

### 2. Set Up a Virtual Environment
```bash
# Windows (PowerShell)
python -m venv venv
.\venv\Scripts\Activate.ps1
The compiled APK will be located at:
`android/app/build/outputs/apk/debug/app-debug.apk`

# macOS / Linux
python3 -m venv venv
source venv/bin/activate
```
### Option C: Android Studio
1. Open Android Studio and select **Open**.
2. Choose the `android/` folder within this repository.
3. Allow Gradle to synchronize dependencies.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)** or click **Run** to launch directly on an emulator or physical device.

### 3. Install Dependencies
```bash
pip install -r requirements.txt
```

### 4. Run the Platform
```bash
python -m uvicorn main:app --host 127.0.0.1 --port 8000 --reload
```

---

## 🌐 Navigating the Platform
## 🛡️ Privacy & Ethical Commitments

| Portal | URL | Description |
| :--- | :--- | :--- |
| **Patient Intake** | `http://127.0.0.1:8000/` | Guided, reflective 8-stage pre-therapy chat session. |
| **Therapist Dashboard** | `http://127.0.0.1:8000/therapist` | Clinical report view, persona evaluator, PDF export, and data erasure. |
| **OpenAPI / Swagger** | `http://127.0.0.1:8000/docs` | Interactive API documentation for all REST endpoints. |
* **Zero Telemetry**: No third-party analytics SDKs, advertising IDs, or crash loggers.
* **No Account Required**: The app works out of the box without requiring phone numbers, emails, or logins.
* **Local Persistence**: User sessions, journal entries, and cycle tags are saved only in private SQLite on your device.
* **Controlled External Actions**: Dialing a contact or helpline always opens the system dialer with confirmation, never initiating silent phone calls.

---

## 🔌 API Reference

* `POST /api/chat/check-crisis` — Scans input for acute self-harm signals and returns emergency triage helpline contacts.
* `POST /api/chat/next-question` — Computes the next conversational prompt based on stage progression and reflections.
* `POST /api/chat/finish` — Ingests a completed session, runs the full NLP pipeline, and executes client memory erasure.
* `GET  /api/report/latest` — Retrieves the latest clinical report in volatile memory.
* `POST /api/analyze` — Evaluates arbitrary session transcripts through all 5 NLP engines.
* `GET  /api/report/{session_id}/pdf` — Generates and downloads the ReportLab clinical PDF.
* `POST /api/erase/{session_id}` — Triggers buffer zeroization (`0x00`) and returns cryptographic SHA-256 destruction proof.

---

## 👩‍⚕️ Clinical Safety & Crisis Helplines

If someone using this platform expresses immediate thoughts of self-harm or acute distress, Antara immediately interrupts standard questioning and presents direct helpline access:

* **Tele-MANAS (Govt. of India)**: `14416` or `1800-891-4416` (24/7, Toll-Free)
* **KIRAN Mental Health Helpline**: `1800-599-0019` (24/7, Toll-Free)
* **Vandrevala Foundation**: `+91 9999 666 555` (24/7 Free Counseling)
* **iCall Psychosocial Helpline**: `+91 9152 987 821` (Mon–Sat, 10 AM – 8 PM)
* **International Crisis Resources**: Dial `988` or visit [findahelpline.com](https://findahelpline.com/)

---

## 📜 Academic Attribution & License

Developed as an **NLP Semester Course Project**. Distributed for educational, clinical research, and non-commercial exploration under the [MIT License](LICENSE).
Developed as an **NLP Semester Course Project**. Distributed for educational, wellness research, and non-commercial exploration under the [MIT License](LICENSE).
