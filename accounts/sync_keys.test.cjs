// Run with node --test sync_keys.test.cjs from accounts. No server or account required.
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { webcrypto } = require('node:crypto');
const scope = vm.createContext({crypto:webcrypto, TextEncoder, TextDecoder, btoa, atob});
for (const file of ['../website/app/backup.js', 'public/sync.js']) {
  vm.runInContext(fs.readFileSync(path.join(__dirname,file),'utf8'),scope);
}
const keys = vm.runInContext('syncKeys',scope);

test('phrase, recovery and native key open the same encrypted library', async () => {
  const secret = keys.generate(), pass = keys.generate();
  const account = 'local-fixture', notes = {format:1, notes:[{title:'Private test'}], removed:[]};
  const key = await keys.create(account,pass,secret);
  const copy = await keys.seal(account,key,notes);
  const raw = JSON.stringify(copy);
  for (const value of [secret, pass, key.key, notes.notes[0].title]) assert.ok(!raw.includes(value));
  for (const [kind,input] of [['phrase',pass],['recovery',secret.toLowerCase().replaceAll('-',' ')],['device',key.key]]) {
    const restored = await keys.unlock(account,copy,kind,input);
    assert.equal(JSON.stringify(await keys.read(account,copy,restored)),JSON.stringify(notes));
  }
  await assert.rejects(keys.unlock(account,copy,'recovery',keys.generate()));
  await assert.rejects(keys.unlock('different-account',copy,'phrase',pass));
  const fresh = await keys.create(account,keys.generate(),keys.generate());
  const rotated = await keys.seal(account,fresh,notes);
  await assert.rejects(keys.unlock(account,rotated,'recovery',secret));
  await assert.rejects(keys.unlock(account,rotated,'phrase',pass));
  await assert.rejects(keys.read(account,rotated,key));
  await assert.rejects(keys.read(account,{...copy,recovery:rotated.recovery},key));
  await assert.rejects(keys.unlock(account,{...copy,phrase:{scribbly:1}},'phrase',pass));
  assert.notEqual(copy.iv,(await keys.seal(account,key,notes)).iv);
});
