'use strict';
const cloudProduct = {
  save:'save-cloud', load:'restore-cloud',
  clear() { $('remote-key').value=$('remote-confirm').value=''; },
  async collect() {
    const pass = $('remote-key').value;
    if (pass.trim().length < 12 || pass !== $('remote-confirm').value)
      throw Error('Enter and repeat a backup password of at least 12 characters above.');
    this.clear();
    if (!db) throw Error('Local storage unavailable.');
    await refresh();
    const saved = notes.filter(n => !n.sample);
    if (!saved.length || !saved.every(validNote)) throw Error('Add a note first. Untouched examples are skipped.');
    return JSON.parse(await protectBackup({scribbly:1,notes:saved},pass));
  },
  async apply(envelope) {
    const pass = $('remote-key').value;
    this.clear();
    if (!db || envelope?.scribbly !== 2 || !pass) throw Error('Enter the original backup password above.');
    try {
      const data = await readBackup(envelope,pass);
      if (data.scribbly !== 1 || !Array.isArray(data.notes) || !data.notes.every(validNote)) throw Error();
      await refresh();
      const known = new Set(notes.map(n=>n.id));
      const incoming = data.notes.filter(n => !known.has(n.id) && known.add(n.id));
      if (!incoming.length) return 'No missing notes. Existing notes were kept.';
      if (!await confirmAction('Restore missing notes?', 'Add ' + incoming.length + ' notes to this browser, including any in trash? They will remain after sign-out.', 'Restore')) return 'Nothing changed.';
      await change(store => incoming.forEach(note => store.add({...note,sample:false})));
      return incoming.length === 1 ? 'Restored 1 note.' : 'Restored ' + incoming.length + ' notes.';
    } catch { throw Error('Restore failed. Check the backup password and available storage.'); }
  }
};
