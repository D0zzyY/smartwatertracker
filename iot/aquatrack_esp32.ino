/**
 * AquaTrack IoT Node — ESP32 + YF-S201 Hall Effect Flow Sensor
 * ─────────────────────────────────────────────────────────────
 * Wiring:
 *   YF-S201 VCC  → ESP32 3.3V (or 5V if sensor supports)
 *   YF-S201 GND  → ESP32 GND
 *   YF-S201 OUT  → ESP32 GPIO 27 (FLOW_SENSOR_PIN)
 *
 * Libraries required (Arduino Library Manager):
 *   - Firebase ESP Client  by Mobizt
 *   - ArduinoJson          by Benoit Blanchon
 *
 * How it works:
 *   1. Counts pulses from the YF-S201 Hall sensor (7.5 pulses/sec = 1 L/min).
 *   2. Every PUSH_INTERVAL_MS milliseconds, calculates flow rate + total volume.
 *   3. Pushes JSON payload to Firebase Realtime Database at:
 *      /iot_readings/{USER_UID}/{DEVICE_ID}/latest
 *   4. The Android app reads this node via IoTRealtimeListener.kt.
 */

#include <WiFi.h>
#include <FirebaseESP32.h>
#include <ArduinoJson.h>
#include <time.h>

// ─── Configuration ─────────────────────────────────────────────────────────────
#define WIFI_SSID         "YOUR_WIFI_SSID"
#define WIFI_PASSWORD     "YOUR_WIFI_PASSWORD"

// Firebase project credentials (from Firebase Console → Project Settings)
#define FIREBASE_HOST     "YOUR_PROJECT_ID-default-rtdb.firebaseio.com"
#define FIREBASE_AUTH     "YOUR_DATABASE_SECRET_OR_ID_TOKEN"

// Match the Android app's logged-in user UID + a unique device name
#define USER_UID          "FIREBASE_USER_UID"
#define DEVICE_ID         "esp32-main-line-01"
#define DEVICE_NAME       "Main Water Line"
#define DEVICE_LOCATION   "Kitchen / Inlet"

// Hardware
#define FLOW_SENSOR_PIN   27          // GPIO pin connected to YF-S201 signal wire
#define PULSES_PER_LITER  450.0       // YF-S201 calibration: ~450 pulses = 1 litre

// Timing
#define PUSH_INTERVAL_MS  15000       // Push to Firebase every 15 seconds
// ───────────────────────────────────────────────────────────────────────────────

FirebaseData   fbData;
FirebaseAuth   fbAuth;
FirebaseConfig fbConfig;

volatile uint32_t pulseCount    = 0;
float             totalLiters   = 0.0;
float             flowRateLPM   = 0.0;   // Litres per minute
unsigned long     lastPushTime  = 0;
unsigned long     lastPulseTime = 0;

// ISR — called on every rising edge from the Hall sensor
void IRAM_ATTR onFlowPulse() {
    pulseCount++;
}

void connectWifi() {
    Serial.print("[WiFi] Connecting to ");
    Serial.println(WIFI_SSID);
    WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
    while (WiFi.status() != WL_CONNECTED) {
        delay(500);
        Serial.print(".");
    }
    Serial.println("\n[WiFi] Connected. IP: " + WiFi.localIP().toString());
}

void setupFirebase() {
    fbConfig.host = FIREBASE_HOST;
    fbConfig.signer.tokens.legacy_token = FIREBASE_AUTH;
    Firebase.begin(&fbConfig, &fbAuth);
    Firebase.reconnectWiFi(true);
    Serial.println("[Firebase] Initialized.");
}

void pushToFirebase() {
    String basePath = "/iot_readings/" + String(USER_UID) + "/" + String(DEVICE_ID) + "/latest";

    // Build JSON
    FirebaseJson json;
    json.set("reading",    totalLiters);
    json.set("flowRate",   flowRateLPM);
    json.set("deviceId",   DEVICE_ID);
    json.set("name",       DEVICE_NAME);
    json.set("location",   DEVICE_LOCATION);
    json.set("online",     true);
    json.set("timestamp",  (int)(millis() / 1000));
    json.set("unit",       "liters");

    if (Firebase.setJSON(fbData, basePath.c_str(), json)) {
        Serial.printf("[Firebase] ✓ Pushed: %.2f L | %.2f L/min\n", totalLiters, flowRateLPM);
    } else {
        Serial.print("[Firebase] ✗ Error: ");
        Serial.println(fbData.errorReason());
    }
}

void setup() {
    Serial.begin(115200);
    Serial.println("\n=== AquaTrack IoT Node Starting ===");

    // Flow sensor
    pinMode(FLOW_SENSOR_PIN, INPUT_PULLUP);
    attachInterrupt(digitalPinToInterrupt(FLOW_SENSOR_PIN), onFlowPulse, RISING);

    connectWifi();
    setupFirebase();

    lastPushTime  = millis();
    lastPulseTime = millis();

    Serial.println("[Sensor] Monitoring flow on GPIO " + String(FLOW_SENSOR_PIN));
    Serial.println("=== Ready ===\n");
}

void loop() {
    unsigned long now = millis();

    // Calculate flow rate every second
    if (now - lastPulseTime >= 1000) {
        noInterrupts();
        uint32_t count = pulseCount;
        pulseCount = 0;
        interrupts();

        // YF-S201: frequency (Hz) / 7.5 = flow rate in L/min
        flowRateLPM  = (count / 7.5);
        totalLiters += (flowRateLPM / 60.0);  // Add litres for this 1-second window

        lastPulseTime = now;

        if (flowRateLPM > 0) {
            Serial.printf("[Flow] %.2f L/min | Total: %.2f L\n", flowRateLPM, totalLiters);
        }
    }

    // Push to Firebase on schedule
    if (now - lastPushTime >= PUSH_INTERVAL_MS) {
        if (WiFi.status() != WL_CONNECTED) {
            connectWifi();
        }
        pushToFirebase();
        lastPushTime = now;
    }
}
