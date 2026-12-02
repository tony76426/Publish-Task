/* APK-local presentation and explicit user-driven setup; no new API endpoints. */
(function(){
'use strict';
const $=id=>document.getElementById(id), bridge=window.VeraAndroid;
if(!bridge||!/\/(app|app\/v3)$/.test(location.pathname)||!$('home')||document.body.classList.contains('vera-apk-skin'))return;
document.body.classList.add('vera-apk-skin');
const home=$('home'),hero=$('hero'),overview=home.querySelector('.overview');
const icons={home:'<path d="M7 3H4a1 1 0 0 0-1 1 17 17 0 0 0 17 17 1 1 0 0 0 1-1v-3l-5-2-2 2a13 13 0 0 1-7-7l2-2z"/>',tasks:'<rect x="3" y="7" width="18" height="14" rx="3"/><path d="M8 7V4h8v3M3 13h18M10 13v2h4v-2"/>',history:'<circle cx="12" cy="12" r="9"/><path d="M12 7v5l4 2"/>',cloud:'<path d="M6 18a5 5 0 0 1-1-10 7 7 0 0 1 13-1 5.5 5.5 0 0 1 0 11z"/>',settings:'<circle cx="12" cy="12" r="3"/><path d="m10 3-1 3-3 1-3-1-1 4 3 2-1 3-1 2 3 3 3-1 2 2 3-2 3 1 3-3-1-3 2-2-1-4-3 1-2-2-1-3z"/>',bell:'<path d="M18 8a6 6 0 0 0-12 0c0 6-3 7-3 9h18c0-2-3-3-3-9M10 21h4"/>',plus:'<circle cx="12" cy="12" r="9"/><path d="M12 8v8m-4-4h8"/>'};
const svg=k=>'<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">'+icons[k]+'</svg>';
function goto(page,target){document.querySelector('.nav [data-page="'+page+'"]')?.click();if(target){const el=$(target);el?.closest('details')?.setAttribute('open','');el?.scrollIntoView({block:'center',behavior:'smooth'});}else window.scrollTo(0,0);}
function button(label,key,fn,cls='secondary'){const b=document.createElement('button');b.type='button';b.className=cls;if(key)b.insertAdjacentHTML('afterbegin',svg(key));b.append(document.createTextNode(label));b.addEventListener('click',fn);return b;}
function read(fn){try{return JSON.parse(bridge[fn]()||'{}')}catch(_){return {}}}
const version=()=>{try{return bridge.apkVersionName()+' ('+bridge.apkVersion()+')'}catch(_){return '版本尚未確認'}};
function setVersion(){const label=overview?.querySelector('.muted');if(label&&label.textContent!=='NEXUS '+version())label.textContent='NEXUS '+version();const cloud=$('cloudApkVersion');if(cloud&&cloud.textContent!==version())cloud.textContent=version();}
const labels={home:'通話',tasks:'工作室',history:'通話紀錄',cloud:'雲端',settings:'設定'};
document.querySelectorAll('.nav button[data-page]').forEach(b=>{const k=b.dataset.page;if(!labels[k])return;b.replaceChildren();b.insertAdjacentHTML('afterbegin',svg(k));const t=document.createElement('span');t.textContent=labels[k];b.append(t);b.setAttribute('aria-label',labels[k]);});
setVersion();if($('cloudApkVersion'))new MutationObserver(setVersion).observe($('cloudApkVersion'),{childList:true,characterData:true,subtree:true});
try{const uri=bridge.apkPortrait();if(uri.startsWith('data:image/webp;base64,')){const img=hero?.querySelector('.orb img');if(img)img.src=uri;const preview=document.querySelector('.incomingPortrait');if(preview)preview.style.backgroundImage='url("'+uri+'")';}}catch(_){}
if(hero){
const daily=document.createElement('div');daily.className='skin-daily-card';
const title=document.createElement('strong');title.textContent='每日主動紀錄與提醒';
const info=document.createElement('p');info.setAttribute('aria-live','polite');
const actions=document.createElement('div');actions.className='skin-card-actions';
actions.append(button('提醒設定','bell',()=>goto('settings','dailyTime')),button('來電紀錄','history',()=>goto('history','nativeCallLog')));
daily.append(title,info,actions);hero.insertAdjacentElement('afterend',daily);
const heading=document.createElement('div');heading.className='skin-shortcuts-title';heading.textContent='快速操作';
const shortcuts=document.createElement('div');shortcuts.className='skin-shortcuts';
shortcuts.append(button('討論工作','home',()=>goto('tasks')),button('新增待辦','plus',()=>{goto('tasks');$('newTask')?.click()}),button('通話摘要','history',()=>goto('history')),button('排程提醒','bell',()=>goto('settings','dailyTime')));
daily.insertAdjacentElement('afterend',heading);heading.insertAdjacentElement('afterend',shortcuts);
const task=$('topic')?.closest('.card'),transcript=$('transcript')?.closest('.card');if(task)shortcuts.insertAdjacentElement('afterend',task);if(transcript&&task)task.insertAdjacentElement('afterend',transcript);
function update(){const r=read('reminderStatus');info.textContent=typeof r.enabled!=='boolean'?'提醒狀態尚未確認':r.enabled?('已啟用 · '+String(r.hour).padStart(2,'0')+':'+String(r.minute).padStart(2,'0')+(r.next?' · 下次 '+new Date(r.next).toLocaleString('zh-TW'):'')):'每日提醒未啟用，可前往設定';}
update();document.addEventListener('visibilitychange',()=>{if(!document.hidden)update()});setInterval(()=>{if(!document.hidden)update()},5000);
}
const settings=$('settings');if(!settings)return;
const panel=document.createElement('div');panel.className='card skin-setup';
const title=document.createElement('h2');title.textContent='一鍵完成基本設定';
const intro=document.createElement('p');intro.textContent='驗證後端、保存登入、開啟自動重連、依目前時間設定每日提醒、通知／準時提醒／鎖屏授權、推播註冊與 ChatGPT 安排本機來電。Android 權限及伺服器授權仍須本人確認，不會安排測試來電。';
const status=document.createElement('p');status.className='skin-setup-status';status.setAttribute('role','status');
const feedback=document.createElement('p');feedback.setAttribute('role','status');
let busy=false,consented=false;
function state(){const r=read('reminderStatus'),c=read('cloudDevice'),verified=$('connectionPill')?.classList.contains('ok');return {r,c,verified,registered:c.enabled&&$('cloudDevice')?.textContent==='此手機已註冊',autoAllowed:$('v3AutoStatus')?.textContent==='本機已授權'};}
function refresh(){const {r,c,verified,registered,autoAllowed}=state();status.textContent=['連線 '+(verified?'已驗證':'待驗證'),'通知 '+(r.notifications?'已允許':'待授權'),'準時 '+(r.exact?'已允許':'待授權'),'鎖屏 '+(r.fullAllowed&&r.fullscreen?'已設定':'待確認'),'每日 '+(r.enabled?'已啟用':'未啟用'),'推播 '+(registered?'已註冊':c.enabled?'待伺服器確認':'未註冊'),'ChatGPT 來電 '+(autoAllowed?'本機已授權':'待確認')].join(' · ');}
const wait=(test,ms=9000)=>new Promise(resolve=>{const t=Date.now();const check=()=>{if(test())resolve(true);else if(Date.now()-t>=ms)resolve(false);else setTimeout(check,300);};check();});
async function run(){if(busy)return;busy=true;start.disabled=true;try{
let {r,c,verified}=state();
if(!verified){if(!$('token')?.value){goto('settings','token');feedback.textContent='請輸入 VERA 連線憑證並驗證，成功後返回繼續。';return;}$('test')?.click();if(!await wait(()=>state().verified,12000)){goto('settings','testStatus');feedback.textContent='連線尚未驗證，請檢查原本的驗證結果。';return;}goto('settings','veraSetupStart');}
if(!bridge.loadVerifiedLogin?.()){feedback.textContent='登入未安全保存，請重新驗證後繼續。';return;}
r=read('reminderStatus');
if(!r.notifications){bridge.requestNotifications();feedback.textContent='請允許 Android 通知，返回後按繼續設定。';return;}
if(!r.exact){bridge.requestExactAlarm();feedback.textContent='請允許準時提醒，返回後按繼續設定。';return;}
if(!r.fullAllowed){bridge.requestFullscreen();feedback.textContent='請允許全螢幕通知，返回後按繼續設定。';return;}
if(!r.fullscreen){const full=$('fullEnabled');if(full){full.checked=true;$('saveCallRules')?.click();}if(!read('reminderStatus').fullscreen){feedback.textContent='鎖屏設定尚未成功，請確認來電規則。';return;}}
if($('autoReconnect')&&!$('autoReconnect').checked){$('autoReconnect').checked=true;$('saveMemory')?.click();}
r=read('reminderStatus');
if(!r.enabled){const time=$('dailyTime')?.value;if(!time||!confirm('啟用每日工作彙報 '+time+'？')){feedback.textContent='尚未啟用每日提醒；你可以稍後設定。';return;}$('enableDaily')?.click();if(!read('reminderStatus').enabled){feedback.textContent='本機提醒未成功排程，請檢查設定。';return;}}
c=read('cloudDevice');if(!c.configured){feedback.textContent='此 APK 尚未載入 Firebase，無法註冊推播。';return;}
goto('cloud');
if(!await wait(()=>$('cloudEnable')&&!$('cloudEnable').disabled,12000)){goto('settings','veraSetupStart');feedback.textContent='雲端註冊尚不可用：請確認網路、Firebase 設定、登入與通知權限。';return;}
if(!state().registered){$('cloudEnable').click();feedback.textContent='正在等待 Firebase 裝置與後端註冊確認…';let lastPoll=0;await wait(()=>{if(state().registered)return true;if(Date.now()-lastPoll>=4000){lastPoll=Date.now();window.veraRefreshCloud?.();}return false;},55000);}
goto('settings','veraSetupStart');
if(!state().registered){feedback.textContent='Firebase 註冊尚未獲後端確認；請到雲端頁重新整理或稍後按繼續設定。';return;}
const auto=$('v3AutoEnable'),autoStatus=$('v3AutoStatus'),autoSave=$('v3AutoSave');
if(!auto||!autoStatus||!autoSave||!$('v3AutoRefresh')){feedback.textContent='推播已註冊；目前後端頁面未提供 ChatGPT 自動聯繫授權，請人工確認。';return;}
autoStatus.textContent='重新查詢中…';$('v3AutoRefresh').click();
if(!await wait(()=>['本機已授權','另一裝置已授權','未開啟自動聯繫'].includes(autoStatus.textContent),12000)){feedback.textContent='推播已註冊；ChatGPT 自動聯繫狀態未能確認。';return;}
if(!state().autoAllowed){if(autoStatus.textContent==='另一裝置已授權'&&!confirm('目前另一部裝置已授權，是否改為本機？')){feedback.textContent='保留原裝置的 ChatGPT 聯繫授權。';return;}
auto.checked=true;autoSave.click();await wait(()=>state().autoAllowed,12000);}
feedback.textContent=state().autoAllowed?'基本設定已完成；實際來電仍需測試。':'推播已註冊；ChatGPT 安排來電尚未授權，可於下方設定。';
}catch(_){feedback.textContent='設定尚未完成，請返回原設定頁確認。';}finally{busy=false;start.disabled=false;refresh();}}
const start=button('一鍵設定／繼續設定','settings',()=>{if(!consented){if(!confirm('開始整合設定？會使用既有連線、啟用提醒與推播；不會清除資料。'))return;consented=true;}void run();},'skin-setup-start');start.id='veraSetupStart';
panel.append(title,intro,start,status,feedback);settings.prepend(panel);refresh();
window.veraSetupRefresh=()=>{if(!busy)refresh();if(!$('cloud')?.hidden)window.veraRefreshCloud?.();};
document.addEventListener('visibilitychange',()=>{if(!document.hidden)window.veraSetupRefresh()});window.addEventListener('online',()=>window.veraSetupRefresh());setInterval(()=>{if(!busy&&!document.hidden&&!settings.hidden)refresh()},5000);
})();