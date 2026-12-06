#pragma once
#include <pgmspace.h>
const char WEB_PAGE[] PROGMEM = R"HTML(<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Classroom Noise Monitor</title><style>
:root{color-scheme:dark}body{font:1.25rem system-ui;max-width:38rem;margin:auto;padding:1rem;background:#101820;color:#fff}
h1{font-size:1.65rem}#reading{font-size:3rem;font-weight:bold}button,input,select{font:inherit}
button,select,input[type=number]{padding:.7rem;border:2px solid #ccc;border-radius:.4rem;background:#183c52;color:white}
button{min-height:3rem;cursor:pointer}input[type=range]{width:100%;height:3rem;accent-color:#70e4ff}
label{display:block;margin-top:1rem}output{font-weight:bold}fieldset{margin:1rem 0;padding:1rem}#message{min-height:2em}
:focus-visible{outline:4px solid #ffdf70}small{display:block} .row{display:flex;gap:.5rem;flex-wrap:wrap}
</style><h1>Classroom Noise Monitor</h1><div id="reading">Waiting…</div><p id="level"></p><p id="state"></p>
<small>Estimated sound level. Readings pause during the voice and buzzer.</small>
<fieldset><legend>Quick Controls</legend><div class="row">
<button id="silence">Silence / Reset</button>
<button id="pauseBtn">Pause Monitoring</button>
<button id="testVoice">Test "Yohoo, Quiet!"</button>
</div></fieldset>
<form id="settings"><fieldset><legend>Adjust noise limits</legend>
<label for="orange">Moderate limit: <output id="orangeValue">60</output> dB</label>
<input id="orange" name="orange" type="range" min="40" max="95" step="1" value="60">
<label for="red">Loud limit: <output id="redValue">75</output> dB</label>
<input id="red" name="red" type="range" min="45" max="100" step="1" value="75">
<small>The loud limit must be at least 5 dB above the moderate limit.</small>
<label for="volume">Voice volume: <output id="volumeValue">22</output></label>
<input id="volume" name="volume" type="range" min="0" max="30" value="22">
<label for="cal">Calibration offset (dB)</label><input id="cal" name="cal" type="number" min="-40" max="80" step="0.5" value="10">
<p><button type="submit">Save settings</button></p></fieldset></form>
<fieldset><legend>Presets</legend><div class="row"><button data-preset="0">Lecture 55/70</button>
<button data-preset="1">Group work 65/80</button><button data-preset="2">Exam 45/60</button>
<button data-preset="3">Custom</button></div><p id="preset"></p></fieldset>
<p id="message" role="status" aria-live="polite"></p>
<script>
const $=id=>document.getElementById(id);let dirty=false,saving=false,isPaused=false;
for(const id of ['orange','red','volume','cal'])$(id).addEventListener('input',()=>{
 dirty=true;for(const key of ['orange','red','volume'])$(key+'Value').value=$(key).value;
});
async function refresh(){try{const r=await fetch('/status',{cache:'no-store'});if(!r.ok)throw Error();const s=await r.json();
 $('reading').textContent=s.db===null?'Settling…':'≈ '+s.db.toFixed(1)+' dB';
 $('level').textContent=s.paused?'PAUSED ('+s.level+')':s.level;
 $('state').textContent=s.state+(s.measuring?'':' · reading paused');
 isPaused=!!s.paused;$('pauseBtn').textContent=isPaused?'Resume Monitoring':'Pause Monitoring';
 if(!dirty&&!saving){for(const k of ['orange','red','volume','cal'])$(k).value=s[k];
 for(const k of ['orange','red','volume'])$(k+'Value').value=s[k];}
 $('preset').textContent='Mode: '+s.preset;
 if(s.saved&&$('message').textContent==='Applied. Saving on device…')$('message').textContent='Saved on device.';
 if(s.voiceFault)$('message').textContent='Voice playback not detected. Check the SD card and BUSY wiring.';
 }catch(e){$('state').textContent='Disconnected. Connect to NoiseMonitor Wi-Fi.';}}
async function send(data){saving=true;try{const r=await fetch('/set',{method:'POST',body:new URLSearchParams(data)});
 const s=await r.json();if(!r.ok)throw Error(s.error||'Save failed');dirty=false;$('message').textContent=s.saved?'Saved on device.':'Applied. Saving on device…';
 }catch(e){$('message').textContent=e.message;}finally{saving=false;await refresh();}}
$('settings').addEventListener('submit',e=>{e.preventDefault();send(Object.fromEntries(new FormData(e.target)));});
document.querySelectorAll('[data-preset]').forEach(b=>b.addEventListener('click',()=>send({preset:b.dataset.preset})));
$('silence').addEventListener('click',()=>send({silence:'1'}));
$('pauseBtn').addEventListener('click',()=>send({paused:isPaused?'0':'1'}));
$('testVoice').addEventListener('click',()=>send({testVoice:'1'}));
refresh();setInterval(refresh,1000);
</script></html>)HTML";
