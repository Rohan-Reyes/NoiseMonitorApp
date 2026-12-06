# ESP32 Classroom Noise Monitor — "Yohoo Quiet" Edition

Based on: Botalon et al., *An Intelligent Classroom Noise Monitoring System Using Sound Sensors
and Multi-Threshold Alert*, IJRSI Vol. XIII Iss. I (Jan 2026), pp. 321–331.

Changes requested by the client:
1. **ESP32** instead of an Arduino Uno.
2. **Accessibility / adjustable range.** The user can change the noise limits that may be exceeded.
   The paper lists this as future work, and the client says other products don't offer it.
3. **Voice before the buzzer.** The device says **"Yohoo, Quiet!"** first. The buzzer sounds only if the noise continues.

Deliverables: **firmware + wiring diagram + parts list** (no paper revision).

---

## 1. Fixes over the original paper
| Paper issue | Our fix |
|---|---|
| The FC-04/KY-037 has a digital HIGH/LOW output only, so it gives no dB reading and only one threshold set by a screw | Analog mic amplifier (**MAX9814**) on the ESP32's analog input → estimated dB → thresholds set in software |
| Threshold numbers don't agree, with a 91–95 dB gap | Two user-set limits (orange and red) with no gaps |
| False triggers from single claps | ~1 s smoothing (EMA) + red level must hold for 2 s |
| Buzzer/speaker re-triggers the sensor | Mic readings ignored while voice/buzzer plays, plus 500 ms after |

## 2. Pin map (FIXED — firmware and wiring must match exactly)
Board: **ESP32 DevKit V1 (ESP32-WROOM-32, 30-pin)**.

| Part | Part pin | ESP32 pin | Notes |
|---|---|---|---|
| MAX9814 mic | OUT | **GPIO34** (ADC1_CH6) | ADC1 still works with Wi-Fi on. VDD → 3V3, GND → GND. GAIN pin left floating (60 dB) |
| Green LED | anode via 220 Ω | **GPIO25** | cathode → GND |
| Orange LED | anode via 220 Ω | **GPIO26** | cathode → GND |
| Red LED | anode via 220 Ω | **GPIO27** | cathode → GND |
| Active buzzer 5 V | via NPN 2N2222 (low side) | **GPIO32** → 1 kΩ → base | emitter → GND, buzzer + → 5V, buzzer − → collector. 1N4148 diode across buzzer (optional) |
| DFPlayer Mini | RX | **GPIO17** (TX2) via 1 kΩ | Serial2, 9600 baud |
| DFPlayer Mini | TX | **GPIO16** (RX2) | |
| DFPlayer Mini | BUSY | **GPIO4** | LOW = playing |
| DFPlayer Mini | VCC / GND | 5V (VIN) / GND | 100–470 µF cap across VCC–GND near the module |
| DFPlayer Mini | SPK_1 / SPK_2 | — | 3 W, 4–8 Ω speaker directly (do NOT ground either speaker pin) |
| OLED SSD1306 128×64 I2C | SDA / SCL | **GPIO21 / GPIO22** | VCC → 3V3, addr 0x3C |
| Button UP | → GND | **GPIO13** | INPUT_PULLUP |
| Button DOWN | → GND | **GPIO14** | INPUT_PULLUP |
| Button SELECT (MENU) | → GND | **GPIO18** | INPUT_PULLUP |
| Button SILENCE / RESET | → GND | **GPIO19** | INPUT_PULLUP, large 12×12 mm colored button |
| Button PAUSE / ARM | → GND | **GPIO33** | INPUT_PULLUP, toggles Active / Paused monitoring |
| Button MODE / PRESET | → GND | **GPIO23** | INPUT_PULLUP, one-press preset cycle (Lecture/Group/Exam) |
| Button VOICE TEST | → GND (via 10 kΩ pull-up R6 to 3V3) | **GPIO35** | Input-only pin; triggers manual "Yohoo, Quiet!" voice test |
| Power | USB 5 V (≥1 A adapter) | VIN/5V rail | Common GND for everything |

Avoided pins: 0, 2, 5, 12, 15 (boot strapping) and 6–11 (flash).

## 3. Sound measurement
- Sample GPIO34 in 50 ms windows → peak-to-peak (or RMS) ADC value.
- `dB = 20*log10(max(vpp,1)) + CAL_OFFSET`. `CAL_OFFSET` can be adjusted (±, saved), so the user can
  match a phone sound-meter app. Default chosen so a quiet room reads ~40 dB.
- Smooth with an EMA (~1 s time constant). Show it as "≈ dB" because this is an estimate, not a certified SLM.

## 4. Levels & alert sequence
Two user-set limits: **ORANGE_LIMIT** (default 60 dB) and **RED_LIMIT** (default 75 dB).
Range 40–100 dB, 1 dB steps, with RED ≥ ORANGE + 5 enforced. 3 dB hysteresis when stepping down a level.

| Level | Condition | Output |
|---|---|---|
| GREEN | dB < ORANGE | green LED |
| ORANGE | ORANGE ≤ dB < RED | orange LED |
| RED | dB ≥ RED | red LED (blinks 200 ms, as in the paper) |

State machine:
1. **MONITOR** → RED holds for **2 s** → **VOICE**
2. **VOICE**: play track `0001` ("Yohoo, Quiet!"). Ignore the mic until BUSY goes HIGH + 500 ms. → **GRACE**
3. **GRACE** (5 s): if the level drops below RED → MONITOR (voice cooldown 10 s, then the voice can play again).
   If still RED at the end → **BUZZER**
4. **BUZZER**: buzzer on (mic ignored while it sounds; check every 3 s with the buzzer briefly off for 300 ms).
   Ends when the SILENCE button is pressed **or** the level is below RED at a check → MONITOR.
5. Startup: everything off, 3 s settle time, no alarm (paper test #10).

## 5. Accessibility / adjustable range (key client feature)
**A. On the device (no phone needed)**
- OLED shows a large current ≈dB number, the level word (QUIET / MODERATE / LOUD), and both limits.
- SELECT cycles the edit field: ORANGE limit → RED limit → Voice volume (0–30) → Mode preset → Calibrate → exit.
  UP/DOWN change the value (hold to repeat). The screen returns to normal after 10 s idle. Values are saved to NVS (`Preferences`).
- Presets: **Lecture** (55/70), **Group work** (65/80), **Exam** (45/60), **Custom**.
- The DFPlayer plays a short beep or confirmation when a value is saved (optional track `0002`).

**B. Phone page (ESP32 Wi-Fi access point)**
- SSID `NoiseMonitor`, pass `quiet1234`, page `http://192.168.4.1/`.
- Large font, high contrast, big sliders for both limits + volume + preset buttons, live ≈dB value (polls `/status` JSON once a second).
- `POST /set` saves to the same NVS keys. The device buttons and the page always show the same values.

## 6. SD card for the DFPlayer
FAT32 microSD, folder `mp3/`:
- `mp3/0001.mp3` — "Yohoo, Quiet!" (WAV also works if renamed to `0001.wav`)
- `mp3/0002.mp3` — optional confirmation beep
Played with `myDFPlayer.playMp3Folder(1)`.

## 7. File layout
```
Project-02/
  README.md
  01 - Project Overview/SPEC.md
  02 - Firmware/README.md
  02 - Firmware/NoiseMonitor/NoiseMonitor.ino (+ supporting .h files)
  03 - Hardware/Wiring/wiring_diagram.svg
  03 - Hardware/Wiring/WIRING.md
  03 - Hardware/Parts List/BOM.md
  03 - Hardware/Parts List/BOM.csv
  04 - Audio/0001.wav
  05 - References/Original Research Paper.pdf
  FILE-MANIFEST.json
```
This specification records the original design. For accepted implementation details
(including the 800 ms buzzer check pause and playback-failure fallback), follow
[the firmware README](<../02 - Firmware/README.md>).

Libraries: `DFRobotDFPlayerMini`, `Adafruit_SSD1306`, `Adafruit_GFX`, built-in `WiFi`, `WebServer`, `Preferences`.
Arduino-ESP32 core 3.x. The firmware must not block in the main loop (use millis(), not delay()).
