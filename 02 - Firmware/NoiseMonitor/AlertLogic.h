#pragma once
#include <stdint.h>

// Hardware-independent alert sequencing. All elapsed arithmetic survives millis rollover.
enum class AlertState { SETTLE, MONITOR, VOICE, VOICE_TAIL, GRACE, BUZZER, CHECK_TAIL, CHECK, PAUSED };
enum class Level { GREEN, ORANGE, RED };

constexpr Level classify(float db, Level previous, int orange, int red) {
  if (db >= red) return Level::RED;
  if (previous == Level::RED && db >= red - 3) return Level::RED;
  if (db >= orange) return Level::ORANGE;
  if (previous != Level::GREEN && db >= orange - 3) return Level::ORANGE;
  return Level::GREEN;
}

struct AlertLogic {
  AlertState state = AlertState::SETTLE;
  uint32_t entered = 0, redSince = 0, cooldownSince = 0;
  bool redTiming = false, cooldown = false, voiceSeenBusy = false;
  bool playVoice = false, stopVoice = false, voiceFault = false;
  bool checkHadSample = false, checkQuiet = false;
  bool manualTail = false, manualTestVoice = false, pausedBeforeTest = false;
  uint32_t tailMs = 500;

  constexpr bool measuring() const {
    return state == AlertState::MONITOR || state == AlertState::GRACE ||
           state == AlertState::CHECK || state == AlertState::PAUSED;
  }
  constexpr bool buzzing() const { return state == AlertState::BUZZER; }
  constexpr bool paused() const { return state == AlertState::PAUSED; }
  constexpr void enter(AlertState next, uint32_t now) { state = next; entered = now; }
  constexpr void monitor(uint32_t now) {
    enter(AlertState::MONITOR, now);
    redTiming = false;
    cooldown = true;
    cooldownSince = now;
  }
  constexpr void silence(uint32_t now) {
    stopVoice = true;
    manualTestVoice = false;
    pausedBeforeTest = false;
    monitor(now);
    // Also enforce a microphone tail after a manually stopped voice/buzzer.
    enter(AlertState::VOICE_TAIL, now);
    tailMs = 600; // Includes up to 100 ms until the queued STOP reaches UART.
    manualTail = true;
  }
  constexpr void setPaused(bool pauseNow, uint32_t now) {
    if (pauseNow) {
      if (state == AlertState::VOICE || state == AlertState::BUZZER) stopVoice = true;
      redTiming = false;
      manualTail = false;
      manualTestVoice = false;
      pausedBeforeTest = false;
      enter(AlertState::PAUSED, now);
    } else if (state == AlertState::PAUSED) {
      redTiming = false;
      cooldown = false;
      enter(AlertState::MONITOR, now);
    }
  }
  constexpr void triggerTestVoice(uint32_t now) {
    pausedBeforeTest = (state == AlertState::PAUSED);
    manualTestVoice = true;
    manualTail = false;
    redTiming = false;
    voiceSeenBusy = false;
    voiceFault = false;
    enter(AlertState::VOICE, now);
    playVoice = true;
  }

  constexpr void tick(uint32_t now, Level level, bool newSample, bool busy) {
    playVoice = false;
    if (cooldown && uint32_t(now - cooldownSince) >= 10000) cooldown = false;
    switch (state) {
      case AlertState::SETTLE:
        if (uint32_t(now - entered) >= 3000) enter(AlertState::MONITOR, now);
        break;
      case AlertState::PAUSED:
        // Monitoring stays muted; measurement continues for display only.
        break;
      case AlertState::MONITOR:
        if (!newSample) break;
        if (level != Level::RED || cooldown) redTiming = false;
        else if (!redTiming) { redTiming = true; redSince = now; }
        else if (uint32_t(now - redSince) >= 2000) {
          voiceSeenBusy = false;
          voiceFault = false;
          manualTestVoice = false;
          enter(AlertState::VOICE, now);
          playVoice = true;
        }
        break;
      case AlertState::VOICE:
        if (busy) voiceSeenBusy = true;
        if (voiceSeenBusy && !busy) { tailMs = 500; enter(AlertState::VOICE_TAIL, now); }
        else if ((!voiceSeenBusy && uint32_t(now - entered) >= 2000) ||
                 uint32_t(now - entered) >= 15000) {
          voiceFault = true; // Missing track/module or stuck BUSY: never hang the alarm.
          stopVoice = true;
          tailMs = 600;
          enter(AlertState::VOICE_TAIL, now);
        }
        break;
      case AlertState::VOICE_TAIL:
        if (uint32_t(now - entered) >= tailMs) {
          if (manualTail) { manualTail = false; monitor(now); }
          else if (manualTestVoice) {
            manualTestVoice = false;
            if (pausedBeforeTest) { pausedBeforeTest = false; enter(AlertState::PAUSED, now); }
            else { redTiming = false; enter(AlertState::MONITOR, now); }
          }
          else enter(AlertState::GRACE, now);
        }
        break;
      case AlertState::GRACE:
        if (newSample && level != Level::RED) monitor(now);
        else if (uint32_t(now - entered) >= 5000 && newSample) enter(AlertState::BUZZER, now);
        break;
      case AlertState::BUZZER:
        if (uint32_t(now - entered) >= 3000) enter(AlertState::CHECK_TAIL, now);
        break;
      case AlertState::CHECK_TAIL:
        if (uint32_t(now - entered) >= 500) {
          checkHadSample = checkQuiet = false;
          enter(AlertState::CHECK, now);
        }
        break;
      case AlertState::CHECK:
        if (newSample) { checkHadSample = true; checkQuiet = level != Level::RED; }
        if (uint32_t(now - entered) >= 300 && checkHadSample) {
          if (checkQuiet) monitor(now);
          else enter(AlertState::BUZZER, now);
        }
        break;
    }
  }
};
