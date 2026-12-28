'use strict';
// Sync v3. Each unlock method wraps only a random 256-bit data key.
// The authenticated context binds the ciphertext to both slots and account.
const syncKeys=(()=>{
 const bytes=n=>crypto.getRandomValues(new Uint8Array(n));
 const utf8=s=>new TextEncoder().encode(s);
 const hex=v=>Array.from(v,x=>x.toString(16).padStart(2,'0')).join('');
 const password=(name,kind,input)=>'Scribbly/sync/v3/'+name+'/'+kind+'/'+input;
 const normalize=key=>key.replace(/[\s-]/g,'').toUpperCase();
 const wrap=async(key,password)=>JSON.parse(await protectBackup(key,password));
 const context=(name,{phrase,recovery},iv)=>({
   name:'AES-GCM',iv,additionalData:utf8(JSON.stringify(['scribbly-v3',name,
     ...[phrase,recovery].map(w=>[w.scribbly,w.salt,w.iv,w.payload])]))
 });
 function importKey(key){
   if(typeof key!=='string'||decode64(key).length!==32)throw Error();
   return crypto.subtle.importKey('raw',decode64(key),'AES-GCM',false,['encrypt','decrypt']);
 }
 return {
   slot:async name=>hex(new Uint8Array(await crypto.subtle.digest('SHA-256',utf8('scribbly-device/'+name)))),
   generate:()=>hex(bytes(20)).toUpperCase().match(/.{4}/g).join('-'),
   async create(name,pass,code){
     const key=encode64(bytes(32));
     const [phrase,recovery]=await Promise.all([
       wrap(key,password(name,'phrase',pass)),wrap(key,password(name,'recovery',normalize(code)))]);
     return {key,phrase,recovery};
   },
   async unlock(name,data,kind,value){
     if(data.scribbly!==3||data.phrase?.scribbly!==2||data.recovery?.scribbly!==2)throw Error();
     if(kind==='recovery')value=normalize(value);
     const key=kind==='device'?value:await readBackup(data[kind],password(name,kind,value));
     const {phrase,recovery}=data;
     return {key,phrase,recovery};
   },
   async read(name,data,keys){
     const plain=await crypto.subtle.decrypt(context(name,data,decode64(data.iv)),await importKey(keys.key),decode64(data.payload));
     return JSON.parse(new TextDecoder().decode(plain));
   },
   async seal(name,keys,content){
     const {phrase,recovery}=keys,iv=bytes(12);
     const body=await crypto.subtle.encrypt(context(name,keys,iv),await importKey(keys.key),utf8(JSON.stringify(content)));
     return {scribbly:3,phrase,recovery,iv:encode64(iv),payload:encode64(new Uint8Array(body))};
   }
 };
})();

function syncVault(action,slot,key=''){
 if(window.DeviceVault&&action==='status'){
   try{return Promise.resolve(window.DeviceVault.status(slot))}catch{return Promise.resolve('unavailable')}
 }
 if(window.DeviceVault)return new Promise(resolve=>{
   const id=crypto.randomUUID().replaceAll('-','');
   let timeout;
   const done=value=>{delete window['vault'+id];clearTimeout(timeout);resolve(value)};
   window['vault'+id]=done;
   timeout=setTimeout(()=>done(''),125000);
   try{window.DeviceVault.request(id,action,slot,key)}catch{done('')}
 });
 return window.go?.main?.Desktop?.SyncVault?.(action,slot,key)??Promise.resolve('');
}
// Local hashes distinguish two concurrent edits from one offline edit. No plaintext
// or decryption key is saved in the sync baseline.
function createSync(request,run,user,ask){
 const ui=id=>document.getElementById('sync-'+id);
 const native=!!window.AndroidNotes;
 const status=text=>{ui('info').textContent=text};
 const textNote=n=>n.type==='text' && !n.media && !n.items?.length && !n.remindAt && n.state!=='trash';
 const allowed=n=>native ? n && typeof n.id==='string' && /^[a-f0-9-]{36}$/i.test(n.id)
   && typeof n.title==='string' && typeof n.body==='string' && Array.isArray(n.tags)
   && n.tags.every(t=>typeof t==='string') && Number.isSafeInteger(n.updated) && typeof n.pinned==='boolean'
   && ['active','archive','trash'].includes(n.state) : validNote(n);
 let keys=null,timer,delayed,epoch=0,configured=false,mode='phrase',slot='',device='';
 const deviceLabel=native?'biometrics':'Windows Hello';
 function clearFields(){
   for(const field of ['key','repeat','recovery'])ui(field).value='';
 }
 function render(){
   const active=!!keys, recovery=mode==='recovery', changing=mode==='change';
   const needsNew=!configured||recovery||changing;
   const saved=device==='saved';
   ui('help').textContent=changing?'Choose a new phrase. Other devices will need to unlock again.':
     active?'Sync is unlocked. Lock it before sharing your device.':
     recovery?'Enter your saved key and choose a new phrase. You’ll get a replacement key. If you lost both, try an unlocked device before deleting the remote copy.':
     configured?'Signed in. Unlock your notes with the phrase you created for sync.':
     'You’re signed in. Create a separate sync phrase for your notes. Next, save a recovery key.';
   ui('now').hidden=ui('stop').hidden=ui('replace').hidden=!active||changing;
   ui('start').hidden=ui('label').hidden=active&&!changing;
   ui('caption').textContent=needsNew?'New sync phrase':'Sync phrase';
   ui('start').textContent=changing?'Save new phrase':recovery?'Recover sync':configured?'Unlock sync':'Create sync';
   ui('repeat-label').hidden=!needsNew;
   ui('recovery-label').hidden=!recovery;
   ui('forgot').hidden=!configured||(active&&!changing);
   ui('forgot').textContent=changing?'Cancel':recovery?'Use sync phrase':'Forgot sync phrase?';
   ui('manage').hidden=!configured;
   ui('device').hidden=!configured||active||recovery||!saved;
   ui('device').textContent='Unlock with '+deviceLabel;
   ui('remember').hidden=!active||changing||device!=='available';
   ui('remember').textContent='Enable '+deviceLabel;
   ui('forget').hidden=!saved||changing;
   ui('device-hint').hidden=!active||changing||!device||saved||device==='available';
   const hints={
     enroll:'Set up a fingerprint in Android settings, then reopen Account & sync.',
     hardware:'This phone doesn’t report a supported biometric sensor.',
     busy:'The biometric sensor is temporarily unavailable. Try again later.',
     update:'Android requires a security update for biometric unlock.',
     storage:'Could not open secure device storage.',
     context:'Reopen Scribbly to use biometrics.'
   };
   ui('device-hint').textContent=hints[device]||((native?'Biometrics':'Windows Hello')+' unavailable. Your phrase and recovery key still work.');
 }
 async function configure(account){
   configured=account.role==='member'&&account.syncConfigured;
   if(keys&&!configured)pause();
   render();
   if(!window.DeviceVault&&!window.go?.main?.Desktop?.SyncVault)return;
   const name=account.username;
   const tag=await syncKeys.slot(name);
   const state=await syncVault('status',tag).catch(()=>'');
   if(user()?.username===name){slot=tag;device=state||'unavailable';render()}
 }
 function pause(){
   epoch++;clearInterval(timer);clearTimeout(delayed);
   keys=null;mode='phrase';clearFields();render();status('Off · local only');
 }
 function saveCode(code){
   const dialog=ui('kit');
   dialog.returnValue='';ui('code').textContent=code;
   dialog.showModal();
   return new Promise(resolve=>{dialog.onclose=()=>{
     ui('code').textContent='';resolve(dialog.returnValue==='saved');
   }});
 }
 const map=rows=>new Map(rows.map(n=>[n.id,n]));
 function stable(x){
   if(Array.isArray(x))return x.map(stable);
   if(x && typeof x==='object')return Object.fromEntries(Object.keys(x).sort().map(k=>[k,stable(x[k])]));
   return x;
 }
 async function fingerprint(n){
   // Room returns tags in sorted order and has no web sample marker.
   const {sample,...content}=n;
   const data=new TextEncoder().encode(JSON.stringify(stable({...content,tags:[...n.tags].sort()})));
   return encode64(new Uint8Array(await crypto.subtle.digest('SHA-256',data)));
 }
 async function hashes(rows){
   return new Map(await Promise.all(rows.map(async n=>[n.id,await fingerprint(n)])));
 }
 const localKey=()=> 'scribbly-sync-v1:'+user().username;
 function validate(remote){
   if(remote.format!==1 || !Array.isArray(remote.notes) || !remote.notes.every(allowed)
     || remote.notes.some(n=>n.sample) || map(remote.notes).size!==remote.notes.length
     || !Array.isArray(remote.removed) || !remote.removed.every(id=>typeof id==='string'))throw Error();
 }
 async function reconcile(first){
   if(!keys||!user())return;
   if(!native && !db)throw Error('Local storage is unavailable.');
   if(!native && uiEditor())throw Error('Waiting for the editor to close…');
   const start=epoch,key=localKey(),account=user().username;
   const active=()=>epoch===start && user()?.username===account;
   const base=JSON.parse(localStorage.getItem(key)||'{}');
   const previous=new Map(base.hashes||[]);
   const location=first?.location||await request('sync');
   if(!active())return;
   let remote=first?.remote;
   if(!first){
     if(!location.data||location.data.phrase?.salt!==keys.phrase.salt){
       configured=user().syncConfigured=!!location.data;pause();
       status(configured?'Sync key changed. Unlock again.':'Remote copy cleared. Set up sync to start again.');return;
     }
     try{remote=await syncKeys.read(account,location.data,keys);validate(remote)}
     catch{pause();throw Error('Unable to verify synced notes. Sync locked.')}
   }
   if(!active())return;
   if(!native)await refresh();
   const rows=native?JSON.parse(AndroidNotes.readNotes()):notes.filter(n=>!n.sample);
   if(!Array.isArray(rows)||!rows.every(allowed))throw Error('Cannot read this library.');
   const local=map(rows), merged=map(remote.notes), removed=new Set(remote.removed);
   const before=await hashes(rows), incoming=await hashes(remote.notes);
   const writes=[];
   let changed=!!first?.rotate, conflicts=0;
   for(const id of new Set([...local.keys(),...merged.keys()])){
     const a=local.get(id), b=merged.get(id), old=previous.get(id);
     // Only ever bridge plain, unlocked text on Android. Missing mobile IDs may be locked.
     if(native && ((b&&!textNote(b))||(!a&&old)))continue;
     if(!a){
       if(old && old===incoming.get(id) && !native && b.state==='trash'){
         merged.delete(id);removed.add(id);changed=true;
       }else writes.push(b);
       continue;
     }
     if(!b){
       if(removed.has(id) && (native || old===before.get(id))){
         if(!native&&a.state!=='trash')writes.push({...a,state:'trash'});
         continue;
       }
       if(removed.has(id) && a.state==='trash')continue;
       removed.delete(id);merged.set(id,a);changed=true;continue;
     }
     if(before.get(id)===incoming.get(id))continue;
     if(old===before.get(id)){writes.push(b);continue}
     if(old!==incoming.get(id)){
       const copy={...b,id:crypto.randomUUID(),title:(b.title||'Note')+' (conflict copy)'};
       writes.push(copy);merged.set(copy.id,copy);conflicts++;
     }
     merged.set(id,a);changed=true;
   }
   const combined=[...merged.values()];
   const next=await hashes(combined);
   let revision=location.revision;
   if(changed){
     const data=await syncKeys.seal(account,keys,{format:1,notes:combined,removed:[...removed]});
     if(!active())return;
     revision=(await request('sync','PUT',{revision,data})).revision;
   }
   if(!active())return;
   if(writes.length){
     if(native){
       if(!AndroidNotes.applyNotes(JSON.stringify(writes),JSON.stringify(rows)))throw Error('Library changed. Retry sync.');
     }else{
       if(uiEditor())throw Error('Finish editing first.');
       // One IndexedDB transaction. Abort if another tab changed a destination.
       await change(store=>{
         for(const n of writes){
           const q=store.get(n.id);
           q.onsuccess=()=>{
             if(!active()||JSON.stringify(stable(q.result))!==JSON.stringify(stable(local.get(n.id))))store.transaction.abort();
             else store.put(n);
           };
         }
       });
     }
   }
   if(!active())return;
   if(native)for(const [id,hash] of previous)if(!local.has(id))next.set(id,hash);
   for(const id of removed)if(before.has(id))next.set(id,before.get(id));
   localStorage.setItem(key,JSON.stringify({revision,hashes:[...next]}));
   status((conflicts?conflicts+' conflict copies kept · ':'')+'Synced at '+new Date().toLocaleTimeString()+' · '+combined.length+' notes');
   if((writes.length||changed)&&!native)littleReaction('synced');
 }
 function uiEditor(){return document.getElementById('editor').open}
 async function cycle(){
   try{await reconcile()}catch(e){if(keys)status(e instanceof TypeError?'Offline · will retry':e.message)}
 }
 function background(){if(keys&&!document.hidden)run(cycle,true)}
 window.addEventListener('scribbly-change',()=>{clearTimeout(delayed);if(keys)delayed=setTimeout(background,1800)});
 window.addEventListener('online',background);
 document.addEventListener('visibilitychange',background);
 async function forget(){
   if(!slot||device!=='saved')return;
   const value=await syncVault('forget',slot);
   if(value!=='ok')throw Error('Could not remove device unlock. Try again.');
   device='';render();if(user())await configure(user());
 }
 function changeMode(next){
   clearFields();mode=next;render();
   ui(next==='recovery'?'recovery':'key').focus();
 }
 ui('forgot').onclick=()=>changeMode(mode==='phrase'?'recovery':'phrase');
 ui('replace').onclick=()=>changeMode('change');
 async function unlock(kind){
   const pass=ui('key').value,repeat=ui('repeat').value,code=ui('recovery').value;
   clearFields();
   const name=user().username,start=epoch;
   const active=()=>start===epoch&&user()?.username===name;
   if(kind!=='device'&&pass.trim().length<12)throw Error('Use a sync phrase of at least 12 characters.');
   if((!configured||kind==='recovery'||kind==='change')&&pass!==repeat)throw Error('The new phrases don’t match.');
   if(kind==='recovery'&&!code.trim())throw Error('Enter your saved recovery key.');
   const location=await request('sync');
   if(!active())return;
   const {data}=location;
   if(!!data!==configured){
     configured=!!data;user().syncConfigured=configured;pause();
     throw Error('Sync setup changed on another device. Review it and try again.');
   }
   let remote={format:1,notes:[],removed:[]},candidate;
   if(data?.scribbly===2&&kind!=='phrase')throw Error('This older copy needs its original phrase to set up recovery.');
   if(data){
     try{
       if(data.scribbly===2)remote=await readBackup(data,pass);
       else {
         candidate=kind==='change'?keys:await syncKeys.unlock(name,data,kind,
           kind==='device'?await syncVault('open',slot):kind==='recovery'?code:pass);
         remote=await syncKeys.read(name,data,candidate);
       }
       validate(remote);
     }catch{
       throw Error(kind==='recovery'?'Cannot unlock this copy. Check the recovery key.':
         kind==='device'?'Device unlock did not complete. Try your sync phrase.':
         'Cannot unlock this copy. Check your phrase.');
     }
   }
   if(!active())return;
   const rotate=!data||data.scribbly===2||kind==='recovery'||kind==='change';
   const question=kind==='change'||kind==='recovery'?
     'Replace the phrase and recovery key? Other devices will need to unlock again. Local notes will merge with the synced copy.':
     'Merge local notes with @'+name+'? They stay on this device after sign-out.'+(data?.scribbly===2?' This upgrades sync. Update your other devices first.':'');
   if(!await ask(question)||!active())return;
   if(rotate){
     const fresh=syncKeys.generate();
     if(!await saveCode(fresh)||!active())return;
     candidate=await syncKeys.create(name,pass,fresh);
   }
   if(!active())return;
   keys=candidate;
   try{
     await reconcile({location,remote,rotate});
     if(!active())return;
     configured=user().syncConfigured=true;mode='phrase';render();
     clearInterval(timer);timer=setInterval(background,20000);
     if(rotate)await forget();
   }catch(e){pause();throw e}
 }
 ui('start').onclick=()=>run(()=>unlock(mode));
 ui('device').onclick=()=>run(()=>unlock('device'));
 ui('remember').onclick=()=>run(async()=>{
   if(!keys||!slot)return;
   if(!await ask('Allow '+deviceLabel+' to unlock these notes for this account on this device? Only enable this on a private device.'))return;
   if(await syncVault('save',slot,keys.key)!=='ok')throw Error('Device unlock was not enabled. You can still use your phrase.');
   device='saved';render();status(deviceLabel+' enabled');
 });
 ui('forget').onclick=()=>run(forget);
 ui('stop').onclick=pause;
 ui('now').onclick=()=>run(cycle);
 ui('delete').onclick=()=>run(async()=>{
   const {revision}=await request('sync');
   if(!await ask('Permanently delete the encrypted sync copy for @'+user().username+'? Notes that only exist online will be lost. Local notes and manual backups stay in place.'))return;
   await request('sync','DELETE',{revision});
   configured=user().syncConfigured=false;pause();
   localStorage.removeItem(localKey());status('Remote copy removed.');
   await forget();
 });
 function signOut(){
   slot=device='';configured=false;pause();
   if(ui('kit').open)ui('kit').close('cancel');
 }
 return {pause,configure,clearFields,signOut};
}
