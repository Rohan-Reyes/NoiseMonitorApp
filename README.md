# Yohoo Quiet! Noise Monitor — Android app

Companion app for the ESP32 classroom noise monitor (TSHS research Group 2). It talks to the
device's own Wi-Fi access point. No internet or account is needed.

Version **2.0.0** works with firmware **2.0.0**. It also connects to 1.x firmware, but then hides
the battery and the session counts.

| Live level | Alerts | Paused, no battery | Not connected |
|---|---|---|---|
| ![](docs/screenshots/01-moderate.png) | ![](docs/screenshots/02-loud-voice-fault-low-battery.png) | ![](docs/screenshots/03-paused-usb.png) | ![](docs/screenshots/04-offline.png) |

## Project files

| Folder | Contents |
|---|---|
| [`01 - Project Overview`](<01 - Project Overview>) | [Methodology & materials (Word)](<01 - Project Overview/YohooQuiet_Methodology_and_BOM.docx>), [design specification](<01 - Project Overview/SPEC.md>) |
| [`02 - Firmware`](<02 - Firmware>) | ESP32 Arduino code ([`NoiseMonitor.ino`](<02 - Firmware/NoiseMonitor/NoiseMonitor.ino>)) and [setup / flashing guide](<02 - Firmware/README.md>) |
| [`03 - Hardware`](<03 - Hardware>) | [Materials list (PCB build)](<03 - Hardware/Parts List/Materials_List_PCB.csv>), [wiring diagram](<03 - Hardware/Wiring/wiring_diagram.svg>) and [assembly guide](<03 - Hardware/Wiring/WIRING.md>), KiCad PCB, [schematic PDF](<03 - Hardware/PCB/docs/NoiseMonitor_Schematic.pdf>), [Gerbers for PCB ordering](<03 - Hardware/PCB/production/NoiseMonitor_Gerbers.zip>) |
| [`04 - Audio`](<04 - Audio>) | "Yohoo, Quiet!" voice prompt (placeholder; see firmware guide for MP3/SD setup) |
| `app/` | Android companion app source (Kotlin / Jetpack Compose) |

## Install
Download the APK from [Release v2.0.0](https://github.com/Rohan-Reyes/NoiseMonitorApp/releases/tag/v2.0.0).
Android 7.0 (API 24) or newer. Package `com.project02.noisemonitor`; it installs over 1.0.0.

## Use
1. Turn the noise monitor on.
2. Join the Wi-Fi **NoiseMonitor**, password **quiet1234**. If Android says "no internet", choose
   to stay connected.
3. Open the app. It reads `http://192.168.4.1/status` every second. Tap the connection chip to
   change the address.

## What it shows and does
- The estimated level in dB, coloured by level (quiet / moderate / loud / paused), with both limits
  marked on the scale.
- **Silence alarm**, **Pause / Resume** and **Test voice**.
- Modes: Lecture 55/70, Group work 65/80, Exam 45/60, Custom.
- Moderate and loud limits (loud stays at least 5 dB above moderate), voice volume, calibration
  offset. Changes are kept while the screen updates, until you press Save or Undo.
- Battery % and voltage from the board's INA219, with low and "charge now" warnings.
- Session counts: voice warnings, buzzer alarms, time loud and moderate, loudest reading, and a
  Reset button.
- Warnings when the voice did not play (SD card or speaker) and while settings are being saved.

Every control matches a device button, the device's OLED menu or the device's own phone page.

## Build
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
# Optional: keep build output out of synced folders, which lock files in build/
$env:NOISEMONITOR_BUILD_DIR = "$env:LOCALAPPDATA\nm-build"
.\gradlew.bat testDebugUnitTest assembleDebug
```
The APK is written to `app/build/outputs/apk/debug/`, or `%NOISEMONITOR_BUILD_DIR%\app\outputs\apk\debug\`.

Screenshots: `.\gradlew.bat testDebugUnitTest -Pscreenshots --tests "*ScreenshotTest*"` renders
`docs/screenshots/` with Robolectric. No phone is needed.

Without hardware: run `python "02 - Firmware/tools/mock_device.py"` from the full Project-02 package,
then `adb reverse tcp:8099 tcp:8099`, and set the app's address to `127.0.0.1:8099`.

## API used
`GET /status` and form-encoded `POST /set` (`orange`, `red`, `volume`, `cal`, `preset`,
`silence=1`, `paused=0|1`, `testVoice=1`, `resetStats=1`). The firmware README in the Project-02
package lists every field.
