# ESP32 classroom noise monitor firmware

Target: **30-pin ESP32 DevKit V1 / ESP32-WROOM-32**, Arduino-ESP32 **3.x**.
The pins match [SPEC.md](<../01 - Project Overview/SPEC.md>) §2 and the separate hardware wiring guide.
The delivered sketch is [NoiseMonitor/NoiseMonitor.ino](NoiseMonitor/NoiseMonitor.ino).
Keep `AlertLogic.h` and `WebPage.h` beside it.

## Install and flash

1. Install Arduino IDE 2.x. Add the official ESP32 Boards Manager URL in Preferences:
   `https://espressif.github.io/arduino-esp32/package_esp32_index.json`.
2. Install **esp32 by Espressif Systems**, version **3.x**, in Boards Manager.
3. Install these libraries and their dependencies through Library Manager:
   - **Adafruit SSD1306**
   - **Adafruit GFX Library**
   - **Adafruit BusIO**
   - **DFRobotDFPlayerMini**
   `WiFi`, `WebServer`, `Preferences` and `Wire` come with the ESP32 board package.
4. Open `NoiseMonitor/NoiseMonitor.ino`. Select **DOIT ESP32 DEVKIT V1**,
   4 MB flash, default partition scheme, 240 MHz CPU, 115200 upload speed.
   Select the board's USB serial port. Install its CP210x/CH340 USB driver if necessary.
5. Upload. If it stays at `Connecting…`, hold BOOT until uploading starts, then release.
6. Open Serial Monitor at **115200 baud**. After setup there is a **3-second quiet
   startup period**, with all LEDs and buzzer off. JSON diagnostics follow each second.

Run the commands below from the `Project-02` folder. With `arduino-cli` installed, the equivalent commands are:

```powershell
arduino-cli core update-index --additional-urls https://espressif.github.io/arduino-esp32/package_esp32_index.json
arduino-cli core install esp32:esp32 --additional-urls https://espressif.github.io/arduino-esp32/package_esp32_index.json
arduino-cli lib install "Adafruit SSD1306" "Adafruit GFX Library" "Adafruit BusIO" DFRobotDFPlayerMini
arduino-cli compile --fqbn esp32:esp32:esp32doit-devkit-v1 "02 - Firmware/NoiseMonitor"
arduino-cli board list
arduino-cli upload --fqbn esp32:esp32:esp32doit-devkit-v1 -p COM5 "02 - Firmware/NoiseMonitor"
```

Replace `COM5` with the actual port. The compile command does not need connected hardware.

Validated toolchain: Arduino-ESP32 **3.3.12**, Adafruit SSD1306 **2.5.17**,
Adafruit GFX **1.12.6**, Adafruit BusIO **1.17.4**, DFRobotDFPlayerMini **1.0.6**.
The sketch compiles for `esp32:esp32:esp32doit-devkit-v1`; controller static assertions
and embedded JavaScript syntax checks pass. No ESP32 or assembled circuit was
connected for flashing, acoustic calibration or end-to-end acceptance testing.

## Pin reference

| Function | GPIO |
|---|---:|
| MAX9814 OUT (3.3 V-powered mic) | 34 |
| Green / orange / red LEDs, each through 220 Ω | 25 / 26 / 27 |
| Active buzzer transistor base, through 1 kΩ | 32 |
| ESP32 RX2 ← DFPlayer TX | 16 |
| ESP32 TX2 → 1 kΩ → DFPlayer RX | 17 |
| DFPlayer BUSY, LOW during playback | 4 |
| OLED SDA / SCL, address 0x3C | 21 / 22 |
| UP / DOWN / SELECT / SILENCE buttons, each to GND | 13 / 14 / 18 / 19 |

Use the wiring guide for power rails, the buzzer driver and the DFPlayer capacitor.
The buzzer is an **active** 5 V type; firmware uses an on/off output, not a tone signal.

## Prepare the voice SD card

Use a DFPlayer-compatible microSD card, preferably 4–32 GB, formatted FAT32.
Create a folder named `mp3` and copy the voice as `mp3/0001.mp3`.
The supplied [0001.wav](<../04 - Audio/0001.wav>) is a Windows TTS placeholder.
For the most consistent DFPlayer clone compatibility, convert it to MP3 with an
audio editor, or FFmpeg if installed:

```powershell
ffmpeg -i "04 - Audio/0001.wav" -ac 1 -ar 44100 -codec:a libmp3lame -b:a 128k "04 - Audio/0001.mp3"
```

Copy that output to the SD card's `mp3` folder. Some modules also accept
`mp3/0001.wav`; verify on the actual module. **Changing an extension does not convert audio.**
Power off before inserting/removing the card. Connect the speaker across SPK_1 and
SPK_2, with neither speaker wire grounded. The clip must be shorter than **15 seconds**.
Track `0002` is optional in the spec and is not used: settings changes stay silent.

Runtime playback sends the DFPlayer command `0x12, 1`, equivalent to
`playMp3Folder(1)`. The standard DFRobot library has internal delays and ACK waits;
it is initialised in `setup()` only. A small UART queue sends runtime play, stop and
volume commands at least 100 ms apart, without those library waits.

## Device controls and saved settings

The OLED shows `~` as the approximately sign (the built-in font lacks `≈`), the
estimated dB reading, QUIET/MODERATE/LOUD, both thresholds and the alert stage.
SELECT cycles **moderate limit → loud limit → volume → preset → calibration → exit**.
UP/DOWN adjust the selected value; holding repeats after 600 ms, every 150 ms.
The menu closes after 10 seconds without input. SILENCE cancels the active alarm
and starts a 10-second cooldown. After cooldown, persistent loud noise must again
hold for 2 seconds before another voice warning.

- Factory values: moderate **60**, loud **75**, volume **22**, Custom, offset **+10 dB**.
- Thresholds: moderate **40–95**, loud **45–100**, with at least **5 dB** separation.
  Local editing stops at a boundary rather than moving the other threshold.
- Lecture **55/70**, Group work **65/80**, Exam **45/60**. Custom keeps current limits.
  Editing a limit changes the preset to Custom.
- Volume **0–30**; zero intentionally mutes the spoken warning.
- Calibration offset **−40 to +80 dB**, 0.5 dB steps on the device.
- Changes apply immediately. After 1 second without another change, a validated
  settings blob is saved atomically under NVS namespace `noise-monitor`, key `settings`.
  Wait until `Saving...` disappears before unplugging. Power cycling preserves
  settings; erasing all flash during upload resets them. A failed save stays marked
  pending and is reported over serial.

## Phone controls

Connect to **NoiseMonitor**, password **quiet1234**. Stay connected if the phone
reports no internet, then open **http://192.168.4.1/** manually. No cloud account,
router or internet connection is needed. The page has labeled large controls,
keyboard focus indicators and text labels for all sound levels.

The sliders, volume, calibration and presets edit the same settings as the buttons.
Press **Save settings** to apply sliders. Live status polls every second; unsaved
slider edits are kept while device status updates. The page also offers Silence.
Anyone connected to this access point can change settings; change the SSID/password
in `setupWeb()` before deploying where the shared password is unsuitable.

HTTP API (form-encoded, not a JSON request body):

```text
GET /status
POST /set  orange=60&red=75&volume=22&cal=10
POST /set  preset=0
POST /set  silence=1
```

Preset IDs: 0 Lecture, 1 Group work, 2 Exam, 3 Custom. Requests validate all fields
before applying any change, reject unknown/duplicate fields and return HTTP 400
for invalid limits or nonnumeric values. Explicit thresholds override a preset
if both are provided. `/status` returns `db` (null until measured), `level`, `state`,
`orange`, `red`, `volume`, `preset`, `cal`, raw `vpp`, `measuring`, `voiceFault`, `saved`.
`saved` is false during the one-second save debounce or following a save failure.
When `measuring` is false the shown dB is the last valid reading, not a live measurement.

## Alert behavior

Samples use GPIO34 / ADC1 so they work while Wi-Fi is active. ADC samples are taken
cooperatively at up to 4 kHz, in 50 ms peak-to-peak windows, followed by an EMA with
approximately 1 second time constant. Scheduling and Wi-Fi can reduce sample rate;
windows with fewer than 20 samples are discarded. This is a classroom indicator,
not a precision audio acquisition system.

1. A level rises at its threshold and falls 3 dB below that threshold (hysteresis).
   Red blinks at 200 ms per on/off phase. A sustained red level for 2 seconds starts voice.
2. The mic is ignored while voice plays. BUSY must first go LOW and then HIGH;
   the firmware then waits another 500 ms before listening again.
3. A **5-second grace period** follows. Falling out of red ends the alert and starts
   a 10-second cooldown. Staying red starts the buzzer.
4. Buzzer runs for 3 seconds, then pauses for **800 ms**: 500 ms to discard acoustic
   tail, followed by 300 ms of fresh microphone windows. This resolves the spec's
   conflicting 300 ms pause and 500 ms settling requirements. A below-red check
   stops it; otherwise it repeats. Every sound-free measurement phase starts with
   a fresh EMA so speaker/buzzer readings cannot contaminate the check.
5. SILENCE immediately turns the buzzer off, queues voice stop, waits 600 ms before
   listening and imposes the cooldown. It does not alter the saved limits.

If BUSY never goes LOW within 2 seconds, or stays LOW for 15 seconds, the firmware
stops the track, flags **CHECK VOICE / SD** and continues through grace to a possible
buzzer. This fallback keeps a missing SD card or failed player from hanging the
alarm, but means **voice-before-buzzer cannot be guaranteed when playback fails**.
The fault clears on the next voice attempt. Test the actual voice during commissioning.
The extra 100 ms on manual/fault tails allows the queued STOP command to be sent
before the required 500 ms acoustic settling interval begins.
Missing OLED does not stop the firmware; the Wi-Fi page and serial remain available.
The main loop has no `delay()` or timed wait loops. Hardware I/O, OLED transfers,
NVS writes and the synchronous ESP32 WebServer still consume bounded execution time.

## Calibration and measurement limits

This firmware follows the spec's estimator:

```text
estimated dB = 20 * log10(max(ADC peak-to-peak counts, 1)) + calibration offset
```

The default +10 offset maps 32 counts peak-to-peak to roughly 40 dB. **It does not
guarantee that a real quiet classroom reads 40 dB.** Mic gain, ADC noise, mounting,
distance and supply all affect the result. Keep the MAX9814 gain wiring unchanged
while calibrating.

1. Assemble the final enclosure and place the reference meter's microphone next
   to the device mic. A calibrated meter is preferable; a phone app is only an
   approximate reference.
2. Use a steady sound near the intended classroom threshold. Keep the speaker and
   buzzer inactive. Allow several seconds for the display and mic gain to settle.
3. New offset = old offset + (reference dB − displayed dB). For example, reference
   65 and display 59 requires increasing offset by 6 dB. Save and recheck.
4. Check at quiet, moderate and loud conditions. Set classroom limits using the
   measured behavior in that room, and record the reference and test conditions.

**MAX9814 has automatic gain control (AGC), which compresses changes in acoustic
level. A single offset cannot correct that nonlinear behavior.** The estimator is
also not A-weighted and is not LAeq or a certified SPL reading. Readings and preset
values must not be used to establish hearing safety or regulatory compliance.
If reliable dB measurement over the full range becomes a requirement, agree on a
fixed-gain/calibrated microphone design and revise the acquisition/calibration;
do not claim this prototype solves that requirement through offset adjustment.

Primary API/protocol references:
[Espressif ADC API](https://docs.espressif.com/projects/arduino-esp32/en/latest/api/adc.html),
[DFRobot library implementation](https://github.com/DFRobot/DFRobotDFPlayerMini/blob/master/DFRobotDFPlayerMini.cpp).

## Bench acceptance checks

Controller regression checks are compiler-evaluated `static_assert` tests in
`NoiseMonitor/AlertLogicTests.h`. Build with them enabled using:

```powershell
arduino-cli compile --fqbn esp32:esp32:esp32doit-devkit-v1 --build-property "compiler.cpp.extra_flags=-DNOISE_MONITOR_SELF_TEST" "02 - Firmware/NoiseMonitor"
```

These exercise startup, transient rejection, sustained red, playback BUSY edges,
grace, cooldown, microphone masking, quiet/loud buzzer checks, missing/stuck BUSY,
silencing, hysteresis and timer rollover. A compile failure stops the build if a
controller assertion fails. They do not test physical audio, ADC calibration or Wi-Fi.

These require assembled hardware and have not been replaced by compilation:

1. Boot: LEDs/buzzer off during the 3-second settle; confirm the OLED and Wi-Fi work.
2. Change each setting by buttons and phone, check they agree; power cycle after
   save and confirm persistence. Try an invalid threshold pair via `/set`: HTTP 400.
3. Brief clap: no voice. Sustained loud input: 2-second red hold, audible voice,
   500 ms settle, 5-second grace, then buzzer only if the room remains loud.
4. Quiet the room during grace: no buzzer. Quiet it during buzzer: stops at the
   next off/check cycle. Verify the device does not react to its own speaker.
5. Press SILENCE during voice and buzzer; verify immediate cancellation and cooldown.
6. Remove SD / disconnect BUSY (power off before rewiring): verify timeout warning,
   working controls and fallback. Confirm real playback again after restoring it.
7. Compare microphone readings at several reference sound levels; record AGC limits.
