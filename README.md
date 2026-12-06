# Project-02 — Android Companion App (`NoiseMonitorApp`)

Native Kotlin + Jetpack Compose (Material 3) Android companion app for the **ESP32 Classroom Noise Monitor — Yohoo Quiet Edition**.

## Project Files

| Folder | Contents |
|---|---|
| [`01 - Project Overview`](<01 - Project Overview>) | [Methodology & materials (Word)](<01 - Project Overview/YohooQuiet_Methodology_and_BOM.docx>), [design specification](<01 - Project Overview/SPEC.md>) |
| [`02 - Firmware`](<02 - Firmware>) | ESP32 Arduino code ([`NoiseMonitor.ino`](<02 - Firmware/NoiseMonitor/NoiseMonitor.ino>)) and [setup / flashing guide](<02 - Firmware/README.md>) |
| [`03 - Hardware`](<03 - Hardware>) | [Materials list (PCB build)](<03 - Hardware/Parts List/Materials_List_PCB.csv>), [wiring diagram](<03 - Hardware/Wiring/wiring_diagram.svg>) and [assembly guide](<03 - Hardware/Wiring/WIRING.md>), KiCad PCB, [schematic PDF](<03 - Hardware/PCB/docs/NoiseMonitor_Schematic.pdf>), [Gerbers for PCB ordering](<03 - Hardware/PCB/production/NoiseMonitor_Gerbers.zip>) |
| [`04 - Audio`](<04 - Audio>) | "Yohoo, Quiet!" voice prompt (placeholder; see firmware guide for MP3/SD setup) |
| `app/` | Android companion app source (Kotlin / Jetpack Compose) |

## Quick Install
- **Prebuilt APK:** [Release v1.0.0](https://github.com/Rohan-Reyes/NoiseMonitorApp/releases/tag/v1.0.0)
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
.\gradlew.bat testDebugUnitTest assembleDebug
```
Run from the repository root. The compiled debug APK is generated at `app\build\outputs\apk\debug\app-debug.apk`.
