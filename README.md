# 💧 AquaTrack — Smart Water Usage Tracker

An IoT-based Android application for household water monitoring with Firebase backend, histogram charts, and manual meter entry with hardware waiver support.

---

## 📱 App Screens

| Screen | Description |
|---|---|
| **Login** | Firebase Auth (email/password). Register or sign in. |
| **Dashboard** | Summary cards + **Weekly Histogram** + **Monthly Histogram** powered by MPAndroidChart |
| **Meter Entry** | Manual meter reading entry with hardware waiver banner. Saves to Firestore. |
| **History** | Colour-coded list of all past readings (red = high, yellow = moderate, green = normal) |
| **Settings** | Monthly budget slider, IoT sync toggle, alert preferences, sign-out |

---

## 🏗️ Architecture

```
com.smartwater.tracker/
├── data/
│   ├── model/
│   │   ├── MeterReading.kt       ← Firestore document model
│   │   └── UsageModels.kt        ← DailyUsage, MonthlyUsage, UsageSummary, IoTDevice
│   └── repository/
│       ├── WaterRepository.kt    ← All Firestore read/write operations
│       └── IoTRealtimeListener.kt← Firebase Realtime DB listener for IoT sensors
└── ui/
    ├── LoginActivity.kt
    ├── MainActivity.kt           ← Bottom navigation host
    ├── dashboard/
    │   ├── DashboardFragment.kt  ← Charts + summary cards
    │   └── DashboardViewModel.kt ← LiveData, coroutines, UiState<T>
    ├── meter/
    │   └── MeterFragment.kt      ← Manual reading form
    ├── history/
    │   ├── HistoryFragment.kt
    │   └── ReadingHistoryAdapter.kt
    └── settings/
        └── SettingsFragment.kt
```

---

## 🔥 Firebase Setup (Required before building)

### Step 1 — Create Firebase Project
1. Go to [Firebase Console](https://console.firebase.google.com)
2. **Add project** → give it a name (e.g. `AquaTrack`)
3. Enable Google Analytics (optional)

### Step 2 — Register Android App
1. Click the **Android icon** in your project
2. Package name: `com.smartwater.tracker`
3. Download **`google-services.json`**
4. Place it at: `app/google-services.json` (replace the placeholder)

### Step 3 — Enable Services

#### Authentication
- Firebase Console → Authentication → Sign-in method
- Enable **Email/Password**

#### Firestore Database
- Firebase Console → Firestore Database → Create database
- Choose **Production mode**
- Deploy security rules from `firestore.rules`
- Deploy indexes from `firestore.indexes.json`

```bash
# Using Firebase CLI:
firebase deploy --only firestore:rules
firebase deploy --only firestore:indexes
```

#### Realtime Database (for IoT stream)
- Firebase Console → Realtime Database → Create database
- Deploy rules from `database.rules.json`

```bash
firebase deploy --only database
```

### Firestore Data Structure

```
users/
  {userId}/
    meter_readings/
      {readingId}/
        reading: 12450.5        ← Current meter value
        previousReading: 12380  ← Value before this entry
        consumption: 70.5       ← Calculated delta (usage)
        timestamp: Timestamp    ← Firestore server timestamp
        date: "2024-01-15"      ← For daily grouping
        month: "2024-01"        ← For monthly grouping
        source: "manual"        ← "manual" | "iot"
        unit: "liters"          ← "liters" | "m3"
        notes: "..."
        deviceId: ""            ← Filled if source = "iot"
    iot_devices/
      {deviceId}/               ← Registered sensors
```

### Realtime Database Structure (IoT)

```
iot_readings/
  {userId}/
    {deviceId}/
      latest/
        reading: 12450.5        ← Total accumulated litres
        flowRate: 2.3           ← Current flow in L/min
        online: true
        timestamp: 1700000000
        name: "Kitchen Sensor"
        location: "Main Line"
```

---

## ⚙️ IoT Hardware Setup

### Components
| Component | Purpose |
|---|---|
| ESP32 Dev Board | Wi-Fi + Firebase push |
| YF-S201 Hall Effect Sensor | Measures water flow (pulse output) |
| Breadboard + jumper wires | Connections |

### Wiring
```
YF-S201   →   ESP32
─────────────────────
VCC       →   3.3V (or 5V)
GND       →   GND
Signal    →   GPIO 27
```

### Arduino Sketch
Open `iot/aquatrack_esp32.ino` in Arduino IDE.

**Required libraries** (Tools → Manage Libraries):
- `Firebase ESP Client` by Mobizt
- `ArduinoJson` by Benoit Blanchon

**Configuration** (edit top of `.ino` file):
```cpp
#define WIFI_SSID      "YourWiFi"
#define WIFI_PASSWORD  "YourPassword"
#define FIREBASE_HOST  "your-project-default-rtdb.firebaseio.com"
#define FIREBASE_AUTH  "your-database-secret"
#define USER_UID       "firebase-auth-uid-of-logged-in-user"
#define DEVICE_ID      "esp32-main-line-01"
```

### Hardware Waiver
When no IoT device is connected, the app shows a **Hardware Waiver banner** on the Meter Entry screen. Users enter readings manually and the app calculates consumption automatically (current − previous reading).

---

## 📊 Histograms

The app uses **MPAndroidChart** (`com.github.PhilJay:MPAndroidChart:v3.1.0`) for two histograms:

### Weekly Bar Histogram
- Shows the **last 7 days** of water consumption
- Bars coloured by usage level:
  - 🔵 Cyan — Normal (< 1,500 L/day)
  - 🟡 Amber — High (1,500–3,000 L/day)
  - 🔴 Red — Critical (> 3,000 L/day)
  - ⚪ Grey — No data

### Monthly Bar Histogram
- Shows the **last 6 months** of water consumption
- Gradient blue palette from light → dark

---

## 🚀 Building the App

```bash
# Clone / open in Android Studio
# Ensure google-services.json is in place (app/)
# Then build:

./gradlew assembleDebug

# Or open in Android Studio → Run on device/emulator
```

**Requirements:**
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17
- Android SDK 34
- Min device: Android 7.0 (API 24)

---

## 📦 Dependencies

| Library | Version | Purpose |
|---|---|---|
| Firebase BOM | 32.7.0 | Version management |
| firebase-firestore-ktx | BOM | Meter readings storage |
| firebase-auth-ktx | BOM | User authentication |
| firebase-database-ktx | BOM | IoT realtime stream |
| MPAndroidChart | 3.1.0 | Bar histograms |
| Navigation Component | 2.7.6 | Fragment navigation |
| ViewModel + LiveData | 2.7.0 | MVVM architecture |
| Coroutines | 1.7.3 | Async Firebase calls |
| Material Components | 1.11.0 | UI components |

---

## 🔐 Security

- All Firestore data scoped to `users/{userId}/` — users cannot access each other's data
- Firestore rules validate: `reading >= 0`, `consumption >= 0`
- Realtime DB rules validate payload fields before accepting IoT writes
- Password reset via Firebase Auth email flow built in

---

## 📄 License
MIT — Free to use for academic and personal projects.
