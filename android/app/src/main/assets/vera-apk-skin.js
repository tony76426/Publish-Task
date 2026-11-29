/* VERA APK-only visual composition.
 * No fetch, API mutation, backend setting, credentials, event-handler replacement,
 * or new server routes. Shortcuts forward real user clicks to existing controls.
 */
(function(){
 'use strict';
 if (!/\/(app|app\/v3)$/.test(location.pathname)) return;
 if (document.body?.classList.contains('vera-apk-skin')) return;
 const begin = () => {
  if (!document.body || !document.getElementById('home')) return;
  document.body.classList.add('vera-apk-skin');
  const home = document.getElementById('home');
  const overview = home.querySelector('.overview');
  if (!overview) return;
  const reminder = document.createElement('div');
  reminder.className = 'skin-home-reminder';
  const glyph=document.createElement('div');
  glyph.className='skin-wave';glyph.setAttribute('aria-hidden','true');glyph.textContent='◉';
  const copy=document.createElement('div');
  const kicker=document.createElement('div');kicker.className='skin-label';kicker.textContent='今日提醒';
  const title=document.createElement('strong');title.textContent='主動事務提醒';
  const note=document.createElement('p');note.textContent='VERA 會依照你的設定通知重要工作與行程';
  copy.append(kicker,title,note);reminder.append(glyph,copy);
  overview.insertAdjacentElement('afterend',reminder);

  const daily=document.createElement('div');daily.className='skin-daily-card';
  const dailyTitle=document.createElement('strong');dailyTitle.textContent='▦  每日主動紀錄';
  const dailyDesc=document.createElement('p');dailyDesc.textContent='定時提醒與工作彙報依照手機既有設定運作';
  const dailyRow=document.createElement('div');dailyRow.className='skin-daily-row';
  const when=document.createElement('b');
  const state=document.createElement('span');
  dailyRow.append(when,state);daily.append(dailyTitle,dailyDesc,dailyRow);
  reminder.insertAdjacentElement('afterend',daily);
  const readState=()=>{
   try{
    const val=window.VeraAndroid?.reminderStatus?.();
    if(!val){when.textContent='尚未確認';state.textContent='請到設定查看';return;}
    const s=JSON.parse(val);when.textContent=s.enabled?
      String(s.hour).padStart(2,'0')+':'+String(s.minute).padStart(2,'0'):'未啟用';
    state.textContent=s.enabled?'每日提醒・手機排程':'可在設定中啟用提醒';
   }catch(_){when.textContent='尚未確認';state.textContent='檢查提醒設定';}
  };
  readState();
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)readState()});

  const heading=document.createElement('div');heading.className='skin-shortcuts-title';heading.textContent='快速操作';
  const actions=document.createElement('div');actions.className='skin-shortcuts';
  function shortcut(label,mark,page,target) {
   const b=document.createElement('button');b.type='button';
   const icon=document.createElement('span');icon.textContent=mark;icon.setAttribute('aria-hidden','true');
   b.append(icon,document.createTextNode(label));
   b.addEventListener('click',()=>{
    const tab=document.querySelector('.nav [data-page="'+page+'"]');
    tab?.click();
    if(target) {const original=document.getElementById(target);original?.click();}
   });
   actions.append(b);
  }
  shortcut('討論工作','☏','tasks',null);
  shortcut('新增待辦','⊞','tasks','newTask');
  shortcut('通話摘要','▤','history',null);
  shortcut('排程提醒','♧','settings',null);
  daily.insertAdjacentElement('afterend',heading);
  heading.insertAdjacentElement('afterend',actions);
 };
 if (document.readyState==='loading') document.addEventListener('DOMContentLoaded',begin,{once:true});
 else begin();
})();
