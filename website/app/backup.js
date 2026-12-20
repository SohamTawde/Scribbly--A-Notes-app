'use strict';
// Backup format 2. Fixed cost, random per-export salt and nonce, authenticated payload.
function encode64(bytes) {
  const chunks=[];
  for(let i=0;i<bytes.length;i+=32768) chunks.push(String.fromCharCode(...bytes.subarray(i,i+32768)));
  return btoa(chunks.join(''));
}
function decode64(value) {
  if(typeof value!=='string') throw Error();
  const raw=atob(value), bytes=new Uint8Array(raw.length);
  for(let i=0;i<raw.length;i++) bytes[i]=raw.charCodeAt(i);
  return bytes;
}
async function backupKey(password,salt) {
  const secret=await crypto.subtle.importKey('raw',new TextEncoder().encode(password),'PBKDF2',false,['deriveKey']);
  return crypto.subtle.deriveKey({name:'PBKDF2',salt,iterations:600000,hash:'SHA-256'},
    secret,{name:'AES-GCM',length:256},false,['encrypt','decrypt']);
}
async function protectBackup(data,password) {
  const salt=crypto.getRandomValues(new Uint8Array(16)), iv=crypto.getRandomValues(new Uint8Array(12));
  const key=await backupKey(password,salt);
  const encrypted=await crypto.subtle.encrypt({name:'AES-GCM',iv},key,new TextEncoder().encode(JSON.stringify(data)));
  return JSON.stringify({scribbly:2,salt:encode64(salt),iv:encode64(iv),payload:encode64(new Uint8Array(encrypted))});
}
async function readBackup(data,password) {
  if(data?.scribbly===1) return data;
  if(data?.scribbly!==2 || !password || data.salt?.length!==24 || data.iv?.length!==16) throw Error();
  const salt=decode64(data.salt), iv=decode64(data.iv);
  if(salt.length!==16 || iv.length!==12) throw Error();
  const key=await backupKey(password,salt);
  const plain=await crypto.subtle.decrypt({name:'AES-GCM',iv},key,decode64(data.payload));
  return JSON.parse(new TextDecoder().decode(plain));
}

if (typeof module !== 'undefined') module.exports = {protectBackup,readBackup};
