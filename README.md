# Project-02 — Android Companion App (`NoiseMonitorApp`)

Native Kotlin + Jetpack Compose (Material 3) Android companion app for the **ESP32 Classroom Noise Monitor — Yohoo Quiet Edition**.

## Quick Install
- **Prebuilt Debug APK:** `NoiseMonitorApp-debug.apk` (in this folder)
- **Minimum Android:** Android 7.0 (API 24) · **Target SDK:** 36
- **Package ID:** `com.project02.noisemonitor`

## Connecting to the ESP32 Device
1. Power on the ESP32 Classroom Noise Monitor.
2. On your Android phone, connect to the Wi-Fi hotspot:
   - **SSID:** `NoiseMonitor`
   - **Password:** `quiet1234`
   *(Tip: Tap the Wi-Fi button in the top-right corner of the app to jump straight to Android Wi-Fi Settings.)*
3. The app automatically polls `http://192.168.4.1/status` every 1 second.
4. Tap the connection pill in the header at any time to change the device IP/URL if running on a custom LAN IP.

## Features
- **Live Classroom Noise Meter:** Large high-contrast `≈ XX.X dB` readout, animated level bar (`QUIET` green / `MODERATE` amber / `LOUD` red / `PAUSED` slate) with threshold markers, alert state badge, and live telemetry (`Mode`, `Mic Vpp`, `Volume`, `Cal`).
- **Quick Controls:** Large one-tap buttons for **Silence / Reset**, **Pause / Resume**, and **Test "Yohoo, Quiet!"**.
- **Mode Presets:** One-tap filter chips for **Lecture (55/70 dB)**, **Group work (65/80 dB)**, **Exam (45/60 dB)**, and **Custom**.
- **Thresholds & Audio Settings:**
  - Moderate Limit (`40–95 dB`) & Loud Limit (`45–100 dB`, auto-enforcing `Loud >= Moderate + 5 dB`)
  - Voice Volume (`0–30`)
  - Calibration Offset (`-40.0` to `+80.0 dB` in `0.5 dB` steps via stepper buttons or slider)
  - Non-clobbering live polling while editing, unsaved-changes indicator, **Apply & Save**, and DFPlayer/SD **Voice Fault** warning banner.

## Building from Source
```powershell
cd NoiseMonitorApp
.\gradlew.bat testDebugUnitTest assembleDebug
```
The compiled debug APK is generated at `NoiseMonitorApp\app\build\outputs\apk\debug\app-debug.apk`.
