'use strict';

const $ = id => document.getElementById(id);
const all = selector => [...document.querySelectorAll(selector)];
const icons = {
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
let hideStatus;
function toast(message) {
  clearTimeout(hideStatus);
  $('status').textContent = message;
  $('status').hidden = false;
  hideStatus = setTimeout(() => $('status').hidden = true, 3800);
}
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
  await refresh();
}
function put(note) {
  const next = {...note,updated:Date.now(),sample:false};
  return change(store => store.put(next));
}
function reportError(error) {
  console.error(error);
  toast('Could not save. Check your device storage and try again.');
}
function belongs(note, key) {
  if (key === 'archive' || key === 'trash') return note.state === key;
  return note.state === 'active' && (key !== 'pin' || note.pinned) && (key !== 'check' || note.type==='list');
}
function navigate(key,tag='') {
  section = key;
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
    const pin = action(note.pinned?'Unpin':'Pin','pin',()=>put({...note,pinned:!note.pinned}).catch(reportError));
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
        put(updated).catch(error=>{input.checked=item.done;reportError(error)});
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
    footer.append(action('Archive','archive',()=>put({...note,state:'archive'}).catch(reportError)));
  } else {
    footer.append(action('Restore to my notes','restore',()=>put({...note,state:'active'}).catch(reportError)));
  }
  footer.append(action(trashed?'Delete forever':'Move to trash','trash',async()=>{
    if (!trashed) return put({...note,state:'trash'}).catch(reportError);
    if (await confirmAction('Delete forever?', 'This note and its attachments will be permanently removed.', 'Delete')) {
      change(store=>store.delete(note.id)).catch(reportError);
    }
  }));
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
function segment(a,b,style) {
  ctx.strokeStyle=style.ink;
  ctx.lineCap='round';
  ctx.lineWidth=style.width;
  ctx.beginPath();
  ctx.moveTo(a.x,a.y);
  ctx.lineTo(b.x,b.y);
  ctx.stroke();
}
function redraw() {
  ctx.clearRect(0,0,canvas.width,canvas.height);
  const cut=strokes.findLastIndex(line=>line.clear);
  if (cut<0 && previewImage) {
    const scale=Math.min(canvas.width/previewImage.width,canvas.height/previewImage.height);
    const w=previewImage.width*scale,h=previewImage.height*scale;
    ctx.drawImage(previewImage,(canvas.width-w)/2,(canvas.height-h)/2,w,h);
  }
  for(const line of strokes.slice(cut+1)) line.points.forEach((point,i)=>segment(line.points[i-1]||point,point,line));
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
  activeLine={ink:$('pen').value,width:+$('size').value,points:[p]};
  strokes.push(activeLine);
  segment(p,p,activeLine);
  $('undo').disabled=false;
};
canvas.onpointermove = e=>{
  if(!activeLine || !canvas.hasPointerCapture(e.pointerId)) return;
  const p=point(e);
  segment(activeLine.points.at(-1),p,activeLine);
  activeLine.points.push(p);
};
canvas.onlostpointercapture=()=>{activeLine=null};
$('undo').onclick=()=>{strokes.pop();redraw()};
$('erase').onclick=()=>{dirty=true;strokes.push({clear:true});redraw()};
function edit(note) {
  if (!db || $('editor').open) return;
  if(note.state==='trash') {toast('Restore this note to edit it.');return;}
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
$('editor').onclose=()=>{$('attachment').replaceChildren();draft=null};
$('close').onclick=dismissEditor;
$('editor').oncancel=e=>{e.preventDefault();dismissEditor()};
$('save').onclick=async()=>{
  if(busy || !draft) return;
  if(recording) {editorError('Stop recording before saving.');return;}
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
    toast('Note saved');
  } catch {editorError('Could not save. Check your storage and try again.');}
  finally {busy=false;}
};
function attach(file) {
  if(file.size>limit) {editorError('Please choose a file under 12 MB.');return;}
  const reader=new FileReader();
  busy=true;
  reader.onerror=()=>{busy=false;editorError('Cannot read this file.')};
  reader.onload=()=>{
    busy=false;
    if(!allowedMedia(reader.result,draft.type)){editorError('Unsupported file type.');return;}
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
  return n && Object.hasOwn(types,n.type) && colors.includes(n.color) &&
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
  } catch { $('backup-status').textContent='Could not remove examples.'; }
};
$('export').onclick=async()=>{
  try {
    const data=JSON.stringify({scribbly:1,notes});
    if (window.go?.main?.Desktop) {
      if (!await window.go.main.Desktop.SaveBackup(data)) return;
    } else {
      const link=node('a');
      link.href=URL.createObjectURL(new Blob([data],{type:'application/json'}));
      link.download='Scribbly.json';
      link.click();
      setTimeout(()=>URL.revokeObjectURL(link.href),30000);
    }
    $('backup-status').textContent='Backup exported.';
  } catch { $('backup-status').textContent='Export failed. Try another destination.'; }
};
$('import').onclick=()=>$('backup').click();
$('backup').onchange=async()=>{
  const file=$('backup').files[0];
  if(!file) return;
  $('backup').value='';
  try {
    const data=JSON.parse(await file.text());
    if (data.scribbly!==1 || !Array.isArray(data.notes) || !data.notes.every(validNote)) throw Error();
    const known=new Set(notes.map(n=>n.id));
    const incoming=data.notes.filter(n=>{
      if(known.has(n.id)) return false;
      known.add(n.id);
      return true;
    });
    await change(store=>incoming.forEach(note=>store.add({...note,sample:false})));
    $('backup-status').textContent='Imported '+incoming.length+' of '+data.notes.length+' notes.';
  } catch { $('backup-status').textContent='Import failed. Check your backup and available storage.'; }
};
document.addEventListener('keydown',e=>{
  if($('confirm').open || $('prefs').open) return;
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
start();
