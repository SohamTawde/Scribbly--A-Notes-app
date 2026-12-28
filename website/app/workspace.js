'use strict';

const $ = id => document.getElementById(id);
const all = selector => [...document.querySelectorAll(selector)];
const icons = {
  bell:'M5 10a7 7 0 0 1 14 0v3l2 4H3l2-4zM10 20q2 2 4 0',
  tick:'M5 12l5 5L20 6',warning:'M12 3 2 21h20ZM12 10v4m0 3v.1',
  minimise:'M5 12h14',maximise:'M5 5h14v14H5z',windows:'M5 9h10v10H5zM9 9V5h10v10h-4',
  plus:'M12 4v16M4 12h16', x:'M6 6l12 12M6 18 18 6',
  drive:'M3 14l3-10h12l3 10v6H3zM3 14h18M7 17h1m3 0h1',
  gear:'M10 3h4l.6 2.1 2 .9 2.1-.9 2.1 3.5-1.8 1.7v3.4l1.8 1.7-2.1 3.5-2.1-.9-2 .9L14 21h-4l-.6-2.1-2-.9-2.1.9-2.1-3.5L5 13.7v-3.4L3.2 8.6l2.1-3.5 2.1.9 2-.9zM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 0 1 7 0',
  menu:'M3 6h18M3 12h18M3 18h18', search:'M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0m-2 5 6 6',
  notes:'M4 5q0-2 2-2h12q2 0 2 2v10l-6 6H6q-2 0-2-2zM14 21v-6h6M8 8h8m-8 4h4',
  pin:'M14 3l7 7-3 1-4 4v4l-9-9h4l4-4zM9.5 14.5 3 21',
  archive:'M3 4h18v5H3zM5 9v11h14V9m-9 4h4',restore:'M3 10a9 9 0 1 1 2 8M3 4v6h6',
  trash:'M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15m-8 4v7m4-7v7',
  check:'M20 11v7q0 3-3 3H6q-3 0-3-3V7q0-3 3-3h8M8 11l4 4L21 4',
  tag:'M3 3h9l10 10-9 9L3 12zM8 8h.1',
  sort:'M7 3v18m-4-4 4 4 4-4m1-12h9m-9 5h6m-6 5h3',
  grid:'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  list:'M3 5h1m4 0h13M3 12h1m4 0h13M3 19h1m4 0h13',
  pen:'M4 15 16 3q1-1 2 0l3 3q1 1 0 2L9 20l-6 1Zm10-10 5 5M4 15l5 5',
  brush:'M10 14Q18 2 21 3q1 2-9 13m-2-2c-7-3-4 5-8 6 7 3 13-2 8-6Z',
  image:'M3 5q0-2 2-2h14q2 0 2 2v14q0 2-2 2H5q-2 0-2-2zM3 17l5-5 4 4 4-6 5 6M10 8a2 2 0 1 1-4 0 2 2 0 0 1 4 0',
  mic:'M9 5a3 3 0 0 1 6 0v7a3 3 0 0 1-6 0zM5 11a7 7 0 0 0 14 0m-7 7v4m-3 0h6',
  moon:'M21 14a9 9 0 1 1-11-11 9 9 0 0 0 11 11Z',
  sun:'M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12 1 1M5 19l1-1M18 6l1-1'
};
function icon(name) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg','svg');
  svg.setAttribute('viewBox','0 0 24 24');
  svg.setAttribute('aria-hidden','true');
  const path = document.createElementNS(svg.namespaceURI,'path');
  path.setAttribute('d',icons[name]);
  svg.append(path);
  return svg;
}
function node(tag,cls='',text='') {
  const element = document.createElement(tag);
  element.className = cls;
  element.textContent = text;
  return element;
}
function action(label, symbol, fn) {
  const button = node('button','icon');
  button.title = label;
  button.setAttribute('aria-label',label);
  button.append(icon(symbol));
  button.onclick = fn;
  return button;
}
all('[data-icon]').forEach(el => el.replaceWith(icon(el.dataset.icon)));
const types = {text:'Text note',list:'Checklist',sketch:'Sketch',image:'Image',audio:'Audio'};
const colors = ['lemon','lilac','pink','mint','peach','blue'];
const sections = {
  notes:'My notes',pin:'Pinned',check:'Checklists',archive:'Archive',trash:'Trash'
};
let db, notes = [], section = 'notes', filterTag = '', ascending = false;
// One live region for transient feedback. Actionable notices wait while focused.
function toast(title, {detail='',symbol='tick',tone='success',label,run,key,host=document.body}={}) {
  if(title!=='Note saved') littleReaction(title);
  const stack=$('notifications');
  if(stack.parentElement!==host) {
    for(const old of [...stack.children]) old.dismiss();
    host.append(stack);
  }
  // Repeat confirmations replace one another. Keep each Undo action separate.
  if(!run) {
    const previous=[...stack.children].find(el=>el.message===title && el.detail===detail);
    previous?.dismiss();
  }
  const item=node('div','notice '+tone);
  if(!run) {
    item.message=title;
    item.detail=detail;
  }
  const badge=node('span','notice-icon');
  badge.append(icon(symbol));
  const copy=node('div','notice-copy');
  copy.append(node('strong','',title));
  if(detail) copy.append(node('span','',detail));
  const duration=run?9500:4200;
  let timer,remaining=duration,started;
  function dismiss() {
    clearTimeout(timer);
    item.remove();
  }
  function pause() {
    if(!timer) return;
    remaining-=performance.now()-started;
    clearTimeout(timer);
    timer=null;
    item.classList.add('paused');
  }
  function resume() {
    if(timer || item.matches(':hover,:focus-within') || document.hidden) return;
    started=performance.now();
    timer=setTimeout(dismiss,remaining);
    item.classList.remove('paused');
  }
  item.dismiss=dismiss;
  item.pauseTimer=pause;
  item.resumeTimer=resume;
  item.dataset.key=key||'';
  item.style.setProperty('--duration',duration+'ms');
  item.append(badge,copy);
  if(run) {
    const button=node('button','notice-action',label);
    button.onclick=async()=>{
      dismiss();
      try { await run(); } catch(error) { reportError(error); }
    };
    item.append(button);
  }
  item.append(action('Dismiss notification','x',dismiss));
  item.onpointerenter=pause;
  item.onpointerleave=resume;
  item.onfocusin=pause;
  item.onfocusout=()=>queueMicrotask(resume);
  stack.append(item);
  if(stack.children.length>3) stack.firstElementChild.dismiss();
  resume();
}
document.addEventListener('visibilitychange',()=>{
  for(const item of $('notifications').children) {
    if(document.hidden) item.pauseTimer();
    else item.resumeTimer();
  }
});
function backupMessage(message,failed=false) {
  $('backup-status').textContent=message;
  toast(failed?'Backup error':'Backup', {detail:message,host:$('prefs'),
    symbol:failed?'warning':'drive',tone:failed?'error':'success'});
}
$('prefs').addEventListener('close',()=>{
  if($('notifications').parentElement===$('prefs')) {
    for(const item of [...$('notifications').children]) item.dismiss();
    document.body.append($('notifications'));
  }
});
async function moveNote(note,state) {
  await put({...note,state});
  const label={archive:'Note archived',trash:'Moved to trash',active:'Note restored'}[state];
  toast(label,{detail:note.title||types[note.type],symbol:state==='active'?'restore':state,
    tone:state==='trash'?'rose':'info',label:'Undo',run:async()=>{
      // Read the current version inside the write transaction to preserve later edits.
      let reverted=false;
      await change(store=>{
        const request=store.get(note.id);
        request.onsuccess=()=>{
          const current=request.result;
          if(current?.state!==state) return;
          store.put({...current,state:note.state,updated:Date.now()});
          reverted=true;
        };
      });
      toast(reverted?'Change undone':'Note already changed');
    }});
}

const desktop=window.go?.main?.Desktop;
function setupWindow() {
  if(!desktop || !window.runtime) return;
  const runtime=window.runtime;
  document.body.classList.add('desktop');
  $('toolbar').prepend(document.querySelector('.logo'));
  $('controls').hidden=false;
  $('minimise').onclick=()=>runtime.WindowMinimise();
  $('maximise').onclick=()=>runtime.WindowToggleMaximise();
  $('toolbar').ondblclick=e=>{
    if(!e.target.closest('button,.search,#controls')) runtime.WindowToggleMaximise();
  };
  let previous,request=0;
  async function windowState(){
    const id=++request;
    const maximised=await runtime.WindowIsMaximised();
    if(id!==request || previous===maximised) return;
    previous=maximised;
    const button=$('maximise');
    button.title=maximised?'Restore down':'Maximize';
    button.setAttribute('aria-label',button.title);
    button.replaceChildren(icon(maximised?'windows':'maximise'));
  }
  windowState();
  window.addEventListener('resize',windowState);
  async function closeWindow() {
    if($('confirm').open || busy) return;
    if($('editor').open) {
      await dismissEditor();
      if($('editor').open) return;
      await desktop.SetEditing(false);
    }
    runtime.Quit();
  }
  runtime.EventsOn('scribbly:close',closeWindow);
  $('quit').onclick=closeWindow;
}

// Store one optional timestamp on the note so it travels with local backups.
const shown=new Map();
const timeText=ms=>new Date(ms).toLocaleString(undefined,{
  month:'short',day:'numeric',hour:'numeric',minute:'2-digit'
});
function setSchedule(open,ms) {
  $('schedule').hidden=!open;
  $('alarm').setAttribute('aria-expanded',String(open));
  if(!open) { $('when').value=''; return; }
  const date=new Date(ms);
  $('when').value=new Date(ms-date.getTimezoneOffset()*60000).toISOString().slice(0,16);
}
$('alarm').onclick=()=>{
  if($('schedule').hidden) {
    setSchedule(true,Date.now()+3600000);
    $('when').focus();
    dirty=true;
  } else $('when').focus();
};
$('clear-time').onclick=()=>{setSchedule(false);dirty=true;$('alarm').focus()};
function openReminder(id) {
  const note=notes.find(n=>n.id===id && n.state==='active');
  if(!note) return;
  $('agenda').close();
  edit(note);
}
async function clearReminder(note) {
  await change(store=>{
    const request=store.get(note.id);
    request.onsuccess=()=>{
      const current=request.result;
      if(current && current.remindAt===note.remindAt) {
        delete current.remindAt;
        store.put(current);
      }
    };
  });
}
function reminders(){
  return notes.filter(n=>n.state==='active' && n.remindAt).sort((a,b)=>a.remindAt-b.remindAt);
}
function renderAgenda() {
  const list=$('upcoming');
  list.replaceChildren();
  const entries=reminders();
  if(!entries.length) list.append(node('p','no-reminders','No reminders yet'));
  for(const note of entries) {
    const row=node('div','reminder-row');
    const open=node('button');
    open.append(node('strong','',note.title||types[note.type]),node('time','',timeText(note.remindAt)));
    open.onclick=()=>openReminder(note.id);
    const done=node('button','secondary','Done');
    done.onclick=()=>clearReminder(note).catch(()=>toast('Could not clear reminder',{host:$('agenda'),tone:'error',symbol:'warning'}));
    row.append(node('i','dot '+note.color),open,done);
    list.append(row);
  }
}
$('reminders').onclick=()=>{renderAgenda();$('agenda').showModal()};
$('close-agenda').onclick=()=>$('agenda').close();
function checkReminders() {
  const due=reminders().filter(n=>n.remindAt<=Date.now());
  const badge=$('reminders').querySelector('span');
  badge.hidden=!due.length;
  badge.textContent=due.length>9?'9+':due.length;
  $('reminders').setAttribute('aria-label',due.length?'Reminders, '+due.length+' due':'Reminders');
  for(const [id,time] of shown) {
    if(!due.some(note=>note.id===id && note.remindAt===time)) {
      shown.delete(id);
      for(const item of [...$('notifications').children]) if(item.dataset.key===id) item.dismiss();
    }
  }
  if(document.hidden || document.querySelector('dialog[open]')) return;
  const fresh=due.filter(n=>shown.get(n.id)!==n.remindAt);
  if(!fresh.length) return;
  fresh.forEach(n=>shown.set(n.id,n.remindAt));
  if(fresh.length>1) {
    toast(fresh.length+' reminders due',{symbol:'bell',tone:'info',label:'View',run:()=>$('reminders').click()});
  } else {
    const note=fresh[0];
    toast('Reminder',{detail:note.title||types[note.type],symbol:'bell',tone:'info',
      key:note.id,label:'Open',run:()=>openReminder(note.id)});
  }
}
document.addEventListener('visibilitychange',checkReminders);
window.addEventListener('focus',checkReminders);
for(const dialog of all('dialog')) dialog.addEventListener('close',()=>setTimeout(checkReminders,0));
setInterval(checkReminders,10000);


function confirmAction(title,detail,button) {
  $('question').textContent = title;
  $('detail').textContent = detail;
  $('accept').textContent = button;
  $('confirm').returnValue = '';
  $('confirm').showModal();
  return new Promise(resolve => {
    $('confirm').onclose = () => resolve($('confirm').returnValue === 'ok');
  });
}

function uniqueId() {
  if (crypto.randomUUID) return crypto.randomUUID();
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 15) | 64;
  bytes[8] = (bytes[8] & 63) | 128;
  const hex = Array.from(bytes,b=>b.toString(16).padStart(2,'0')).join('');
  return [hex.slice(0,8),hex.slice(8,12),hex.slice(12,16),hex.slice(16,20),hex.slice(20)].join('-');
}
function makeNote(type) {
  return {id:uniqueId(),type,title:'',body:'',tags:[],items:[],media:'',
    color:colors[Object.keys(types).indexOf(type)],pinned:false,state:'active',updated:Date.now()};
}
const kitten = "data:image/svg+xml;charset=utf-8," + encodeURIComponent(`<svg width="240" height="183" viewBox="0 0 240 183" xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor" color="#272135" stroke-width="3.7" stroke-linejoin="round" stroke-linecap="round">
            <path d="M72 98q-14-12-9-41l1-35q3-6 35 19 19-7 40-1l24-22q6-6 7 12l4 32q8 28-12 41-6 5-17 8 8 10 12 33l1 14q-1 11-17 8-13-2-22 0l-45 1q-16-1-8-24l12-36Z" fill="#fffbf1"/>
            <path d="M86 109q26 11 59 2M70 146c-12-20-28-18-33-36-4-16-22-9-15 9 6 15 27 24 27 31 0 13-18 9-14 18q6 8 35-4" fill="#fffbf1"/>
            <path d="M94 137q-2 24-8 25m49-25q0 20 7 25m-33-3 2 6m-12-5 1 5m21-1-1-6"/>
            <path d="M89 70q-1-11 2-11t0 12zm51-1q-2-11 2-11 3 0 1 12Z" fill="currentColor"/>
            <path d="M112 75q2 3 7 0l-4 4Z" fill="currentColor"/>
            <path d="M115 78q-7 12-13 2m13-2q7 12 13 1M50 69l25 5m-25 9 25-1m80-7 29-7m-28 14 30 3"/>
            <path d="M74 42V33l10 6m66-1 12-11-2 16M79 83l-3 6m10-6-3 6m62-7-2 6m9-6-2 5" stroke="#f38983" stroke-width="4"/>
            <path d="M194 42q-2-12 18-11m-14 20 20-1m-24 9 14 6M42 49l-9-9m-1 19-14-4" stroke-width="3"/>
          </svg>`);
function mediaSource(note) {
  return note.media==='cat.svg' ? kitten : note.media;
}
function introductoryNotes() {
  const examples = [
    {type:'list',title:'Weekend plans',items:['Buy flowers','Call Grandma','Finish my book'].map((text,i)=>({text,done:i===0})),tags:['Personal']},
    {type:'sketch',title:'Little guy',media:'cat.svg',tags:['Sketchbook']},
    {type:'text',title:'Ideas for a rainy day',body:'Make cinnamon rolls.\nTry that tiny bookshop by the station.\nStart a film journal.',tags:['Ideas']},
    {type:'text',title:'The reading list',body:'The Little Prince\nA Room of One’s Own\nThe Secret Garden',tags:['Personal']},
    {type:'list',title:'Studio refresh',items:['Move desk by the window','Hang prints','Water the fern'].map((text,i)=>({text,done:i<2})),tags:['Home']},
    {type:'text',title:'A note to myself',body:'Leave a little room in the day for doing absolutely nothing.',tags:['Personal']}
  ];
  return examples.map((example,i)=>({...makeNote(example.type),...example,updated:Date.now()-i*60000,
    sample:true,pinned:i<3,color:colors[i]}));
}

// Seed once during creation. An intentionally emptied library stays empty.
function openLibrary() {
  return new Promise((resolve,reject) => {
    const request = indexedDB.open('scribbly-library',1);
    request.onupgradeneeded = () => {
      const store = request.result.createObjectStore('notes',{keyPath:'id'});
      introductoryNotes().forEach(note=>store.add(note));
    };
    request.onerror = () => reject(request.error);
    request.onsuccess = () => resolve(request.result);
  });
}
async function refresh() {
  const request = db.transaction('notes').objectStore('notes').getAll();
  notes = await new Promise((resolve,reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
  render();
  if($('agenda').open) renderAgenda();
  checkReminders();
}
const channel = typeof BroadcastChannel === 'function' ? new BroadcastChannel('scribbly-library') : null;
async function change(apply) {
  const tx = db.transaction('notes','readwrite');
  const finished = new Promise((resolve,reject) => {
    tx.oncomplete = resolve;
    tx.onabort = () => reject(tx.error || Error('Unable to save this change.'));
  });
  apply(tx.objectStore('notes'));
  await finished;
  channel?.postMessage('changed');
  window.dispatchEvent(new Event('scribbly-change'));
  await refresh();
}
function put(note) {
  const next = {...note,updated:Date.now(),sample:false};
  return change(store => store.put(next));
}
function reportError(error) {
  console.error(error);
  toast('Could not save',{detail:'Check your device storage and try again.',tone:'error',symbol:'warning'});
}
function belongs(note, key) {
  if (key === 'archive' || key === 'trash') return note.state === key;
  return note.state === 'active' && (key !== 'pin' || note.pinned) && (key !== 'check' || note.type==='list');
}
function navigate(key,tag='') {
  section = key;
  littleReaction(key);
  filterTag = tag;
  $('query').value = '';
  toggleSidebar(false);
  render();
  window.scrollTo(0,0);
}
function renderNavigation() {
  $('navigation').replaceChildren(...Object.entries(sections).map(([key,label]) => {
    const button = node('button');
    button.append(icon(key),label,node('small','',notes.filter(n=>belongs(n,key)).length));
    button.classList.toggle('selected',key===section && !filterTag);
    button.onclick = () => navigate(key);
    return button;
  }));
  const tags = [...new Set(notes.filter(n=>n.state==='active').flatMap(n=>n.tags))].sort();
  $('labels').replaceChildren(...tags.map((tag,i) => {
    const button = node('button');
    button.append(node('i','dot '+colors[(i+1)%colors.length]),node('span','',tag));
    button.classList.toggle('selected',tag===filterTag);
    button.onclick = () => navigate('notes',tag);
    return button;
  }));
  if (!tags.length) $('labels').append(node('small','','Add tags in a note.'));
  $('samples').hidden = !notes.some(n=>n.sample);
}
function card(note) {
  const entry = node('article','card '+note.color);
  const trashed = note.state==='trash';
  const header = node('div','card-header');
  const title = node('button','card-title',note.title || types[note.type]);
  title.onclick = () => edit(note);
  header.append(title);
  if (!trashed) {
    const pin = action(note.pinned?'Unpin':'Pin','pin',()=>put({...note,pinned:!note.pinned})
      .then(()=>toast(note.pinned?'Note unpinned':'Note pinned',{tone:'info',symbol:'pin'})).catch(reportError));
    pin.classList.toggle('pinned',note.pinned);
    header.append(pin);
  }
  entry.append(header);
  if (note.type==='list') {
    for (const [index,item] of note.items.slice(0,5).entries()) {
      const label = node('label','task');
      const input = node('input');
      input.type='checkbox';
      input.checked=item.done;
      input.disabled=trashed;
      input.onchange = () => {
        const updated = structuredClone(note);
        updated.items[index].done = input.checked;
        put(updated).then(()=>littleReaction(input.checked?"checked":"unchecked")).catch(error=>{input.checked=item.done;reportError(error)});
      };
      label.append(input,node('span','',item.text));
      entry.append(label);
    }
    if(note.items.length>5) entry.append(node('small','extra','+'+(note.items.length-5)+' more'));
  }
  if (note.media) {
    const media = node(note.type==='audio'?'audio':'img','preview '+note.type);
    if (note.type==='audio') {media.controls=true;media.preload='metadata';}
    else media.alt=note.title || types[note.type];
    media.src=mediaSource(note);
    entry.append(media);
  }
  if (note.body) entry.append(node('p','excerpt',note.body));
  const footer = node('div','card-footer');
  const meta = node('div','meta');
  if (note.tags.length) meta.append(node('span','chip',note.tags[0]));
  if (note.tags.length>1) meta.append(node('span','','+'+(note.tags.length-1)));
  if (note.sample) meta.append(node('small','','Example'));
  else {
    const time = node('time','',new Date(note.updated).toLocaleDateString(undefined,{month:'short',day:'numeric'}));
    time.title = new Date(note.updated).toLocaleString();
    meta.append(time);
  }
  footer.append(meta);
  if (note.state==='active') {
    footer.append(action('Archive','archive',()=>moveNote(note,'archive').catch(reportError)));
  } else {
    footer.append(action('Restore to my notes','restore',()=>moveNote(note,'active').catch(reportError)));
  }
  footer.append(action(trashed?'Delete forever':'Move to trash','trash',async()=>{
    if (!trashed) return moveNote(note,'trash').catch(reportError);
    if (await confirmAction('Delete forever?', 'This note and its attachments will be permanently removed.', 'Delete')) {
      change(store=>store.delete(note.id)).then(()=>toast('Permanently deleted',{tone:'rose',symbol:'trash'})).catch(reportError);
    }
  }));
  if(note.remindAt && note.state==='active') {
    const alarm=node('div','reminder-chip',timeText(note.remindAt));
    alarm.prepend(icon('bell'));
    entry.append(alarm);
  }
  entry.append(footer);
  entry.onclick = event => {
    if(!event.target.closest('label,button,audio')) edit(note);
  };
  return entry;
}
function render() {
  renderNavigation();
  const query = $('query').value.trim().toLowerCase();
  const visible = notes.filter(n => belongs(n,section) && (!filterTag || n.tags.includes(filterTag)) &&
    [n.title,n.body,...n.tags,...n.items.map(i=>i.text)].join(' ').toLowerCase().includes(query));
  visible.sort((a,b)=>ascending?a.title.localeCompare(b.title):b.updated-a.updated);
  $('title').textContent = filterTag ? '#'+filterTag : sections[section];
  $('notes').replaceChildren();
  function group(title,rows) {
    if (!rows.length) return;
    const cards = node('div','cards');
    cards.append(...rows.map(card));
    const heading=node('h2','group',title);
    heading.append(node('span','',rows.length));
    $('notes').append(heading,cards);
  }
  if (section==='notes' && !query && !filterTag && !ascending) {
    group('Pinned',visible.filter(n=>n.pinned));
    group('Recent notes',visible.filter(n=>!n.pinned));
  } else group(query?'Search results':ascending?'A to Z':sections[section], visible);
  if(!visible.length) {
    const empty = node('div','empty');
    empty.append(icon(query?'search':section),node('h2','',query?'No matching notes':'Nothing here yet'));
    const hints = {notes:'Create a note above to get started.',check:'Start a checklist for your next task.',pin:'Pin a note to keep it here.',archive:'Archived notes will appear here.',trash:'Notes you remove will appear here until you delete them permanently.'};
    empty.append(node('p','',query?'Try a different word or tag.':hints[section]));
    $('notes').append(empty);
  }
}
function toggleSidebar(open) {
  $('sidebar').classList.toggle('open',open);
  $('shade').hidden = !open;
}
$('menu').onclick = ()=>toggleSidebar(true);
$('shade').onclick = ()=>toggleSidebar(false);
$('query').oninput = render;
$('sort').onclick = () => {
  ascending = !ascending;
  $('sort').querySelector('span').textContent=ascending?'A to Z':'Last edited';
  render();
};
function preference(key,value) {
  try {
    if(value!==undefined) localStorage.setItem(key,value);
    return localStorage.getItem(key);
  } catch {return value;}
}
function layout(dark,list) {
  document.documentElement.classList.toggle('dark',dark);
  document.body.classList.toggle('list',list);
  $('theme').replaceChildren(icon(dark?'sun':'moon'));
  $('theme').title = dark?'Light mode':'Dark mode';
  $('view').replaceChildren(icon(list?'grid':'list'));
  $('view').title=list?'Grid view':'List view';
}
let dark = preference('scribbly-dark')==='true', list = preference('scribbly-list')==='true';
layout(dark,list);
$('theme').onclick=()=>{dark=!dark;layout(dark,list);preference('scribbly-dark',dark)};
$('view').onclick=()=>{list=!list;layout(dark,list);preference('scribbly-list',list)};


// Editor state is isolated until the user saves.
let draft, dirty, busy, recording, stream, timer, previewImage, pendingImage;
let strokes=[], activeLine;
const canvas = $('drawing').querySelector('canvas');
const ctx = canvas.getContext('2d');
const limit = 12 * 1024 * 1024;
function editorError(message='') { $('editor-error').textContent=message; }
function addTask(text='',done=false) {
  const row = node('div','task');
  const box = node('input');
  box.type='checkbox';
  box.checked=done;
  box.setAttribute('aria-label','Mark item done');
  const field = node('input');
  field.type='text';
  field.placeholder='List item';
  field.setAttribute('aria-label','List item');
  field.value=text;
  field.onkeydown = e => {
    if (e.key==='Enter') {e.preventDefault();$('add-task').click();}
  };
  row.append(box,field,action('Remove item','x',()=>{row.remove();dirty=true}));
  $('tasks').append(row);
  return field;
}
$('add-task').onclick=()=>{dirty=true;addTask().focus()};
function chooseColor(color) {
  draft.color=color;
  $('editor').className=color;
  for(const swatch of $('colors').children) swatch.setAttribute('aria-pressed',String(swatch.title===color));
}
for(const color of colors) {
  const swatch=node('button',color);
  swatch.title=color;
  swatch.setAttribute('aria-label',color);
  swatch.onclick=()=>{chooseColor(color);dirty=true};
  $('colors').append(swatch);
}
$('pin').onclick=()=>{
  dirty=true;
  draft.pinned=!draft.pinned;
  $('pin').setAttribute('aria-pressed',String(draft.pinned));
};
function showMedia() {
  $('attachment').replaceChildren();
  if(!draft.media) return;
  const element=node(draft.type==='audio'?'audio':'img');
  if(draft.type==='audio') element.controls=true;
  else element.alt='Image attachment';
  element.src=draft.media;
  $('attachment').append(element);
}
const toolWidths = {pen:6,nib:12,pencil:5,marker:18,wash:26,rubber:24};
const underlay = document.createElement("canvas");
underlay.width=canvas.width;
underlay.height=canvas.height;
const baseInk=underlay.getContext("2d");
function paintLine(c,{points,ink,width,tool}) {
  c.save();
  c.fillStyle=c.strokeStyle=ink;
  c.lineJoin="round";
  c.lineCap="round";
  const path=new Path2D();
  path.moveTo(points[0].x,points[0].y);
  for (const p of points) path.lineTo(p.x,p.y);
  if(points.length===1) path.lineTo(points[0].x+.01,points[0].y);
  function trace(w,alpha=1) {
    c.globalAlpha=alpha;
    c.lineWidth=w;
    c.stroke(path);
  }
  if(tool==="rubber") {
    c.globalCompositeOperation="destination-out";
    trace(width);
  } else if(tool==="marker") {
    c.lineCap="square";
    trace(width,.43);
    c.translate(0,-width*.38);
    trace(width*.2,.2);
  } else if(tool==="wash") {
    for(let i=4;i>=0;i--) trace(width*(.65+i*.25),.04+.018*(4-i));
    c.translate(0,width*.26);
    trace(width*.2,.06);
  } else if(tool==="nib") {
    trace(width*.18);
    const nib=width*.42;
    for(let i=1;i<points.length;i++) {
      const a=points[i-1], b=points[i];
      c.beginPath();
      c.moveTo(a.x-nib,a.y+nib); c.lineTo(a.x+nib,a.y-nib);
      c.lineTo(b.x+nib,b.y-nib); c.lineTo(b.x-nib,b.y+nib);
      c.fill();
    }
  } else if(tool==="pencil") {
    trace(width*.7,.28);
    let seed=37;
    const noise=()=>((seed=Math.imul(seed,1664525)+1013904223)>>>0)/4294967296;
    c.globalAlpha=.58;
    const grain=Math.max(.9,width*.09);
    for(let i=1;i<points.length;i++) {
      const a=points[i-1], b=points[i], dx=b.x-a.x, dy=b.y-a.y;
      const n=Math.min(320,Math.ceil(Math.hypot(dx,dy)*width*.55/(grain*grain)));
      for(let k=0;k<n;k++){
        const t=noise();
        c.fillRect(a.x+t*dx+(noise()-.5)*width,a.y+t*dy+(noise()-.5)*width,grain,grain*1.6);
      }
    }
  } else trace(width);
  c.restore();
}
function inkStyle(){
  return {tool:$("instrument").value,ink:$("pen").value,width:+$("size").value};
}
function sampleInk(){
  const c=$("ink-sample").getContext("2d");
  c.clearRect(0,0,180,64);
  if($("instrument").value==="rubber"){c.fillStyle="#cbb5ff"; c.fillRect(10,9,160,46);}
  paintLine(c,{...inkStyle(),points:Array.from({length:100},(_,i)=>({x:19+i*1.43,y:32+12*Math.cos(i*.085)}))});
}
$("instrument").onchange=()=>{
  $("size").value=toolWidths[$("instrument").value];
  sampleInk();
};
$("size").oninput=()=>{toolWidths[$("instrument").value]=+$("size").value;sampleInk()};
$("pen").oninput=sampleInk;
sampleInk();
function refreshInk(){
  ctx.clearRect(0,0,canvas.width,canvas.height);
  ctx.drawImage(underlay,0,0);
  paintLine(ctx,activeLine);
}
function redraw() {
  ctx.clearRect(0,0,canvas.width,canvas.height);
  const cut=strokes.findLastIndex(line=>line.clear);
  if (cut<0 && previewImage) {
    const scale=Math.min(canvas.width/previewImage.width,canvas.height/previewImage.height);
    const w=previewImage.width*scale,h=previewImage.height*scale;
    ctx.drawImage(previewImage,(canvas.width-w)/2,(canvas.height-h)/2,w,h);
  }
  for(const line of strokes.slice(cut+1)) paintLine(ctx,line);
  $('undo').disabled=!strokes.length;
}
function point(e) {
  const box=canvas.getBoundingClientRect();
  return {x:(e.clientX-box.left)*canvas.width/box.width,y:(e.clientY-box.top)*canvas.height/box.height};
}
canvas.onpointerdown = e => {
  if(!e.isPrimary || e.button!==0 || pendingImage) return;
  canvas.setPointerCapture(e.pointerId);
  dirty=true;
  const p=point(e);
  baseInk.clearRect(0,0,canvas.width,canvas.height);
  baseInk.drawImage(canvas,0,0);
  activeLine={...inkStyle(),points:[p]};
  strokes.push(activeLine);
  refreshInk();
  $('undo').disabled=false;
};
canvas.onpointermove = e=>{
  if(!activeLine || !canvas.hasPointerCapture(e.pointerId)) return;
  const p=point(e);
  activeLine.points.push(p);
  refreshInk();
};
canvas.onlostpointercapture=()=>{activeLine=null};
$('undo').onclick=()=>{strokes.pop();redraw()};
$('erase').onclick=()=>{dirty=true;strokes.push({clear:true});redraw()};
function edit(note) {
  if (!db || $('editor').open) return;
  if(note.state==='trash') {toast('Restore this note to edit it.',{symbol:'restore',tone:'info'});return;}
  draft=structuredClone(note);
  dirty=false;
  busy=false;
  editorError();
  $('kind').textContent=types[note.type];
  $('name').value=note.title;
  $('body').value=note.body;
  $('body').rows=note.type==='text'?8:2;
  $('body').placeholder=note.type==='text'?'Start writing…':'Add a caption or details…';
  $('tags').value=note.tags.join(', ');
  $('pin').setAttribute('aria-pressed',String(note.pinned));
  chooseColor(note.color);
  setSchedule(Boolean(note.remindAt),note.remindAt);
  $('list-editor').hidden=note.type!=='list';
  $('tasks').replaceChildren();
  if(note.type==='list') {
    if(!note.items.length) addTask();
    for(const item of note.items) addTask(item.text,item.done);
  }
  $('drawing').hidden=note.type!=='sketch';
  strokes=[];
  previewImage=null;
  pendingImage=null;
  if(note.type==='sketch') {
    redraw();
    if(note.media) {
      const img=new Image();
      pendingImage=img;
      img.onload=()=>{
        if(pendingImage===img){previewImage=img;pendingImage=null;redraw();}
      };
      img.onerror=()=>{if(pendingImage===img){pendingImage=null;editorError('Could not open sketch.')}};
      img.src=mediaSource(note);
    }
  }
  $('media').hidden=!['image','audio'].includes(note.type);
  $('record').hidden=note.type!=='audio';
  $('file').accept=note.type==='image'?'image/jpeg,image/png,image/webp,image/gif':'audio/*';
  $('choose').textContent=note.type==='image'?'Choose image':'Choose audio';
  $('attachment').replaceChildren();
  if(!$('media').hidden) showMedia();
  $('editor').showModal();
  desktop?.SetEditing(true);
  $('editor').scrollTop=0;
  $('name').focus();
}
for(const button of all('[data-new]')) button.onclick=()=>{
  toggleSidebar(false);
  const note=makeNote(button.dataset.new);
  if(filterTag) note.tags=[filterTag];
  if(section==='pin') note.pinned=true;
  edit(note);
};
$('editor').oninput=()=>{dirty=true};
async function dismissEditor() {
  if (busy) return;
  if ((dirty||recording) && !await confirmAction('Discard changes?','Your unsaved edits will be lost.','Discard')) return;
  if(recording) {recording.onstop=null;recording.stop();endRecording();}
  $('editor').close();
}
$('editor').onclose=()=>{
  desktop?.SetEditing(false);
  $('attachment').replaceChildren();
  draft=null;
};
$('close').onclick=dismissEditor;
$('editor').oncancel=e=>{e.preventDefault();dismissEditor()};
$('save').onclick=async()=>{
  if(busy || !draft) return;
  if(recording) {editorError('Stop recording before saving.');return;}
  const reminder=$('when').value ? new Date($('when').value).getTime() : null;
  if(!$('schedule').hidden && (!reminder || (reminder!==draft.remindAt && reminder<=Date.now()))) {
    editorError('Pick a future time or remove the reminder.');
    $('when').focus();
    return;
  }
  if(reminder) draft.remindAt=reminder;
  else delete draft.remindAt;
  draft.title=$('name').value.trim();
  draft.body=$('body').value;
  draft.tags=[...new Set($('tags').value.split(',').map(s=>s.trim()).filter(Boolean))];
  if(draft.type==='list') {
    draft.items=all('#tasks .task').map(row=>({done:row.children[0].checked,text:row.children[1].value.trim()})).filter(item=>item.text);
  }
  if(draft.type==='sketch' && strokes.length) draft.media=canvas.toDataURL('image/png');
  if(['audio','image'].includes(draft.type) && !draft.media) {editorError('Attach a file before saving.');return;}
  if(!draft.title && !draft.body.trim() && !draft.items.length && !draft.media) {editorError('Add something to your note first.');return;}
  busy=true;
  try {
    const item=draft;
    await put(item);
    $('editor').close();
    dirty=false;
    navigate(item.state==='archive'?'archive':'notes');
    littleReaction('saved-'+item.type);
    toast('Note saved',{detail:item.remindAt?'Reminder · '+timeText(item.remindAt):item.title||types[item.type]});
  } catch {editorError('Could not save. Check your storage and try again.');}
  finally {busy=false;}
};
function playableAudio(src) {
  return new Promise(resolve=>{
    const probe=new Audio();
    const timer=setTimeout(()=>finish(false),10000);
    function finish(ok){
      clearTimeout(timer);
      probe.onloadeddata=probe.onerror=null;
      probe.removeAttribute('src');
      probe.load();
      resolve(ok);
    }
    probe.preload='auto';
    probe.onloadeddata=()=>finish(true);
    probe.onerror=()=>finish(false);
    probe.src=src;
  });
}
function attach(file) {
  if(file.size>limit) {editorError('Please choose a file under 12 MB.');return;}
  const reader=new FileReader();
  busy=true;
  reader.onerror=()=>{busy=false;editorError('Cannot read this file.')};
  reader.onload=async()=>{
    try {
      if(!allowedMedia(reader.result,draft.type)){editorError('Unsupported file type.');return;}
      if(draft.type==='audio' && !await playableAudio(reader.result)){
        editorError('No playable audio. Record a longer clip or choose another file.');
        return;
      }
    } finally {busy=false}
    draft.media=reader.result;
    dirty=true;
    editorError();
    showMedia();
  };
  reader.readAsDataURL(file);
}
$('choose').onclick=()=>{if(!recording && !busy) $('file').click()};
$('file').onchange=()=>{
  const file=$('file').files[0];
  if(file) attach(file);
  $('file').value='';
};
function endRecording() {
  clearInterval(timer);
  stream?.getTracks().forEach(track=>track.stop());
  stream=null;
  recording=null;
  $('record').textContent='Record audio';
  $('duration').textContent='';
  $('choose').disabled=false;
}
$('record').onclick=async()=>{
  if(busy) return;
  if(recording) {busy=true;recording.stop();return;}
  busy=true;
  editorError();
  try {
    stream=await navigator.mediaDevices.getUserMedia({audio:true});
    recording=new MediaRecorder(stream);
    const parts=[];
    recording.ondataavailable=e=>parts.push(e.data);
    recording.onstop=()=>{
      const file=new Blob(parts,{type:recording.mimeType});
      endRecording();
      busy=false;
      if(file.size) attach(file);
      else editorError('No audio recorded. Try again.');
    };
    recording.start();
    $('record').textContent='Stop recording';
    $('choose').disabled=true;
    const start=Date.now();
    timer=setInterval(()=>{
      const elapsed=Math.floor((Date.now()-start)/1000);
      $('duration').textContent=elapsed+'s / 300s';
      if(elapsed>=300 && recording.state==='recording') $('record').click();
    },250);
  } catch {
    endRecording();
    editorError('Microphone unavailable. Allow microphone access or choose an audio file.');
  } finally {busy=false;}
};

function allowedMedia(data,type) {
  if(!data) return true;
  if(type==='sketch' && data==='cat.svg') return true;
  if(type==='audio') return /^data:audio\/[\w.+-]+(?:;codecs=[\w.-]+)?;base64,/i.test(data);
  return ['image','sketch'].includes(type) && /^data:image\/(png|jpeg|webp|gif);base64,/i.test(data);
}
function validNote(n) {
  return n && (n.remindAt===undefined || (Number.isSafeInteger(n.remindAt) && n.remindAt>0 && n.remindAt<253402214400000)) &&
    Object.hasOwn(types,n.type) && colors.includes(n.color) &&
    typeof n.id==='string' && /^[\da-f-]{36}$/i.test(n.id) && Number.isFinite(n.updated) &&
    typeof n.title==='string' && typeof n.body==='string' && typeof n.pinned==='boolean' &&
    ['active','archive','trash'].includes(n.state) && typeof n.media==='string' && allowedMedia(n.media,n.type) &&
    Array.isArray(n.items) && n.items.every(i=>i && typeof i.text==='string' && typeof i.done==='boolean') &&
    Array.isArray(n.tags) && n.tags.every(tag=>typeof tag==='string');
}
$('settings').onclick=()=>{
  toggleSidebar(false);
  $('backup-status').textContent='';
  $('prefs').showModal();
};
$('done').onclick=()=>$('prefs').close();
$('samples').onclick=async()=>{
  const ids=notes.filter(n=>n.sample).map(n=>n.id);
  if(!await confirmAction('Remove examples?','Only untouched starter notes will be removed.','Remove')) return;
  try {
    await change(store=>ids.forEach(id=>store.delete(id)));
    navigate('notes');
    $('prefs').close();
    toast('Example notes removed');
  } catch { backupMessage('Could not remove examples.',true); }
};
function clearPasswords() {
  $('backup-password').value='';
  $('backup-confirm').value='';
}
$('prefs').addEventListener('close',clearPasswords);
$('export').onclick=async()=>{
  const password=$('backup-password').value;
  if(!crypto.subtle) return backupMessage('Open Scribbly over HTTPS or localhost for encrypted backups.',true);
  if(password.trim().length<12) return backupMessage('Use at least 12 characters for your backup password.',true);
  if(password!==$('backup-confirm').value) return backupMessage('The passwords do not match.',true);
  $('export').disabled=true;
  try {
    const data=await protectBackup({scribbly:1,notes},password);
    if (window.go?.main?.Desktop) {
      if (!await window.go.main.Desktop.SaveBackup(data)) return;
    } else {
      const link=node('a');
      link.href=URL.createObjectURL(new Blob([data],{type:'application/json'}));
      link.download='Scribbly.json';
      link.click();
      setTimeout(()=>URL.revokeObjectURL(link.href),30000);
    }
    backupMessage('Encrypted backup exported.');
  } catch { backupMessage('Export failed. Try another destination.',true); }
  finally { clearPasswords(); $('export').disabled=false; }
};
$('import').onclick=()=>$('backup').click();
$('backup').onchange=async()=>{
  const file=$('backup').files[0];
  if(!file) return;
  $('backup').value='';
  try {
    const password=$('backup-password').value;
    const data=await readBackup(JSON.parse(await file.text()),password);
    if (data.scribbly!==1 || !Array.isArray(data.notes) || !data.notes.every(validNote)) throw Error();
    const known=new Set(notes.map(n=>n.id));
    const incoming=data.notes.filter(n=>{
      if(known.has(n.id)) return false;
      known.add(n.id);
      return true;
    });
    await change(store=>incoming.forEach(note=>store.add({...note,sample:false})));
    backupMessage('Imported '+incoming.length+' of '+data.notes.length+' notes.');
  } catch { backupMessage('Import failed. Check your password, backup and available storage.',true); }
  finally { clearPasswords(); }
};
document.addEventListener('keydown',e=>{
  if(!$('cat-panel').hidden || $('confirm').open || $('prefs').open) return;
  if($('editor').open) {
    if((e.ctrlKey||e.metaKey)&&e.key==='s') {e.preventDefault();$('save').click();}
    return;
  }
  if(e.key==='Escape') toggleSidebar(false);
  if(e.key==='/' && !e.target.matches('input,textarea')) {e.preventDefault();$('query').focus();}
  if((e.ctrlKey||e.metaKey) && e.key==='n') {e.preventDefault();document.querySelector('.new').click();}
});
async function start() {
  try {
    db=await openLibrary();
    channel?.addEventListener('message',()=>refresh().catch(reportError));
    await refresh();
    $('storage').textContent=window.go?.main?.Desktop?'On this PC':'In this browser';
  } catch {
    $('storage').textContent='Storage unavailable';
    $('notes').textContent='Local storage is unavailable. Allow site data, then reload Scribbly.';
    all('[data-new],#export,#import').forEach(button=>button.disabled=true);
  }
}
// Little Guy only receives event names. Conversation text lives in this tab.
let littleReaction=()=>{};
function setupLittleGuy(){
  const pet=$('little-guy'),button=$('cat-button'),panel=$('cat-panel'),toggle=$('cat-enabled');
  const log=$('cat-log'),bubble=$('cat-bubble'),input=$('cat-input');
  const body=button.querySelector('.cat-body'),paws=all('#cat-walk .paw');
  button.querySelector('img').src=kitten;
  const reduced=matchMedia('(prefers-reduced-motion: reduce)');
  const actions=all('#cat-commands button');
  let mode=preference('little-guy')||'Hide',quiet=preference('cat-quiet')==='true';
  let x=innerWidth-98,y=innerHeight-100,tx=x,ty=y,frame=0,last=0,phase=0;
  let drag=null,dragged=false,bubbleTimer,searchTimer,restTimer,previous=0;
  const ceiling=()=>document.body.classList.contains('desktop')?$('toolbar').offsetHeight+4:38;
  const clamp=(v,limit,min=0)=>Math.min(Math.max(min,v),Math.max(limit,min));
  const modal=()=>document.querySelector('dialog[open]');
  let jump=null,restSince=0,turn=0;
  function anchor(el){
    const width=el.offsetWidth,height=el.offsetHeight;
    el.style.left=clamp(x+37-width/2,innerWidth-width-10,10)+'px';
    const gap=jump?96:5;
    const pos=y>height+41+gap?y-height-gap:y+66;
    el.style.top=clamp(pos,innerHeight-height-10,40)+'px';
  }
  function settle(){
    pet.classList.remove('walking');
    last=restSince=turn=0;
  }
  function move(nx,ny){
    nx=clamp(nx,innerWidth-74);
    ny=clamp(ny,innerHeight-60,ceiling());
    const dx=nx-x,dy=ny-y,d=Math.hypot(dx,dy);
    x=nx;y=ny;
    pet.style.transform='translate3d('+x+'px,'+y+'px,0)';
    if(d>.25&&!reduced.matches){
      turn=Math.sign(turn)===Math.sign(dx)?turn+dx:dx;
      if(Math.abs(turn)>5) pet.classList.toggle('west',turn<0);
      pet.classList.add('walking');
      phase=(phase+d*.065)%(Math.PI*2);
      const step=Math.sin(phase);
      paws.forEach((paw,i)=>{
        const side=i===0||i===3?1:-1;
        const lift=Math.max(0,Math.cos(phase)*side);
        paw.setAttribute('transform','translate('+side*step*5+' '+(-lift*6)+')');
      });
      $('cat-tail').setAttribute('transform','rotate('+(Math.sin(phase+.4)*15)+' 29 43)');
      $('cat-head').setAttribute('transform','translate(0 '+(Math.cos(phase*2)*1.9)+')');
    }
    if(!bubble.hidden) anchor(bubble);
  }
  function walk(time){
    frame=0;
    const dt=last?Math.min(40,time-last):16;
    last=time;
    const distance=Math.hypot(tx-x,ty-y);
    if(reduced.matches){move(tx,ty);settle();return}
    if(distance>1){
      restSince=0;
      const fraction=Math.min(1-Math.exp(-dt/65),dt*.43/distance);
      move(x+(tx-x)*fraction,y+(ty-y)*fraction);
    }else{
      if(!restSince) restSince=time;
      if(time-restSince>=155){settle();return}
    }
    frame=requestAnimationFrame(walk);
  }
  function land(){
    jump=null;
    body.style.transform='';
    tx=x;ty=y;
    pet.classList.remove('jumping');
    if(!panel.hidden) anchor(panel);
    if(!bubble.hidden) anchor(bubble);
  }
  function stop(){
    clearTimeout(restTimer);
    cancelAnimationFrame(frame);
    frame=0;tx=x;ty=y;
    settle();
    if(jump){cancelAnimationFrame(jump);land()}
  }
  function follow(e){
    if(mode!=='Follow'||jump||!panel.hidden||e.buttons||drag||modal()) return;
    if(pet.contains(e.target)){if(frame) stop();return}
    const dx=e.clientX-x-37,dy=e.clientY-y-30;
    const distance=Math.hypot(dx,dy);
    if(distance<58){tx=x;ty=y;return}
    if(!frame&&distance<78) return;
    // Trail the pointer on its approach line, even near viewport edges.
    tx=clamp(e.clientX-37-dx*60/distance,innerWidth-74);
    ty=clamp(e.clientY-30-dy*60/distance,innerHeight-60,ceiling());
    if(!frame) frame=requestAnimationFrame(walk);
  }
  function hop(){
    if(reduced.matches||mode==='Nap'||jump) return;
    stop();
    const start=x, direction=x>innerWidth/2?-1:1;
    const stride=clamp(x+direction*130,innerWidth-74)-x;
    const height=Math.min(68,Math.max(0,y-ceiling()-10));
    pet.classList.toggle('west',direction<0);
    pet.classList.add('jumping');
    const begin=performance.now();
    function pounce(now){
      const t=clamp((now-begin)/820,1), f=clamp((t-.16)/.65,1);
      const lift=4*f*(1-f), arc=Math.sin(Math.PI*f), tilt=Math.sin(2*Math.PI*f);
      const squash=.22*Math.max(0,1-Math.abs(t-.16)/.16)+.21*Math.max(0,1-Math.abs(t-.81)/.11);
      x=start+stride*f;
      pet.style.transform='translate3d('+x+'px,'+y+'px,0)';
      body.style.transform='translateY('+(-height*lift)+'px) rotate('+(-24*direction*tilt)+'deg) scale('+(1+.19*lift)+','+(1-squash-.08*lift)+')';
      paws.forEach((paw,i)=>{
        const hind=i===0||i===2;
        const reach=Math.sin(Math.PI*(hind?f**.78:Math.min(1,f*1.18)));
        const angle=((hind?62:-68)+(i===0||i===3?9:-9))*reach;
        paw.setAttribute('transform','rotate('+angle+' '+(hind?32:58)+' 49)');
      });
      $('cat-tail').setAttribute('transform','rotate('+(-48*arc)+' 29 43)');
      $('cat-head').setAttribute('transform','translate('+3*arc+' '+4*arc+') rotate('+12*tilt+' 72 30)');
      if(!bubble.hidden) anchor(bubble);
      if(t<1) jump=requestAnimationFrame(pounce);
      else land();
    }
    jump=requestAnimationFrame(pounce);
    if(!panel.hidden) anchor(panel);
    if(!bubble.hidden) anchor(bubble);
  }
  function voice(text){
    if(/^(meow|mew|mrr|mra|prr|purr|chirrup|ekek|hsss|zzz)/i.test(text)) return text;
    const sounds=['Mrrp! ','Meow! ','Prrr… ','Mew! '];
    return sounds[Math.floor(Math.random()*sounds.length)]+text;
  }
  function say(text){
    clearTimeout(bubbleTimer);
    bubble.textContent=text;
    bubble.hidden=false;
    anchor(bubble);
    bubbleTimer=setTimeout(()=>bubble.hidden=true,3200);
  }
  function message(text,human=false){
    const row=document.createElement('div');
    if(human) row.className='human';
    row.textContent=text;
    log.append(row);
    while(log.childElementCount>24) log.firstChild.remove();
    anchor(panel);
    log.scrollTop=log.scrollHeight;
  }
  function closePanel(){
    panel.hidden=true;
    button.setAttribute('aria-expanded','false');
    input.value='';
  }
  function setMode(next){
    stop();
    mode=next;
    preference('little-guy',mode);
    toggle.checked=mode!=='Hide';
    pet.hidden=!toggle.checked;
    pet.classList.toggle('napping',mode==='Nap');
    if(mode==='Nap') bubble.hidden=true;
    actions.forEach(a=>a.setAttribute('aria-pressed',String(a.textContent===mode)));
    if(pet.hidden){closePanel();bubble.hidden=true;log.replaceChildren()}
  }
  const replies={Follow:'Mrrp! Lead the way. I’m right behind you!',Stay:'Prrrr… This spot is mine now.',Jump:'Mew! Did you see that?',Nap:'Purrr… Wake me with “follow”. Zzz…'};
  function command(action){
    if(action==='Jump'){
      if(mode==='Nap') setMode('Stay');
      hop();
    } else setMode(action);
    return replies[action];
  }
  const events={
    synced:['Notes in step, meow!','Prrr… your notebook is up to date.'],
    'saved-text':['Purrfect. Tucked away.','Saved! I’ll guard it.'],
    'saved-sketch':['A masterpiece! I kept my paws off the paint.'],
    'saved-image':['A picture for the gallery.'],
    'saved-list':['List saved. I volunteer for snack duty.'],
    'saved-audio':['All ears. Your recording is saved.'],
    'Permanently deleted':['Gone for good.'],
    'Could not save':['Something went wrong. Keep the editor open while you retry.'],
    'Note pinned':['I’ll keep this one up top.'],
    'Note unpinned':['Back with the other notes.'],
    'Note archived':['Filed away for a rainy day.'],
    'Note restored':['Look what the cat brought back!'],
    'Moved to trash':['Into the bin. Undo is still there.'],
    'Change undone':['A quick paw and it’s back.'],
    checked:['One less thing to chase!','That deserves a purr.'],
    unchecked:['Back on the prowl.'],
    notes:['Back to our notes.'],scroll:['So many things to chase!','Wait for my little paws!'],
    tap:['What’s over there?','I saw that tap.','Another clue?'],
    pin:['Your favourites, all in one place.'],
    check:['What shall we tackle first?'],
    archive:['The quiet shelf. Shhh.'],
    trash:['Checking the bin? I do that too.'],
    night:['My night vision is ready.'],day:['A little sunshine for my paws.'],
    list:['All lined up.'],grid:['A box for every thought!'],
    search:['Sniff sniff… found a trail.'],empty:['No tracks. Try a shorter word?'],
    Reminder:['Time for a little reminder.']
  };
  littleReaction=key=>{
    if(!Object.hasOwn(events,key)||quiet||pet.hidden||mode==='Nap'||!panel.hidden||modal()||document.hidden) return;
    const now=Date.now();
    if((key==='scroll'||key==='tap') && (now-previous<3400||!bubble.hidden)) return;
    previous=now;
    const choices=events[key];
    say(voice(choices[Math.floor(Math.random()*choices.length)]));
    if(key==='checked'||key==='Note pinned') hop();
  };
  function reply(text){
    const q=text.toLowerCase().replace(/[.!?]+$/,'').trim();
    const action=actions.find(a=>q===a.textContent.toLowerCase()||q===a.textContent.toLowerCase()+' please');
    if(action) return command(action.textContent);
    if(['wake','wake up','follow me','come here'].includes(q)) return command('Follow');
    if(['sleep','go to sleep'].includes(q)) return command('Nap');
    if(['sit','stop','stay here'].includes(q)) return command('Stay');
    if(mode==='Nap') return 'Zzz… say “wake up” to get me moving.';
    if(/^(me+o+w+|mew+|miaow+|say meow|speak)$/.test(q)) return 'Meow! What are we making?';
    if(/^(purr+|pet|pets|scritches|cuddle)$/.test(q)) return 'Prrrrrr… *slow blink*';
    if(/^(chirp|chirrup|bird|birds|ekekek)$/.test(q)) return 'Ekekek! A bird on the sill!';
    if(/^(hiss|hisss+)$/.test(q)) return 'Hssss… was that a vacuum?';
    if(q.startsWith('find ')||q.startsWith('search ')){
      closePanel();
      navigate('notes');
      $('query').value=text.slice(text.indexOf(' ')+1).trim();
      render();
      $('query').focus();
      say(voice($('notes').querySelector('.card')?'Here’s what I sniffed out.':'No tracks for that one.'));
      return;
    }
    const routes={'show my pins':'pin','show pins':'pin','show notes':'notes','show archive':'archive','show tasks':'check','show checklists':'check'};
    if(Object.hasOwn(routes,q)){closePanel();navigate(routes[q]);return}
    const create={'new sketch':'sketch','new note':'text','new checklist':'list'};
    if(Object.hasOwn(create,q)){closePanel();document.querySelector('[data-new="'+create[q]+'"]').click();return}
    if(/how many|progress|left to do/.test(q)){
      const active=notes.filter(n=>n.state==='active');
      const left=active.flatMap(n=>n.items).filter(i=>!i.done).length;
      return 'I count '+active.length+' active notes, '+active.filter(n=>n.pinned).length+' pinned, and '+left+' unchecked items.';
    }
    if(/^(hi|hey|hello|meow|mew|hiya)\b/.test(q)) return 'Mrrp! Want a sketch idea or help finding a note?';
    if(/how are/.test(q)) return 'Mew! A little hungry. You?';
    if(/food|treat/.test(q)) return 'Meow! Did you open a can?';
    if(/love|pet you|good (cat|kitty)|thank/.test(q)){hop();return 'Prrrrr. A chin scratch for me?'}
    if(/sad|tired|stress|overwhelm/.test(q)) return 'Let’s take a stretch. Then pick just one tiny thing to do.';
    if(/idea|draw|inspire/.test(q)){
      const ideas=['Draw a cat running a tiny bookshop.','Sketch a forest inside a teacup.','What would your desk look like from my height?'];
      return ideas[Math.floor(Math.random()*ideas.length)];
    }
    if(/who are you|your name/.test(q)) return 'I’m Little Guy, your local Scribbly cat. I know a few commands and a lot about naps.';
    return 'Try “follow me”, “jump”, “find groceries”, “show my pins”, “new sketch” or “how many tasks?”';
  }
  $('cat-chat').onsubmit=e=>{
    e.preventDefault();
    const text=input.value.trim();
    if(!text) return;
    input.value='';
    message(text,true);
    const answer=reply(text);
    if(answer&&!panel.hidden) message(voice(answer));
    if(!panel.hidden) input.focus();
  };
  function updateQuiet(){
    $('cat-mute').textContent=quiet?'Unmute':'Quiet';
    $('cat-mute').setAttribute('aria-label',quiet?'Enable reactions':'Mute reactions');
    $('cat-mute').setAttribute('aria-pressed',String(quiet));
  }
  $('cat-mute').onclick=()=>{quiet=!quiet;preference('cat-quiet',String(quiet));updateQuiet()};
  toggle.onchange=()=>setMode(toggle.checked?'Follow':'Hide');
  button.onpointerdown=e=>{
    if(e.button!==0) return;
    stop();
    drag={x:e.clientX-x,y:e.clientY-y,startX:e.clientX,startY:e.clientY};
    dragged=false;
    button.setPointerCapture(e.pointerId);
  };
  button.onpointermove=e=>{
    if(!drag||(!dragged&&Math.hypot(e.clientX-drag.startX,e.clientY-drag.startY)<5)) return;
    if(!dragged){closePanel();setMode('Stay')}
    dragged=true;
    move(e.clientX-drag.x,e.clientY-drag.y);
    clearTimeout(restTimer);
    restTimer=setTimeout(settle,110);
  };
  button.onlostpointercapture=()=>{
    drag=null;stop();
    if(dragged&&!quiet) say('Mrrp! Nice view from here.');
  };
  button.onclick=e=>{
    if(dragged&&e.detail){dragged=false;return}
    if(!panel.hidden) return closePanel();
    bubble.hidden=true;
    stop();
    panel.hidden=false;
    button.setAttribute('aria-expanded','true');
    if(!log.childElementCount) message('Mrrp! I can find notes, count tasks or suggest a sketch. Type “help” for commands.');
    anchor(panel);
    input.focus({preventScroll:true});
  };
  for(const a of actions) a.onclick=()=>{
    closePanel();
    const response=command(a.textContent);
    if(response) say(response);
  };
  $('cat-close').onclick=()=>{closePanel();button.focus()};
  document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!panel.hidden){closePanel();button.focus()}});
  document.addEventListener('pointerdown',e=>{if(!pet.contains(e.target)&&!panel.contains(e.target))closePanel()});
  document.addEventListener('click',e=>{
    if(e.target.closest('button,input,textarea,dialog,a,#cat-panel,#little-guy,.card')) return;
    littleReaction('tap');
  });
  document.addEventListener('wheel',e=>{
    if(!panel.contains(e.target)&&!e.ctrlKey) littleReaction('scroll');
  },{passive:true});
  document.addEventListener('pointermove',follow,{passive:true});
  document.addEventListener('visibilitychange',()=>{if(document.hidden)stop()});
  document.addEventListener('focusin',e=>{
    if(!panel.hidden && !pet.contains(e.target) && !panel.contains(e.target)) closePanel();
  });
  $('theme').addEventListener('click',()=>littleReaction(dark?'night':'day'));
  $('view').addEventListener('click',()=>littleReaction(list?'list':'grid'));
  $('query').addEventListener('input',()=>{
    clearTimeout(searchTimer);
    searchTimer=setTimeout(()=>{if($('query').value.trim()) littleReaction($('notes').querySelector('.card')?'search':'empty')},700);
  });
  window.addEventListener('resize',()=>{
    stop();move(x,y);settle();
    if(!panel.hidden)anchor(panel);
    if(!bubble.hidden)anchor(bubble);
  });
  move(x,y);updateQuiet();setMode(mode);
}
setupWindow();
setupLittleGuy();
start();
