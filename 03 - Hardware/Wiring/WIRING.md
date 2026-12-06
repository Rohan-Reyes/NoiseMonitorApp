# Hardware Wiring Guide — ESP32 Classroom Noise Monitor ("Yohoo Quiet" Edition)

This document provides complete connection tables, electrical explanations, and step-by-step assembly instructions for building the Classroom Noise Monitor on a solderless breadboard or prototyping board.

All pin assignments strictly follow **[SPEC.md](<../../01 - Project Overview/SPEC.md>) §2** and correspond directly to the firmware constants defined in [NoiseMonitor.ino](<../../02 - Firmware/NoiseMonitor/NoiseMonitor.ino>).

---

## 1. Complete Pin Connection Master Table

### 1.1. Power Distribution Rails

| Power Rail | Voltage | Supplied From | Connected Components | Wire Color Convention |
|---|---|---|---|---|
| **5V Rail** (VIN) | 5.0 V DC (USB) | ESP32 `VIN` pin (from USB 5V adapter) | DFPlayer Mini `VCC`, Active Buzzer `(+)` terminal | **Red** |
| **3.3V Rail** (3V3) | 3.3 V DC (Regulated) | ESP32 `3V3` pin (internal LDO) | MAX9814 `VDD`, OLED Display `VCC` | **Orange / Yellow** |
| **GND Rail** | 0.0 V (Common Ground) | ESP32 `GND` pin | Common to ALL modules, sensor, transistor emitter, LEDs, buttons, and bypass capacitors | **Black / Dark Blue** |

> [!IMPORTANT]
> The ESP32 is powered via USB (5V, ≥1.0A). The `VIN` pin provides raw 5V bus power for the audio amplifier (DFPlayer Mini) and buzzer. **Never** connect 5V to the ESP32 `3V3` pin or to 3.3V-only peripherals (OLED, MAX9814).

---

### 1.2. Peripherals to ESP32 Pin Mapping

| Peripheral / Module | Peripheral Pin | ESP32 DevKit V1 Pin | Function / Type | Interface Notes & Series Components |
|---|---|---|---|---|
| **MAX9814 Mic** | `OUT` | **GPIO34** | ADC1_CH6 (Input) | Analog output. ADC1 remains fully functional when Wi-Fi AP is active. |
| | `VDD` | **3V3 Rail** | Power (3.3V) | Clean analog supply. |
| | `GND` | **GND Rail** | Ground | Direct connection to breadboard GND bus. |
| | `GAIN` | *(Unconnected)* | Configuration | Floating sets default AGC gain to **60 dB**. |
| | `AR` | *(Unconnected)* | Configuration | Floating sets default 1:4000 Attack/Release ratio. |
| **Green LED** | Anode (+) | **GPIO25** | Digital Output | Series **220 Ω** resistor (R1) between GPIO25 and LED anode. |
| | Cathode (−) | **GND Rail** | Ground | Cathode (flat edge/shorter leg) directly to GND. |
| **Orange LED** | Anode (+) | **GPIO26** | Digital Output | Series **220 Ω** resistor (R2) between GPIO26 and LED anode. |
| | Cathode (−) | **GND Rail** | Ground | Cathode (flat edge/shorter leg) directly to GND. |
| **Red LED** | Anode (+) | **GPIO27** | Digital Output | Series **220 Ω** resistor (R3) between GPIO27 and LED anode. Blinks in RED state. |
| | Cathode (−) | **GND Rail** | Ground | Cathode (flat edge/shorter leg) directly to GND. |
| **Active Buzzer** | Positive (+) | **5V Rail** (VIN) | Power | Connect to 5V bus. |
| | Negative (−) | **Collector (C)** of Q1 | Switched Ground | Collector of 2N2222 NPN transistor. |
| **2N2222 Transistor** | Base (B) | **GPIO32** | Digital Output | **1 kΩ** resistor (R4) between GPIO32 and Transistor Base. |
| | Emitter (E) | **GND Rail** | Ground | Transistor Emitter connects directly to GND. |
| **1N4148 Diode** | Cathode (Band) | Buzzer (+) / **5V** | Flyback Protection | Cathode (striped end) connects to 5V; Anode connects to Buzzer (−) / Collector. |
| | Anode | Buzzer (−) / Collector | Flyback Protection | Clamps inductive turn-off spike to protect Q1. |
| **DFPlayer Mini** | `VCC` (Pin 1) | **5V Rail** (VIN) | Power | 5V supply. Place **220µF–470µF capacitor** directly across VCC & GND. |
| | `RX` (Pin 2) | **GPIO17** (TX2) | UART RX (DFPlayer) | **1 kΩ** resistor (R5) in series between GPIO17 and DFPlayer RX. |
| | `TX` (Pin 3) | **GPIO16** (RX2) | UART TX (DFPlayer) | Direct connection to ESP32 GPIO16 (DFPlayer outputs 3.3V logic). |
| | `BUSY` (Pin 16) | **GPIO4** | Digital Input | LOW = Audio playing; HIGH = Idle. Internal pull-up enabled. |
| | `GND` (Pin 7/10) | **GND Rail** | Ground | Connect to common GND bus. |
| | `SPK_1` (Pin 6) | Speaker (+) | Audio Differential | Direct to speaker. **DO NOT connect to ground.** |
| | `SPK_2` (Pin 8) | Speaker (−) | Audio Differential | Direct to speaker. **DO NOT connect to ground.** |
| **OLED Display** | `VCC` | **3V3 Rail** | Power (3.3V) | SSD1306 128×64 I2C display. |
| | `GND` | **GND Rail** | Ground | Connect to GND bus. |
| | `SCL` | **GPIO22** | I2C Clock (SCL) | Hardware I2C Clock. |
| | `SDA` | **GPIO21** | I2C Data (SDA) | Hardware I2C Data (Address: `0x3C`). |
| **Button UP** | Pin 1 | **GPIO13** | Digital Input | Configured in firmware as `INPUT_PULLUP`. |
| | Pin 2 | **GND Rail** | Ground | Pressing connects GPIO13 to GND (Active LOW). |
| **Button DOWN** | Pin 1 | **GPIO14** | Digital Input | Configured in firmware as `INPUT_PULLUP`. |
| | Pin 2 | **GND Rail** | Ground | Pressing connects GPIO14 to GND (Active LOW). |
| **Button SELECT** | Pin 1 | **GPIO18** | Digital Input | Configured in firmware as `INPUT_PULLUP` (Menu navigation). |
| | Pin 2 | **GND Rail** | Ground | Pressing connects GPIO18 to GND (Active LOW). |
| **Button SILENCE** | Pin 1 | **GPIO19** | Digital Input | Configured in firmware as `INPUT_PULLUP` (Large 12×12 mm button). |
| | Pin 2 | **GND Rail** | Ground | Immediately silences alarm and resets monitor. |
| **Button PAUSE/ARM** | Pin 1 | **GPIO33** | Digital Input | Configured in firmware as `INPUT_PULLUP`. Toggles Active / Paused monitoring. |
| | Pin 2 | **GND Rail** | Ground | Pressing connects GPIO33 to GND (Active LOW). |
| **Button MODE** | Pin 1 | **GPIO23** | Digital Input | Configured in firmware as `INPUT_PULLUP`. One-press preset cycle (Lecture/Group/Exam). |
| | Pin 2 | **GND Rail** | Ground | Pressing connects GPIO23 to GND (Active LOW). |
| **Button VOICE TEST** | Pin 1 | **GPIO35** | Digital Input | Input-only pin: requires external **10 kΩ pull-up resistor (R6)** to 3.3V. |
| | Pin 2 | **GND Rail** | Ground | Pressing triggers manual "Yohoo, Quiet!" voice test. |

---

## 2. Circuit Subsystem Details

### 2.1. 2N2222 Buzzer Driver Circuit (Low-Side NPN Switch)

```
       +5V Rail (VIN)
          |
          +----------+
          |          |
        [+]         --- (Cathode: Striped band)
      Buzzer        / \  1N4148 Diode
        [-]         --- (Anode)
          |          |
          +----------+
          |
       Collector (C)
         /
ESP32   |   2N2222 NPN
GPIO32 -[ 1 kΩ ]-- Base (B)
(R4)    | \
         v  Emitter (E)
          |
         GND
```

#### Why this driver is required:
1. **Current Limit:** The ESP32 GPIO pins have a recommended maximum output current of **12 mA** (20 mA absolute maximum). A 5V active buzzer draws **25–35 mA**, which can damage GPIO32 or cause CPU resets if driven directly.
2. **Voltage Mismatch:** The buzzer requires 5V for full acoustic output (~85 dB). Driving it from a 3.3V GPIO produces a faint, muffled beep.
3. **Inductive Spike Protection:** The 1N4148 diode prevents back-EMF voltage spikes generated by the buzzer coil from puncturing the transistor junction upon switch-off.
4. **2N2222 TO-92 Pinout Check (Flat face toward you):**
   - Pin 1 (Left): **Emitter** (E) → GND
   - Pin 2 (Center): **Base** (B) → 1 kΩ to GPIO32
   - Pin 3 (Right): **Collector** (C) → Buzzer (−)

---

### 2.2. DFPlayer Mini Audio Interface & Decoupling

```
 ESP32 TX2 (GPIO17) ----[ 1 kΩ ]----> Pin 2 (RX)  DFPlayer Mini
                                                  +-----------+
 ESP32 RX2 (GPIO16) <----------------- Pin 3 (TX)  |           |
                                                  |  DFPlayer |
 ESP32 GPIO4        <----------------- Pin 16(BUSY)|   Mini   |
                                                  |           |
 5V Rail (VIN) ----------------------- Pin 1 (VCC)|           |
     |                                            |           |
   +[ ] 220µF-470µF Electrolytic Cap              |           |
   -[ ]                               Pin 7/10    |           |
     |-------------------------------- (GND)      |           |
    GND                                           +-----------+
                                                    |       |
                                                  Pin 6   Pin 8
                                                 (SPK_1) (SPK_2)
                                                    |       |
                                                    +-[SPK]-+
                                                   3W 4-8Ω Speaker
                                                (DO NOT GROUND!)
```

#### Key DFPlayer Wiring Rules:
1. **1 kΩ Series Resistor on RX:** The DFPlayer's chip runs at 3.3V internally even when the module is fed 5V. The 1 kΩ series resistor on RX limits current between the two boards and is the standard fix for the audible hiss/buzz caused by UART crosstalk.
2. **220 µF – 470 µF Decoupling Capacitor:** The onboard 3W class-D/AB audio amplifier creates high instantaneous current draws (up to 400 mA) when speaking "Yohoo, Quiet!". Without this electrolytic capacitor across `VCC` and `GND`, the 5V bus can sag, causing the ESP32 to brown out and restart. Connect the capacitor as close as physically possible to the DFPlayer power pins, observing polarity (striped side = negative).
3. **Bridge-Tied Load (BTL) Speaker Output:** The `SPK_1` and `SPK_2` pins carry differential audio. **Never connect either speaker terminal to GND**, or the internal amplifier IC will burn out immediately.

---

### 2.3. MAX9814 Microphone Conditioning

- **Power:** Connect `VDD` to the **3.3V rail** (not 5V, to prevent analog saturation). Connect `GND` to breadboard common ground.
- **Signal:** Connect `OUT` directly to **GPIO34**. GPIO34 is part of ADC1 (ADC1_CH6). In ESP32, ADC2 cannot be used when Wi-Fi is active; ADC1 is immune to Wi-Fi conflicts.
- **Configuration Pins:**
  - `GAIN`: Leave floating (unconnected). This activates the default **60 dB gain** suitable for monitoring normal classroom speech (50–85 dB).
  - `AR`: Leave floating. This sets the default 1:4000 Attack/Release compression ratio.

---

### 2.4. OLED Display (SSD1306 I2C)

- `VCC` → 3.3V Rail (matches ESP32 logic level).
- `GND` → GND Rail.
- `SCL` → GPIO22 (ESP32 hardware I2C clock).
- `SDA` → GPIO21 (ESP32 hardware I2C data).
- Address: `0x3C` (default for 0.96" 128×64 OLED).

---

### 2.5. Push Buttons (Active LOW with Internal Pull-Ups)

All 4 push buttons use the ESP32's built-in software pull-up resistors (`pinMode(pin, INPUT_PULLUP)`):
- **UP Button:** GPIO13 to Button terminal 1; Button terminal 2 to GND.
- **DOWN Button:** GPIO14 to Button terminal 1; Button terminal 2 to GND.
- **SELECT / MENU Button:** GPIO18 to Button terminal 1; Button terminal 2 to GND.
- **SILENCE / RESET Button:** GPIO19 to Button terminal 1; Button terminal 2 to GND. (Use a distinct large/colored pushbutton for accessibility).
- *No external pull-up resistors or debouncing ICs are required.* Software debouncing is implemented in firmware.

---

## 3. Step-by-Step Breadboard Build Instructions

### Step 1: Place Components & Distribute Power Rails
1. Straddle the **ESP32 DevKit V1** across the center divider of the 830-point breadboard, leaving room for wires on both sides.
2. Label or designate the upper breadboard power rail as **5V (Red)** and **GND (Blue/Black)**.
3. Label or designate the lower breadboard power rail as **3.3V (Orange)** and **GND (Blue/Black)**.
4. Jumper the ESP32 `VIN` pin to the top 5V rail.
5. Jumper the ESP32 `3V3` pin to the bottom 3.3V rail.
6. Connect both breadboard ground rails together using a black jumper wire, and connect the ESP32 `GND` pin to this common ground.

### Step 2: Wire the MAX9814 Microphone
1. Place the MAX9814 module on the breadboard.
2. Connect `VDD` to the 3.3V rail.
3. Connect `GND` to the common ground rail.
4. Connect `OUT` to **GPIO34** using a short jumper wire to minimize noise pickup.
5. Verify that `GAIN` and `AR` pins have no wires attached (left floating).

### Step 3: Wire the 3 Status LEDs
1. Insert the Green, Orange, and Red LEDs with cathodes connected towards the ground rail.
2. Place a **220 Ω** resistor between **GPIO25** and the Green LED anode.
3. Place a **220 Ω** resistor between **GPIO26** and the Orange LED anode.
4. Place a **220 Ω** resistor between **GPIO27** and the Red LED anode.
5. Connect all three LED cathodes to the ground rail.

### Step 4: Wire the 2N2222 Buzzer Subsystem
1. Place the 2N2222 NPN transistor into the breadboard (note pinout: E-B-C with flat face forward).
2. Connect the **Emitter** (Pin 1) to the GND rail.
3. Connect a **1 kΩ** resistor from **GPIO32** to the **Base** (Pin 2).
4. Connect the **Collector** (Pin 3) to the negative (−) lead of the 5V active buzzer.
5. Connect the positive (+) lead of the active buzzer to the 5V rail.
6. Insert the **1N4148 diode** directly in parallel with the buzzer:
   - Striped end (Cathode) to the positive (+) 5V buzzer terminal.
   - Plain end (Anode) to the negative (−) buzzer terminal (Collector).

### Step 5: Wire the DFPlayer Mini & Speaker
1. Place the DFPlayer Mini on the breadboard.
2. Insert the **220 µF – 470 µF electrolytic capacitor** directly across DFPlayer `VCC` (Pin 1) and `GND` (Pin 7 or 10). Pay attention to polarity: the white stripe (−) goes to GND.
3. Connect `VCC` (Pin 1) to the 5V rail.
4. Connect `GND` (Pin 7 or 10) to the GND rail.
5. Place a **1 kΩ** resistor between ESP32 **GPIO17** (TX2) and DFPlayer `RX` (Pin 2).
6. Connect ESP32 **GPIO16** (RX2) directly to DFPlayer `TX` (Pin 3).
7. Connect ESP32 **GPIO4** directly to DFPlayer `BUSY` (Pin 16).
8. Connect the two speaker wires directly to `SPK_1` (Pin 6) and `SPK_2` (Pin 8). Do NOT connect either wire to ground.

### Step 6: Wire the OLED Display
1. Place the 0.96" I2C OLED display on the breadboard.
2. Connect `VCC` to the 3.3V rail.
3. Connect `GND` to the common ground rail.
4. Connect `SDA` to **GPIO21**.
5. Connect `SCL` to **GPIO22**.

### Step 7: Wire the 4 Push Buttons
1. Insert four tactile push buttons across the center breadboard divider or open slots.
2. Connect one terminal of each button to the common ground rail.
3. Connect the other terminal of:
   - Button UP (SW1) to **GPIO13**.
   - Button DOWN (SW2) to **GPIO14**.
   - Button SELECT (SW3) to **GPIO18**.
   - Button SILENCE / RESET (SW4) to **GPIO19**.

---

## 4. Pre-Power Smoke Test & Checklist

Before plugging in the USB power cable, perform these five verification checks using a digital multimeter in continuity / resistance mode:

1. **Short-Circuit Check:** Measure resistance between 5V rail and GND rail. It must read >1 kΩ (charging the capacitor briefly). If 0 Ω, STOP: find and resolve the short before applying power.
2. **3.3V Isolation Check:** Measure resistance between 5V rail and 3.3V rail. It must NOT be shorted.
3. **Electrolytic Polarity Check:** Verify the 220µF/470µF capacitor negative stripe is securely tied to GND.
4. **Speaker Isolation:** Measure resistance between either speaker lead and GND. It must show open circuit (infinite resistance).
5. **Transistor Orientation:** Confirm the 2N2222 flat face matches the pin sequence Emitter (GND), Base (1k to GPIO32), Collector (Buzzer −).

---

## 5. Hardware Troubleshooting Guide

| Symptom | Probable Cause | Verification & Fix |
|---|---|---|
| **ESP32 reboots when audio plays** | Voltage sag caused by DFPlayer audio amplifier power draw | Add or increase the electrolytic capacitor across DFPlayer VCC/GND (use 470µF 16V). Ensure USB power supply is rated at least 1.5A–2.0A. |
| **OLED screen is completely blank** | Loose I2C lines or mismatched address | Check SDA/SCL wiring (GPIO21/22). Run an I2C scanner sketch to verify display responds at `0x3C`. Ensure display VCC is on 3.3V. |
| **Loud buzzing/hissing from speaker** | Missing series resistor on DFPlayer RX or ground loop | Verify 1 kΩ resistor is present between ESP32 GPIO17 and DFPlayer RX. Keep speaker wires away from Wi-Fi antenna and power rails. |
| **Buzzer does not sound during alert** | 2N2222 reversed or buzzer polarity inverted | Confirm buzzer (+) is on 5V and (−) is on Collector. Check 1 kΩ resistor on Base (GPIO32). Measure voltage on Collector: should drop to ~0.2V when active. |
| **Microphone reads 0 dB or max dB constant** | Wiring error on GPIO34 or VDD on wrong voltage | Check MAX9814 OUT is on GPIO34. Verify VDD is receiving 3.3V. Ensure GAIN pin is floating. |
| **Pushbuttons do not trigger menu/silence** | Buttons wired across normally-closed contacts or missing ground | Tactile switches have 4 pins in paired internal pairs; ensure the connection is made across the switching pair. Test continuity to GND when pressed. |
