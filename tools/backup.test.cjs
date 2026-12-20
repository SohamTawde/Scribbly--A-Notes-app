const test = require('node:test');
const assert = require('node:assert/strict');
const {protectBackup, readBackup} = require('../website/app/backup.js');
const password = 'test-only passphrase';
const original = {scribbly:1, notes:[{title:'Private draft',body:'नमस्ते',media:'a'.repeat(100000)}]};

test('encrypted backups round trip and use fresh randomness',async()=>{
  const a=JSON.parse(await protectBackup(original,password));
  const b=JSON.parse(await protectBackup(original,password));
  assert.notEqual(a.salt,b.salt);
  assert.notEqual(a.iv,b.iv);
  assert(!JSON.stringify(a).includes('Private draft'));
  assert.deepEqual(await readBackup(a,password),original);
});
test('wrong passwords and modified files are rejected',async()=>{
  const data=JSON.parse(await protectBackup(original,password));
  await assert.rejects(readBackup(data,'another password'));
  data.payload=(data.payload[0]==='A'?'B':'A')+data.payload.slice(1);
  await assert.rejects(readBackup(data,password));
});
test('legacy exports remain readable',async()=>{
  assert.deepEqual(await readBackup(original,''),original);
});
