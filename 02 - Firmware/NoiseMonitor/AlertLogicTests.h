#pragma once
#include "AlertLogic.h"

// Compiler-evaluated behavior checks. Enable with -DNOISE_MONITOR_SELF_TEST.
// These exercise the actual controller, without needing a connected ESP32.
namespace AlertTests {
constexpr bool startupAndHold() {
  AlertLogic a;
  a.tick(2999,Level::RED,true,false);
  if(a.measuring()||a.buzzing())return false;
  a.tick(3000,Level::RED,true,false);
  a.tick(3050,Level::RED,true,false);
  a.tick(4000,Level::GREEN,true,false); // Clap/brief excursion cancels the hold.
  a.tick(4050,Level::RED,true,false);
  a.tick(6049,Level::RED,true,false);
  if(a.state!=AlertState::MONITOR)return false;
  a.tick(6050,Level::RED,true,false);
  return a.playVoice&&a.state==AlertState::VOICE&&!a.measuring()&&!a.buzzing();
}
constexpr bool voiceGraceAndBuzzer() {
  AlertLogic a;a.enter(AlertState::VOICE,1000);
  a.tick(1100,Level::RED,false,false); // Initial idle BUSY must not finish a voice.
  if(a.state!=AlertState::VOICE)return false;
  a.tick(1200,Level::RED,false,true);
  a.tick(2000,Level::RED,false,false);
  a.tick(2499,Level::RED,false,false);
  if(a.measuring())return false;
  a.tick(2500,Level::RED,false,false);
  if(a.state!=AlertState::GRACE||!a.measuring())return false;
  a.tick(7499,Level::RED,true,false);
  if(a.buzzing())return false;
  a.tick(7500,Level::RED,true,false);
  if(!a.buzzing()||a.measuring())return false;
  a.tick(10500,Level::RED,false,false);
  a.tick(10999,Level::RED,false,false);
  if(a.measuring()||a.buzzing())return false;
  a.tick(11000,Level::RED,false,false);
  a.tick(11050,Level::GREEN,true,false);
  a.tick(11299,Level::GREEN,true,false);
  if(a.state!=AlertState::CHECK)return false;
  a.tick(11300,Level::GREEN,true,false);
  return a.state==AlertState::MONITOR&&a.cooldown&&!a.buzzing();
}
constexpr bool quietGraceAndCooldown() {
  AlertLogic a;a.enter(AlertState::GRACE,100);
  a.tick(150,Level::ORANGE,true,false);
  if(a.state!=AlertState::MONITOR||!a.cooldown)return false;
  a.tick(10000,Level::RED,true,false);
  if(a.redTiming)return false;
  a.tick(10150,Level::RED,true,false);
  a.tick(12150,Level::RED,true,false);
  return a.playVoice;
}
constexpr bool missingVoiceAndSilence() {
  AlertLogic a;a.enter(AlertState::VOICE,100);
  a.tick(2099,Level::RED,false,false);
  if(a.voiceFault)return false;
  a.tick(2100,Level::RED,false,false);
  if(!a.voiceFault||!a.stopVoice||a.state!=AlertState::VOICE_TAIL)return false;
  a.tick(2699,Level::RED,false,false);
  if(a.measuring())return false;
  a.tick(2700,Level::RED,false,false);
  if(a.state!=AlertState::GRACE)return false;
  a.enter(AlertState::BUZZER,3000);a.silence(3100);
  if(a.buzzing()||a.measuring()||!a.stopVoice)return false;
  a.tick(3699,Level::RED,false,false);
  if(a.measuring())return false;
  a.tick(3700,Level::RED,false,false);
  return a.state==AlertState::MONITOR&&a.cooldown;
}
constexpr bool stuckBusy() {
  AlertLogic a;a.enter(AlertState::VOICE,100);
  a.tick(15099,Level::RED,false,true);
  if(a.voiceFault)return false;
  a.tick(15100,Level::RED,false,true);
  return a.voiceFault&&a.stopVoice&&a.state==AlertState::VOICE_TAIL;
}
constexpr bool loudCheckAndNoSamples() {
  AlertLogic a;a.enter(AlertState::CHECK,100);
  a.tick(500,Level::GREEN,false,false);
  if(a.state!=AlertState::CHECK)return false; // Stale data cannot silence the buzzer.
  a.tick(550,Level::RED,true,false);
  return a.buzzing()&&!a.measuring();
}
constexpr bool rollover() {
  AlertLogic a;a.enter(AlertState::BUZZER,0xffffff00U);
  a.tick(uint32_t(0xffffff00U+2999U),Level::RED,false,false);
  if(!a.buzzing())return false;
  a.tick(uint32_t(0xffffff00U+3000U),Level::RED,false,false);
  return a.state==AlertState::CHECK_TAIL;
}
constexpr bool pauseAndResume() {
  AlertLogic a;a.enter(AlertState::BUZZER,100);
  a.setPaused(true,200);
  if(!a.paused()||a.buzzing()||!a.measuring())return false;
  a.tick(5000,Level::RED,true,false);
  if(a.state!=AlertState::PAUSED||a.playVoice||a.buzzing())return false;
  a.setPaused(false,5100);
  if(a.state!=AlertState::MONITOR||a.paused())return false;
  a.tick(5200,Level::RED,true,false);
  a.tick(7200,Level::RED,true,false);
  return a.playVoice&&a.state==AlertState::VOICE;
}
constexpr bool manualVoiceTest() {
  AlertLogic a;a.enter(AlertState::PAUSED,100);
  a.triggerTestVoice(200);
  if(!a.playVoice||a.state!=AlertState::VOICE||a.measuring())return false;
  a.tick(300,Level::RED,false,true);
  a.tick(1200,Level::RED,false,false);
  if(a.state!=AlertState::VOICE_TAIL)return false;
  a.tick(1700,Level::RED,false,false);
  return a.state==AlertState::PAUSED&&!a.buzzing();
}
static_assert(classify(75,Level::GREEN,60,75)==Level::RED,"Red boundary");
static_assert(classify(72,Level::RED,60,75)==Level::RED,"Red hysteresis hold");
static_assert(classify(71.9f,Level::RED,60,75)==Level::ORANGE,"Red hysteresis exit");
static_assert(classify(57,Level::ORANGE,60,75)==Level::ORANGE,"Orange hysteresis hold");
static_assert(classify(56.9f,Level::ORANGE,60,75)==Level::GREEN,"Orange hysteresis exit");
static_assert(startupAndHold(),"Startup, transient rejection and red hold");
static_assert(voiceGraceAndBuzzer(),"Voice, tail, grace, buzzer and quiet check");
static_assert(quietGraceAndCooldown(),"Quiet grace and cooldown");
static_assert(missingVoiceAndSilence(),"Missing voice and manual cancellation");
static_assert(stuckBusy(),"BUSY watchdog");
static_assert(loudCheckAndNoSamples(),"Buzzer recheck and stale-data protection");
static_assert(rollover(),"millis rollover");
static_assert(pauseAndResume(),"Pause and resume monitoring");
static_assert(manualVoiceTest(),"Manual voice test without buzzer escalation");
}
