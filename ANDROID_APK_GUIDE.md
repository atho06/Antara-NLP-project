# 📱 Antara Android APK Build & Installation Guide

This guide explains how to build, test, and install the **Antara Native Android App (APK)** from this repository.

---

## 🏗️ Architecture Overview

Antara is a **100% standalone, pure Native Android application** built with:
* **Language & Framework**: Java 8, Android SDK (API 21 to 35), AndroidX, Material Design Components
* **Data Storage**: Pure local SQLite (`AntaraDatabaseHelper`), zero cloud synchronization
* **On-Device NLP**: Real-time emotion classification, conversational pacing, and safety circuit-breakers
* **Atmosphere Themes**: 3 botanical themes (Light, Dark, Soft Pastel) plus system-following support

It operates **completely offline** with **zero server setup required**.

---

## 🛠️ How to Build the APK

### Method 1: Using GitHub Actions (Easiest — No Android Studio Required! 🎉)
1. Commit and push your code to your GitHub repository on `main`.
2. Go to your repository on GitHub and click on the **Actions** tab.
3. Click on the **Build Antara APK** workflow in the left sidebar.
4. Click **Run workflow** -> **Run workflow** (or simply let it run automatically on push).
5. Once the build succeeds (~2 minutes), click on the completed run.
6. Scroll down to the **Artifacts** section at the bottom of the page and download **`Antara-APK`**.
7. Extract the downloaded zip file to get `app-debug.apk`, transfer it to your Android device, and tap to install!

---

### Method 2: Building via Command Line (Gradle)

If you have Java JDK (17 or 21) and Android SDK installed on your computer:

#### Windows (PowerShell / Command Prompt):
```powershell
cd android
.\gradlew.bat assembleDebug
```

#### macOS / Linux:
```bash
cd android
chmod +x gradlew
./gradlew assembleDebug
```

The compiled APK will be output at:
```
android/app/build/outputs/apk/debug/app-debug.apk
```

---

### Method 3: Using Android Studio
1. Launch **Android Studio**.
2. Select **Open an existing project** (or **File > Open**).
3. Browse to and select the `android/` subfolder in this repository (e.g., `Antara/android`).
4. Wait for Gradle to download dependencies and sync the project.
5. In the top menu, click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. When the build finishes, a notification appears at the bottom right. Click **locate** to reveal `app-debug.apk`.
7. Alternatively, connect an Android device via USB (with USB Debugging enabled) or open an Emulator, and click the green **Run (▶)** button.

---

## 📲 Installing on Your Android Phone

1. Transfer `app-debug.apk` to your phone via USB cable, Google Drive, WhatsApp, or email.
2. On your phone, tap the `.apk` file in your Downloads or Files app.
3. If prompted:
   * Allow **"Install unknown apps"** for your file manager or browser.
4. Tap **Install**.
5. Tap **Open** to launch Antara!

---

## 🔍 Features to Explore in the App

* **Atmosphere Theme Switcher**: Head to **Settings** and choose between **Light**, **Dark**, and **Soft Pastel** atmospheres.
* **Daily Reflection**: Start a 2, 5, or 10-minute reflection from **Home**, explore gentle suggested starters, and review your reflection summary.
* **Quiet Insights & Journal**: Check **Insights** to see reflection minutes, streak days, and tone distribution, or browse past reflections in **Journal**.
* **Human Support**: Tap **Get support** from Home to see emergency services, your trusted contact, and verified 24/7 helplines in India.
* **Offline Verification**: Put your phone on Airplane Mode; Antara runs completely smoothly with zero network access required!
