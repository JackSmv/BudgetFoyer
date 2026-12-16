// Sync script tests: node test.js
const assert = require('assert');
const vm = require('vm');
const { createContext } = require('./mock');

function fresh() {
  return createContext('k');
}
const A = { key: 'k', deviceId: 'dev-a', deviceName: 'Téléphone A' };
const B = { key: 'k', deviceId: 'dev-b', deviceName: 'Téléphone B' };
const op = (uid, updatedAt, data, extra = {}) => ({ table: 'operations', uid, op: 'upsert', updatedAt, data, ...extra });
const opData = { date: '2026-11-28', mois_budgetaire: '2026-12', type: 'EXPENSE', montant: 25000, deja_consomme: true, note: '' };

let n = 0;
function test(name, fn) { fn(); n++; console.log('ok -', name); }

test('invalid key rejected', () => {
  const app = fresh();
  assert.strictEqual(app.post({ ...A, key: 'mauvaise', changes: [] }).ok, false);
});

test('created then read by another device, text not converted to dates', () => {
  const app = fresh();
  const r1 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  assert.ok(r1.ok); assert.strictEqual(r1.applied, 1); assert.strictEqual(r1.rev, 1);
  const r2 = app.post({ ...B, since: 0, changes: [] });
  const row = r2.rows.operations[0];
  assert.strictEqual(row.uid, 't1');
  assert.strictEqual(row.date, '2026-11-28');
  assert.strictEqual(row.mois_budgetaire, '2026-12');
  assert.strictEqual(row.deja_consomme, true);
  assert.strictEqual(row.appareil, 'Téléphone A');
  assert.strictEqual(row.supprime, false);
});

test('no echo: a device does not receive its own changes', () => {
  const app = fresh();
  const r = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  assert.strictEqual(r.rows.operations.length, 0);
});

test('cursor: only new changes are returned', () => {
  const app = fresh();
  const r1 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  const r2 = app.post({ ...B, since: r1.rev, changes: [] });
  assert.strictEqual(r2.rows.operations.length, 0);
  app.post({ ...B, since: 0, changes: [op('t2', 2000, opData)] });
  const r3 = app.post({ ...A, since: r1.rev, changes: [] });
  assert.deepStrictEqual(r3.rows.operations.map((r) => r.uid), ['t2']);
});

test('categories (no merge): the most recent change wins', () => {
  const app = fresh();
  const cat = (uid, at, nom) => ({ table: 'categories', uid, op: 'upsert', updatedAt: at, data: { nom, type: 'FIXED', couleur: 1, ordre: 0 } });
  app.post({ ...A, since: 0, changes: [cat('c1', 5000, 'Logement')] });
  const r = app.post({ ...B, since: 0, changes: [cat('c1', 4000, 'Ancien nom')] });
  assert.strictEqual(r.rejected, 1);
  assert.strictEqual(r.rows.categories[0].nom, 'Logement');
  const journal = app.sheets.journal.cells;
  assert.ok(journal[journal.length - 1][5].startsWith('ignorée'));
});

test('conflict on a transaction: amounts added up, descriptions merged with authors', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, { ...opData, montant: 30000, note: 'Marché' })] });
  const base = r0.acks.operations.t1;
  assert.ok(base > 0);
  // A and B each edit offline from the same version.
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 35000, note: 'Marché + pain' }, { baseRev: base })] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 3000, { ...opData, montant: 20000, note: 'Épicerie' }, { baseRev: base })] });
  assert.strictEqual(r.conflicts, 1);
  const row = r.rows.operations.find((o) => o.uid === 't1');
  assert.strictEqual(row.montant, 55000);
  assert.strictEqual(row.conflit, 1);
  assert.strictEqual(row.note, '• Téléphone A : Marché + pain\n• Téléphone B : Épicerie');
  const details = JSON.parse(row.conflit_details);
  assert.deepStrictEqual(details.map((d) => [d.appareil, d.montant]), [['Téléphone A', 35000], ['Téléphone B', 20000]]);
  // A also receives the merged version.
  const ra = app.post({ ...A, since: r0.rev + 1, changes: [] });
  assert.strictEqual(ra.rows.operations[0].montant, 55000);
});

test('B itself receives the merged version (despite the no-echo filter)', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 1 }, { baseRev: r0.rev })] });
  const r = app.post({ ...B, since: 99, changes: [op('t1', 3000, { ...opData, montant: 2 }, { baseRev: r0.rev })] });
  assert.strictEqual(r.rows.operations.length, 1);
  assert.strictEqual(r.rows.operations[0].montant, 3);
});

test('several conflicts: each new version is added', () => {
  const app = fresh();
  const C = { key: 'k', deviceId: 'dev-c', deviceName: 'Téléphone C' };
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, { ...opData, montant: 10000, note: 'a' })] });
  const base = r0.rev;
  app.post({ ...A, since: base, changes: [op('t1', 2000, { ...opData, montant: 10000, note: 'a2' }, { baseRev: base })] });
  app.post({ ...B, since: 0, changes: [op('t1', 3000, { ...opData, montant: 5000, note: 'b' }, { baseRev: base })] });
  const r = app.post({ ...C, since: 0, changes: [op('t1', 4000, { ...opData, montant: 1000, note: 'c' }, { baseRev: base })] });
  const row = r.rows.operations[0];
  assert.strictEqual(row.conflit, 2);
  assert.strictEqual(row.montant, 16000);
  assert.strictEqual(JSON.parse(row.conflit_details).length, 3);
  assert.ok(row.note.endsWith('• Téléphone C : c'));
});

test('correction: an up-to-date change (recent baseRev) clears the conflict', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 1 }, { baseRev: r0.rev })] });
  const rb = app.post({ ...B, since: 0, changes: [op('t1', 3000, { ...opData, montant: 2 }, { baseRev: r0.rev })] });
  const merged = rb.rows.operations[0];
  const fixed = app.post({ ...B, since: rb.rev, changes: [op('t1', 4000, { ...opData, montant: 2, note: 'corrigé', conflit: 0, conflit_details: '' }, { baseRev: merged.rev })] });
  assert.strictEqual(fixed.conflicts, 0);
  const ra = app.post({ ...A, since: rb.rev, changes: [] });
  assert.strictEqual(ra.rows.operations[0].montant, 2);
  assert.strictEqual(Number(ra.rows.operations[0].conflit), 0);
});

test('modified elsewhere then deleted here: row kept, conflict flagged', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 7 }, { baseRev: r0.rev })] });
  const r = app.post({ ...B, since: 0, changes: [{ table: 'operations', uid: 't1', op: 'delete', updatedAt: 3000, baseRev: r0.rev }] });
  const row = r.rows.operations[0];
  assert.strictEqual(row.supprime, false);
  assert.strictEqual(row.conflit, 1);
  assert.strictEqual(row.montant, 7);
  assert.ok(row.note.includes('Téléphone B : (a supprimé)'));
});

test('budgets: limits added up and descriptions merged', () => {
  const app = fresh();
  const bud = (at, limit, description, extra = {}) => ({ table: 'budgets', uid: 's1_2026-12', op: 'upsert', updatedAt: at, data: { sous_categorie_uid: 's1', sous_categorie: 'Loyer', mois: '2026-12', plafond: limit, description }, ...extra });
  const r0 = app.post({ ...A, since: 0, changes: [bud(1000, 500000, 'Loyer')] });
  app.post({ ...A, since: r0.rev, changes: [bud(2000, 600000, 'Hausse', { baseRev: r0.rev })] });
  const r = app.post({ ...B, since: 0, changes: [bud(3000, 100000, 'Charges', { baseRev: r0.rev })] });
  const row = r.rows.budgets[0];
  assert.strictEqual(row.plafond, 700000);
  assert.strictEqual(row.mois, '2026-12');
  assert.strictEqual(row.description, '• Téléphone A : Hausse\n• Téléphone B : Charges');
});

test('quantity budgets: unit price and quantity transmitted', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [{ table: 'budgets', uid: 's1_2026-12', op: 'upsert', updatedAt: 1000, data: { sous_categorie_uid: 's1', sous_categorie: 'Riz', mois: '2026-12', plafond: 75000, description: '', prix_unitaire: 2500, quantite: 30 } }] });
  const row = app.post({ ...B, since: 0, changes: [] }).rows.budgets[0];
  assert.strictEqual(row.plafond, 75000);
  assert.strictEqual(row.prix_unitaire, 2500);
  assert.strictEqual(row.quantite, 30);
});

test('budget due date transmitted as a full date', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [{ table: 'budgets', uid: 's1_2026-12', op: 'upsert', updatedAt: 1000, data: { sous_categorie_uid: 's1', sous_categorie: 'Loyer', mois: '2026-12', plafond: 500000, description: '', echeance: '2026-12-05' } }] });
  const row = app.post({ ...B, since: 0, changes: [] }).rows.budgets[0];
  assert.strictEqual(row.echeance, '2026-12-05');
});

test('unknown version (baseRev 0): no merge, the most recent wins', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 5000, { ...opData, montant: 30000 })] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 4000, { ...opData, montant: 99999 })] });
  assert.strictEqual(r.conflicts, 0);
  assert.strictEqual(r.rejected, 1);
  assert.strictEqual(r.rows.operations[0].montant, 30000);
});

test('sub-category: the savings flag is transmitted', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [{ table: 'sous_categories', uid: 's9', op: 'upsert', updatedAt: 1000,
    data: { categorie_uid: 'seed-cat-8', categorie: 'Épargne', nom: 'Épargne', ordre: 0, epargne: true } }] });
  const r = app.post({ ...B, since: 0, changes: [] });
  assert.strictEqual(r.rows.sous_categories[0].epargne, true);
});

test('same content sent by two devices: no conflict', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 2000, opData, { baseRev: 0 })] });
  assert.strictEqual(r.conflicts, 0);
});

test('deletion: tombstone returned to the other devices', () => {
  const app = fresh();
  const r1 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r1.rev, changes: [{ table: 'operations', uid: 't1', op: 'delete', updatedAt: 2000 }] });
  const r = app.post({ ...B, since: r1.rev, changes: [] });
  assert.strictEqual(r.rows.operations[0].supprime, true);
  assert.strictEqual(r.rows.operations[0].montant, 25000); // the data stays for the history
});

test('journal: device and action recorded', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...B, since: 0, changes: [op('t1', 2000, opData)] });
  const j = app.sheets.journal.cells;
  assert.deepStrictEqual(j[0], ['horodatage', 'appareil', 'appareil_id', 'onglet', 'uid', 'action', 'detail']);
  assert.strictEqual(j[1][1], 'Téléphone A'); assert.strictEqual(j[1][5], 'création');
  assert.strictEqual(j[2][1], 'Téléphone B'); assert.strictEqual(j[2][5], 'modification');
});

test('many rows: the sheet grows', () => {
  const app = fresh();
  const changes = [];
  for (let i = 0; i < 1500; i++) changes.push(op('t' + i, 1000 + i, opData));
  const r = app.post({ ...A, since: 0, changes });
  assert.strictEqual(r.applied, 1500);
  assert.strictEqual(app.sheets.operations.cells.length, 1501);
});

test('draft: transmitted and readable', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('d1', 1000, { ...opData, brouillon: true })] });
  const r = app.post({ ...B, since: 0, changes: [] });
  assert.strictEqual(r.rows.operations[0].brouillon, true);
  assert.ok(app.sheets.journal.cells[1][6].includes('(brouillon)'));
});

test('old sheet without a brouillon column: column added at the end, data intact', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  // Simulates a sheet created by the old version: remove the "brouillon" column.
  const sh = app.sheets.operations;
  const col = sh.cells[0].indexOf('brouillon');
  sh.cells.forEach((r) => r.splice(col, 1));
  const r1 = app.post({ ...A, since: 0, changes: [op('t2', 2000, { ...opData, brouillon: true })] });
  assert.ok(r1.ok);
  assert.strictEqual(sh.cells[0][sh.cells[0].length - 1], 'brouillon');
  const r = app.post({ ...B, since: 0, changes: [] });
  const byUid = Object.fromEntries(r.rows.operations.map((o) => [o.uid, o]));
  assert.strictEqual(byUid.t1.montant, 25000);
  assert.strictEqual(byUid.t1.appareil, 'Téléphone A');
  assert.strictEqual(byUid.t2.brouillon, true);
});

test('new household: setup creates the tabs and a random key, sync then works with it', () => {
  const app = createContext('CHANGEZ-MOI');
  // Before setup, nothing is accepted (no key yet, not even the placeholder).
  assert.strictEqual(app.post({ ...A, key: 'CHANGEZ-MOI', since: 0, changes: [] }).ok, false);
  const info = app.ctx.installSheet_();
  assert.ok(/^[0-9a-f]{64}$/.test(info.secret));
  assert.strictEqual(info.url, '');
  ['categories', 'sous_categories', 'membres', 'operations', 'budgets', 'journal'].forEach((t) => assert.ok(app.sheets[t], t));
  assert.strictEqual(app.sheets.budgets.cells[0][0], 'uid');
  const r = app.post({ ...A, key: info.secret, since: 0, changes: [op('t1', 1000, opData)] });
  assert.strictEqual(r.ok, true);
  // Running it again keeps the same key (phones already connected keep working).
  assert.strictEqual(app.ctx.installSheet_().secret, info.secret);
});

test('setup: deployed URL found (dev URL turned into exec), connection code readable by the app', () => {
  const app = createContext('CHANGEZ-MOI');
  app.ctx.deployedUrl = 'https://script.google.com/macros/s/ABC/dev';
  const info = app.ctx.installSheet_();
  assert.strictEqual(info.url, 'https://script.google.com/macros/s/ABC/exec');
  const code = app.ctx.connectionCode_(info.url, info.secret);
  assert.strictEqual(code, 'budgetfoyer://connect?url=https%3A%2F%2Fscript.google.com%2Fmacros%2Fs%2FABC%2Fexec&key=' + info.secret);
});

test('setup: typed URL validated and saved', () => {
  const app = createContext('CHANGEZ-MOI');
  app.ctx.installSheet_();
  assert.throws(() => app.ctx.saveUrl('http://example.com'));
  const code = app.ctx.saveUrl(' https://script.google.com/macros/s/XYZ/exec ');
  assert.ok(code.startsWith('budgetfoyer://connect?url=https%3A%2F%2Fscript.google.com%2Fmacros%2Fs%2FXYZ%2Fexec&key='));
  assert.strictEqual(app.ctx.installSheet_().url, 'https://script.google.com/macros/s/XYZ/exec');
});

test('existing household: a key written in the code is kept and wins', () => {
  const app = createContext('my-own-key');
  assert.strictEqual(app.ctx.installSheet_().secret, 'my-own-key');
  assert.strictEqual(app.props.secret, undefined);
  assert.strictEqual(app.post({ ...A, key: 'my-own-key', since: 0, changes: [] }).ok, true);
});

test('section caps and savings categories are synced', () => {
  const app = fresh();
  const cap = { table: 'plafonds_sections', uid: 'FIXED_2026-12', op: 'upsert', updatedAt: 1000,
    data: { mois: '2026-12', section: 'FIXED', mode: 'PERCENT', montant: '', pourcentage: 40 } };
  const cat = { table: 'categories', uid: 'c1', op: 'upsert', updatedAt: 1000,
    data: { nom: 'Épargne', type: 'FIXED', couleur: 1, ordre: 0, icone: 'savings', epargne: true } };
  assert.strictEqual(app.post({ ...A, since: 0, changes: [cap, cat] }).applied, 2);
  const r = app.post({ ...B, since: 0, changes: [] });
  const row = r.rows.plafonds_sections[0];
  assert.strictEqual(row.uid, 'FIXED_2026-12');
  assert.strictEqual(row.mois, '2026-12');
  assert.strictEqual(row.mode, 'PERCENT');
  assert.strictEqual(Number(row.pourcentage), 40);
  assert.strictEqual(r.rows.categories[0].epargne, true);
  // Removed on device B: deleted for device A too.
  app.post({ ...B, since: r.rev, changes: [{ table: 'plafonds_sections', uid: 'FIXED_2026-12', op: 'delete', updatedAt: 2000 }] });
  const back = app.post({ ...A, since: 2, changes: [] }).rows.plafonds_sections[0];
  assert.strictEqual(back.supprime, true);
});

test('projects and their movements are synced', () => {
  const app = fresh();
  const project = { table: 'projets', uid: 'p1', op: 'upsert', updatedAt: 1000,
    data: { nom: 'Maison', objectif: 10000000, note: '', termine: false, icone: 'construction' } };
  const funding = { table: 'projets_mouvements', uid: 'm1', op: 'upsert', updatedAt: 1000,
    data: { projet_uid: 'p1', projet: 'Maison', type: 'FUNDING', date: '2026-12-16', montant: 500000,
      libelle: '', epargne_uid: 'seed-sub-22', source: 'Épargne' } };
  assert.strictEqual(app.post({ ...A, since: 0, changes: [project, funding] }).applied, 2);
  const r = app.post({ ...B, since: 0, changes: [] });
  assert.strictEqual(r.rows.projets[0].nom, 'Maison');
  assert.strictEqual(Number(r.rows.projets[0].objectif), 10000000);
  assert.strictEqual(r.rows.projets[0].icone, 'construction');
  const m = r.rows.projets_mouvements[0];
  assert.strictEqual(m.projet_uid, 'p1');
  assert.strictEqual(m.date, '2026-12-16');
  assert.strictEqual(m.type, 'FUNDING');
  assert.strictEqual(m.epargne_uid, 'seed-sub-22');
  assert.strictEqual(Number(m.montant), 500000);
  assert.ok(app.sheets.journal.cells.some((row) => row[3] === 'projets_mouvements' && /financement 500000/.test(row[6])));
});

console.log(`${n} tests passed`);
