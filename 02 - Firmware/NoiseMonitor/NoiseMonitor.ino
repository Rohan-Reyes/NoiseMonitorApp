/* ESP32-WROOM-32 / Arduino-ESP32 3.x. See ../README.md before building. */
#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <Preferences.h>
#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <DFRobotDFPlayerMini.h>
#include <math.h>
#include <stdlib.h>
#include "AlertLogic.h"
#include "WebPage.h"
#ifdef NOISE_MONITOR_SELF_TEST
#include "AlertLogicTests.h"
#endif

constexpr uint8_t MIC=34, GREEN_LED=25, ORANGE_LED=26, RED_LED=27, BUZZER=32;
constexpr uint8_t DF_RX=16, DF_TX=17, DF_BUSY=4, SDA_PIN=21, SCL_PIN=22;
constexpr uint8_t UP=13, DOWN=14, SELECT=18, SILENCE=19;
constexpr uint8_t PAUSE_BTN=33, MODE_BTN=23, TEST_VOICE_BTN=35; // GPIO35 uses external 10k pull-up (R6).
constexpr float DEFAULT_CAL=10.0f; // 32 ADC counts peak-to-peak -> approximately 40 dB.
constexpr uint32_t SAMPLE_US=250, WINDOW_MS=50;
const char *PRESETS[]={"Lecture","Group work","Exam","Custom"};
const char *LEVELS[]={"QUIET","MODERATE","LOUD"};
const char *STATES[]={"Settling","Monitoring","Voice warning","Speaker settling",
                     "Grace period","Buzzer alert","Buzzer settling","Checking room","Paused"};

struct Settings { int orange=60,red=75,volume=22,preset=3; float cal=DEFAULT_CAL; } cfg;
Preferences prefs;
WebServer server(80);
Adafruit_SSD1306 display(128,64,&Wire,-1);
DFRobotDFPlayerMini dfPlayer;
AlertLogic alert;
Level level=Level::GREEN;
bool oledOK=false,nvsOK=false,apOK=false,dbValid=false,wasMeasuring=false;
bool settingsDirty=false,volumePending=true,playPending=false,stopPending=false;
uint32_t changedAt=0,lastDisplay=0,lastSerial=0,lastDfCommand=0;
float db=0;
uint16_t lastVpp=0,adcMin=4095,adcMax=0;
uint32_t windowStart=0,nextSample=0,samples=0;
bool emaSeed=true;
int editField=-1;
uint32_t menuActivity=0;

void resetMeasurement(uint32_t now) {
  adcMin=4095;adcMax=0;samples=0;windowStart=now;nextSample=micros();emaSeed=true;
}
bool measure(uint32_t now) {
  if (!alert.measuring()) { wasMeasuring=false;return false; }
  if (!wasMeasuring) { resetMeasurement(now);wasMeasuring=true; }
  uint32_t us=micros();
  if (int32_t(us-nextSample)>=0) {
    nextSample=us+SAMPLE_US;
    uint16_t value=analogRead(MIC);
    if(value<adcMin)adcMin=value;if(value>adcMax)adcMax=value;++samples;
  }
  if(uint32_t(now-windowStart)<WINDOW_MS)return false;
  // Discard starved windows (e.g. a slow HTTP client), never classify a lone ADC sample.
  bool valid=samples>=20;
  if(valid) {
    lastVpp=adcMax-adcMin;
    float measured=20.0f*log10f(float(lastVpp?lastVpp:1))+cfg.cal;
    float alpha=1.0f-expf(-float(now-windowStart)/1000.0f);
    db=emaSeed?measured:db+alpha*(measured-db);
    emaSeed=false;dbValid=true;
    level=classify(db,level,cfg.orange,cfg.red);
  }
  adcMin=4095;adcMax=0;samples=0;windowStart=now;
  return valid;
}

bool validSettings(const Settings &s) {
  return s.orange>=40&&s.orange<=95&&s.red>=45&&s.red<=100&&s.red>=s.orange+5&&
         s.volume>=0&&s.volume<=30&&s.preset>=0&&s.preset<=3&&
         isfinite(s.cal)&&s.cal>=-40&&s.cal<=80;
}
void preset(Settings &s,int p) {
  s.preset=p;
  if(p==0){s.orange=55;s.red=70;}
  if(p==1){s.orange=65;s.red=80;}
  if(p==2){s.orange=45;s.red=60;}
}
void loadSettings() {
  nvsOK=prefs.begin("noise-monitor",false);
  if(!nvsOK)return;
  // A single blob prevents mixed thresholds after power loss during a save.
  if(prefs.getBytesLength("settings")==sizeof(Settings)) {
    Settings loaded;
    prefs.getBytes("settings",&loaded,sizeof(loaded));
    if(validSettings(loaded))cfg=loaded;
  }
}
void applySettings(const Settings &s) {
  if(s.orange==cfg.orange&&s.red==cfg.red&&s.volume==cfg.volume&&
     s.preset==cfg.preset&&s.cal==cfg.cal)return;
  bool recalibrate=s.cal!=cfg.cal;
  if(s.volume!=cfg.volume)volumePending=true;
  cfg=s;settingsDirty=true;changedAt=millis();
  alert.redTiming=false;
  if(recalibrate){resetMeasurement(millis());dbValid=false;}
  if(dbValid)level=classify(db,Level::GREEN,cfg.orange,cfg.red);
}
void saveSettings(uint32_t now) {
  if(settingsDirty&&uint32_t(now-changedAt)>=1000) {
    if(nvsOK&&prefs.putBytes("settings",&cfg,sizeof(cfg))==sizeof(cfg))settingsDirty=false;
    else { changedAt=now;Serial.println("NVS save failed; settings currently RAM only."); }
  }
}

// Runtime DFPlayer frames avoid the DFRobot library's internal delay(10) and ACK waits.
// Same documented protocol as playMp3Folder(1), volume(), stop(); one command/100 ms.
void sendDf(uint8_t command,uint16_t value) {
  uint8_t frame[]={0x7e,0xff,0x06,command,0x00,uint8_t(value>>8),uint8_t(value),0,0,0xef};
  uint16_t sum=uint16_t(0-(0xff+0x06+command+frame[5]+frame[6]));
  frame[7]=sum>>8;frame[8]=sum&255;
  Serial2.write(frame,sizeof(frame));lastDfCommand=millis();
}
void servicePlayer(uint32_t now) {
  // Responses aren't needed; BUSY is authoritative. Drain UART without blocking.
  for(int i=0;i<32&&Serial2.available();++i)Serial2.read();
  if(uint32_t(now-lastDfCommand)<100)return;
  if(stopPending){sendDf(0x16,0);stopPending=false;playPending=false;}
  else if(volumePending){sendDf(0x06,cfg.volume);volumePending=false;}
  else if(playPending){sendDf(0x12,1);playPending=false;}
}

struct Button {
  uint8_t pin;bool raw=true,stable=true;uint32_t changed=0,pressed=0,repeated=0;
  bool event(uint32_t now,bool repeat) {
    bool value=digitalRead(pin);
    if(value!=raw){raw=value;changed=now;}
    if(stable!=raw&&uint32_t(now-changed)>=30) {
      stable=raw;
      if(!stable){pressed=repeated=now;return true;}
    }
    if(repeat&&!stable&&uint32_t(now-pressed)>=600&&uint32_t(now-repeated)>=150) {
      repeated=now;return true;
    }
    return false;
  }
};
Button up{UP},down{DOWN},selectButton{SELECT},silenceButton{SILENCE};
Button pauseButton{PAUSE_BTN},modeButton{MODE_BTN},testVoiceButton{TEST_VOICE_BTN};

void silenceAlarm(uint32_t now) {
  alert.silence(now);stopPending=true;playPending=false;
  digitalWrite(BUZZER,LOW);wasMeasuring=false;
}
void togglePause(uint32_t now,bool pauseNow) {
  alert.setPaused(pauseNow,now);
  if(pauseNow){digitalWrite(BUZZER,LOW);if(alert.stopVoice){stopPending=true;alert.stopVoice=false;}}
}
void triggerTestVoice(uint32_t now) {
  digitalWrite(BUZZER,LOW);
  alert.triggerTestVoice(now);
  volumePending=true;playPending=true;
}
void changeField(int delta) {
  Settings s=cfg;
  switch(editField) {
    case 0:s.orange=constrain(s.orange+delta,40,s.red-5);s.preset=3;break;
    case 1:s.red=constrain(s.red+delta,s.orange+5,100);s.preset=3;break;
    case 2:s.volume=constrain(s.volume+delta,0,30);break;
    case 3:preset(s,(s.preset+delta+4)%4);break;
    case 4:s.cal=constrain(s.cal+delta*0.5f,-40.0f,80.0f);break;
    default:return;
  }
  applySettings(s);
}
void buttons(uint32_t now) {
  if(silenceButton.event(now,false))silenceAlarm(now);
  if(pauseButton.event(now,false))togglePause(now,!alert.paused());
  if(modeButton.event(now,false)) {
    Settings s=cfg;
    preset(s,(cfg.preset>=3)?0:(cfg.preset+1)%3);
    applySettings(s);
    editField=-1;
  }
  if(testVoiceButton.event(now,false))triggerTestVoice(now);
  if(selectButton.event(now,false)){editField=editField==4?-1:editField+1;menuActivity=now;}
  bool plus=up.event(now,true),minus=down.event(now,true);
  if(plus||minus) {
    if(editField>=0){changeField(plus?1:-1);menuActivity=now;}
    else {
      // Outside the menu, UP/DOWN act as direct Volume +/- controls.
      Settings s=cfg;
      s.volume=constrain(s.volume+(plus?1:-1),0,30);
      applySettings(s);
    }
  }
  if(editField>=0&&uint32_t(now-menuActivity)>=10000)editField=-1;
}

String statusJson() {
  String json;json.reserve(460);
  json="{\"db\":";json+=dbValid?String(db,1):String("null");
  json+=",\"level\":\"";json+=LEVELS[int(level)];
  json+="\",\"state\":\"";json+=STATES[int(alert.state)];
  json+="\",\"preset\":\"";json+=PRESETS[cfg.preset];
  json+="\",\"presetIndex\":";json+=cfg.preset;
  json+=",\"orange\":";json+=cfg.orange;json+=",\"red\":";json+=cfg.red;
  json+=",\"volume\":";json+=cfg.volume;json+=",\"cal\":";json+=String(cfg.cal,1);
  json+=",\"vpp\":";json+=lastVpp;
  json+=",\"measuring\":";json+=alert.measuring()?"true":"false";
  json+=",\"paused\":";json+=alert.paused()?"true":"false";
  json+=",\"voiceFault\":";json+=alert.voiceFault?"true":"false";
  json+=",\"saved\":";json+=(!settingsDirty&&nvsOK)?"true":"false";
  json+="}";return json;
}
bool numberArg(const char *key,float &value) {
  String input=server.arg(key);char *end=nullptr;
  if(!input.length())return false;
  value=strtof(input.c_str(),&end);
  return end!=input.c_str()&&*end=='\0'&&isfinite(value);
}
void sendCors() {
  server.sendHeader("Access-Control-Allow-Origin","*");
  server.sendHeader("Cache-Control","no-store");
}
void badRequest(const char *message) {
  sendCors();
  server.send(400,"application/json",String("{\"error\":\"")+message+"\"}");
}
void setHandler() {
  Settings next=cfg;bool changed=false;
  for(int i=0;i<server.args();++i) {
    String key=server.argName(i);float value;
    if(key!="orange"&&key!="red"&&key!="volume"&&key!="preset"&&key!="cal"&&
       key!="silence"&&key!="paused"&&key!="testVoice") {
      badRequest("Unknown field");return;
    }
    for(int j=0;j<i;++j)if(server.argName(j)==key){badRequest("Duplicate field");return;}
    if(!numberArg(key.c_str(),value)){badRequest("Use finite numeric values");return;}
    if(key!="cal"&&floorf(value)!=value){badRequest("Use whole numbers except calibration");return;}
    if(key=="preset") {
      if(value<0||value>3){badRequest("Preset must be 0 to 3");return;}
      preset(next,int(value));changed=true;
    }
  }
  // Apply explicit fields after preset, independent of form field order.
  for(const char *key:{"orange","red","volume","cal"}) {
    if(!server.hasArg(key))continue;
    float v;numberArg(key,v);
    if(v < -1000 || v > 1000){badRequest("Value outside allowed range");return;}
    if(String(key)=="orange"){next.orange=int(v);next.preset=3;}
    if(String(key)=="red"){next.red=int(v);next.preset=3;}
    if(String(key)=="volume")next.volume=int(v);
    if(String(key)=="cal")next.cal=v;
    changed=true;
  }
  if(!validSettings(next)){badRequest("Limits 40-100, red at least orange+5; volume 0-30; cal -40 to 80");return;}
  bool hasAction=server.hasArg("silence")||server.hasArg("paused")||server.hasArg("testVoice");
  if(!changed&&!hasAction){badRequest("No settings supplied");return;}
  if(server.hasArg("silence")&&server.arg("silence")!="1"){badRequest("Silence must be 1");return;}
  if(server.hasArg("testVoice")&&server.arg("testVoice")!="1"){badRequest("testVoice must be 1");return;}
  if(server.hasArg("paused")&&server.arg("paused")!="0"&&server.arg("paused")!="1"){badRequest("paused must be 0 or 1");return;}
  if(changed)applySettings(next);
  if(server.hasArg("paused"))togglePause(millis(),server.arg("paused")=="1");
  if(server.hasArg("silence"))silenceAlarm(millis());
  if(server.hasArg("testVoice"))triggerTestVoice(millis());
  sendCors();
  server.send(200,"application/json",statusJson());
}
void setupWeb() {
  WiFi.mode(WIFI_AP);apOK=WiFi.softAP("NoiseMonitor","quiet1234");
  server.on("/",HTTP_GET,[]{server.send_P(200,"text/html; charset=utf-8",WEB_PAGE);});
  server.on("/status",HTTP_GET,[]{sendCors();server.send(200,"application/json",statusJson());});
  server.on("/set",HTTP_POST,setHandler);
  server.onNotFound([]{sendCors();server.send(404,"application/json","{\"error\":\"Not found\"}");});
  server.begin();
}

void draw(uint32_t now) {
  if(!oledOK||uint32_t(now-lastDisplay)<250)return;lastDisplay=now;
  display.clearDisplay();display.setTextColor(SSD1306_WHITE);display.setTextSize(1);display.setCursor(0,0);
  if(editField>=0) {
    const char *names[]={"Moderate limit","Loud limit","Voice volume","Mode preset","Calibrate offset"};
    display.println(names[editField]);display.setTextSize(editField==3?1:2);display.setCursor(0,18);
    if(editField==0)display.print(cfg.orange);
    if(editField==1)display.print(cfg.red);
    if(editField==2)display.print(cfg.volume);
    if(editField==3)display.print(PRESETS[cfg.preset]);
    if(editField==4)display.print(cfg.cal,1);
    display.setTextSize(1);display.setCursor(0,42);display.println("UP/DOWN: change");display.println("MENU: next / exit");
  } else {
    if(alert.paused()) display.printf("PAUSED   [%s]\n",PRESETS[cfg.preset]);
    else display.printf("%-8s [%s]\n",LEVELS[int(level)],PRESETS[cfg.preset]);
    display.setTextSize(3);
    // Standard GFX font has no approximately glyph; '~' denotes the estimate.
    display.print('~');if(dbValid)display.print(db,0);else display.print("--");
    display.setTextSize(1);display.print(" dB");display.setCursor(0,34);
    display.printf("Mod:%d Loud:%d V:%d\n",cfg.orange,cfg.red,cfg.volume);
    display.println(STATES[int(alert.state)]);
    if(alert.voiceFault)display.print("CHECK VOICE / SD");
    else if(!nvsOK)display.print("NVS ERROR");
    else if(settingsDirty)display.print("Saving...");
    else if(!apOK)display.print("Wi-Fi AP ERROR");
    else display.print("MENU/MODE/PAUSE/TEST");
  }
  display.display();
}
void outputs(uint32_t now) {
  bool settled=alert.state!=AlertState::SETTLE;
  if(alert.paused()) {
    // Slow green heartbeat while paused so classroom staff know power is on.
    digitalWrite(GREEN_LED,(now%2000)<200);
    digitalWrite(ORANGE_LED,LOW);
    digitalWrite(RED_LED,LOW);
    digitalWrite(BUZZER,LOW);
    return;
  }
  digitalWrite(GREEN_LED,settled&&level==Level::GREEN);
  digitalWrite(ORANGE_LED,settled&&level==Level::ORANGE);
  digitalWrite(RED_LED,settled&&level==Level::RED&&((now/200)%2==0));
  digitalWrite(BUZZER,alert.buzzing());
}
void setup() {
  Serial.begin(115200);
  for(uint8_t pin:{GREEN_LED,ORANGE_LED,RED_LED,BUZZER}){pinMode(pin,OUTPUT);digitalWrite(pin,LOW);}
  for(uint8_t pin:{UP,DOWN,SELECT,SILENCE,PAUSE_BTN,MODE_BTN,DF_BUSY})pinMode(pin,INPUT_PULLUP);
  pinMode(TEST_VOICE_BTN,INPUT); // GPIO35 is input-only; uses external 10k pull-up (R6).
  analogReadResolution(12);analogSetPinAttenuation(MIC,ADC_11db);
  loadSettings();
  Wire.begin(SDA_PIN,SCL_PIN);Wire.setClock(400000);Wire.setTimeOut(20);
  oledOK=display.begin(SSD1306_SWITCHCAPVCC,0x3c);
  Serial2.begin(9600,SERIAL_8N1,DF_RX,DF_TX);
  // Only initialise the helper here. Runtime commands use the non-waiting queue above.
  dfPlayer.begin(Serial2,false,false);
  setupWeb();alert.enter(AlertState::SETTLE,millis());
  Serial.println("NoiseMonitor: connect Wi-Fi quiet1234, open http://192.168.4.1/");
}
void loop() {
  uint32_t now=millis();
  buttons(now);
  bool fresh=measure(now);
  alert.tick(now,level,fresh,digitalRead(DF_BUSY)==LOW);
  // Re-send volume before every warning: the boot-time volume frame can arrive before the
  // DFPlayer has finished its ~1-2 s power-up and be silently dropped (module then plays at its default).
  if(alert.playVoice){volumePending=true;playPending=true;}
  if(alert.stopVoice){stopPending=true;alert.stopVoice=false;}
  outputs(now);servicePlayer(now);
  server.handleClient();saveSettings(millis());draw(millis());
  if(uint32_t(now-lastSerial)>=1000) {
    lastSerial=now;Serial.println(statusJson());
  }
}
