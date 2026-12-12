// Tests du script de synchronisation : node test.js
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

test('clé invalide refusée', () => {
  const app = fresh();
  assert.strictEqual(app.post({ ...A, key: 'mauvaise', changes: [] }).ok, false);
});

test('création puis lecture par un autre appareil, textes non convertis en dates', () => {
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

test('pas d\'écho : un appareil ne reçoit pas ses propres modifications', () => {
  const app = fresh();
  const r = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  assert.strictEqual(r.rows.operations.length, 0);
});

test('curseur : seules les nouveautés sont renvoyées', () => {
  const app = fresh();
  const r1 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  const r2 = app.post({ ...B, since: r1.rev, changes: [] });
  assert.strictEqual(r2.rows.operations.length, 0);
  app.post({ ...B, since: 0, changes: [op('t2', 2000, opData)] });
  const r3 = app.post({ ...A, since: r1.rev, changes: [] });
  assert.deepStrictEqual(r3.rows.operations.map((r) => r.uid), ['t2']);
});

test('catégories (sans fusion) : la modification la plus récente gagne', () => {
  const app = fresh();
  const cat = (uid, at, nom) => ({ table: 'categories', uid, op: 'upsert', updatedAt: at, data: { nom, type: 'FIXED', couleur: 1, ordre: 0 } });
  app.post({ ...A, since: 0, changes: [cat('c1', 5000, 'Logement')] });
  const r = app.post({ ...B, since: 0, changes: [cat('c1', 4000, 'Ancien nom')] });
  assert.strictEqual(r.rejected, 1);
  assert.strictEqual(r.rows.categories[0].nom, 'Logement');
  const journal = app.sheets.journal.cells;
  assert.ok(journal[journal.length - 1][5].startsWith('ignorée'));
});

test('conflit sur une opération : montants additionnés, descriptions fusionnées avec auteurs', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, { ...opData, montant: 30000, note: 'Marché' })] });
  const base = r0.acks.operations.t1;
  assert.ok(base > 0);
  // A et B modifient chacun hors ligne à partir de la même version.
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 35000, note: 'Marché + pain' }, { baseRev: base })] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 3000, { ...opData, montant: 20000, note: 'Épicerie' }, { baseRev: base })] });
  assert.strictEqual(r.conflicts, 1);
  const row = r.rows.operations.find((o) => o.uid === 't1');
  assert.strictEqual(row.montant, 55000);
  assert.strictEqual(row.conflit, 1);
  assert.strictEqual(row.note, '• Téléphone A : Marché + pain\n• Téléphone B : Épicerie');
  const details = JSON.parse(row.conflit_details);
  assert.deepStrictEqual(details.map((d) => [d.appareil, d.montant]), [['Téléphone A', 35000], ['Téléphone B', 20000]]);
  // A reçoit aussi la version fusionnée.
  const ra = app.post({ ...A, since: r0.rev + 1, changes: [] });
  assert.strictEqual(ra.rows.operations[0].montant, 55000);
});

test('B reçoit lui-même la version fusionnée (malgré le filtre « pas d\'écho »)', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r0.rev, changes: [op('t1', 2000, { ...opData, montant: 1 }, { baseRev: r0.rev })] });
  const r = app.post({ ...B, since: 99, changes: [op('t1', 3000, { ...opData, montant: 2 }, { baseRev: r0.rev })] });
  assert.strictEqual(r.rows.operations.length, 1);
  assert.strictEqual(r.rows.operations[0].montant, 3);
});

test('plusieurs conflits : chaque nouvelle version s\'ajoute', () => {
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

test('rectification : une modification à jour (baseRev récent) lève le conflit', () => {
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

test('modifiée ailleurs puis supprimée ici : ligne conservée, conflit signalé', () => {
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

test('budgets : plafonds additionnés et descriptions fusionnées', () => {
  const app = fresh();
  const bud = (at, plafond, description, extra = {}) => ({ table: 'budgets', uid: 's1_2026-12', op: 'upsert', updatedAt: at, data: { sous_categorie_uid: 's1', sous_categorie: 'Loyer', mois: '2026-12', plafond, description }, ...extra });
  const r0 = app.post({ ...A, since: 0, changes: [bud(1000, 500000, 'Loyer')] });
  app.post({ ...A, since: r0.rev, changes: [bud(2000, 600000, 'Hausse', { baseRev: r0.rev })] });
  const r = app.post({ ...B, since: 0, changes: [bud(3000, 100000, 'Charges', { baseRev: r0.rev })] });
  const row = r.rows.budgets[0];
  assert.strictEqual(row.plafond, 700000);
  assert.strictEqual(row.mois, '2026-12');
  assert.strictEqual(row.description, '• Téléphone A : Hausse\n• Téléphone B : Charges');
});

test('version inconnue (baseRev 0) : pas de fusion, la plus récente gagne', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 5000, { ...opData, montant: 30000 })] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 4000, { ...opData, montant: 99999 })] });
  assert.strictEqual(r.conflicts, 0);
  assert.strictEqual(r.rejected, 1);
  assert.strictEqual(r.rows.operations[0].montant, 30000);
});

test('sous-catégorie : la case « épargne » est transmise', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [{ table: 'sous_categories', uid: 's9', op: 'upsert', updatedAt: 1000,
    data: { categorie_uid: 'seed-cat-8', categorie: 'Épargne', nom: 'Épargne', ordre: 0, epargne: true } }] });
  const r = app.post({ ...B, since: 0, changes: [] });
  assert.strictEqual(r.rows.sous_categories[0].epargne, true);
});

test('même contenu envoyé par deux appareils : pas de conflit', () => {
  const app = fresh();
  const r0 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  const r = app.post({ ...B, since: 0, changes: [op('t1', 2000, opData, { baseRev: 0 })] });
  assert.strictEqual(r.conflicts, 0);
});

test('suppression : tombstone renvoyé aux autres appareils', () => {
  const app = fresh();
  const r1 = app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...A, since: r1.rev, changes: [{ table: 'operations', uid: 't1', op: 'delete', updatedAt: 2000 }] });
  const r = app.post({ ...B, since: r1.rev, changes: [] });
  assert.strictEqual(r.rows.operations[0].supprime, true);
  assert.strictEqual(r.rows.operations[0].montant, 25000); // les données restent pour l'historique
});

test('journal : appareil et action tracés', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  app.post({ ...B, since: 0, changes: [op('t1', 2000, opData)] });
  const j = app.sheets.journal.cells;
  assert.deepStrictEqual(j[0], ['horodatage', 'appareil', 'appareil_id', 'onglet', 'uid', 'action', 'detail']);
  assert.strictEqual(j[1][1], 'Téléphone A'); assert.strictEqual(j[1][5], 'création');
  assert.strictEqual(j[2][1], 'Téléphone B'); assert.strictEqual(j[2][5], 'modification');
});

test('beaucoup de lignes : la feuille s\'agrandit', () => {
  const app = fresh();
  const changes = [];
  for (let i = 0; i < 1500; i++) changes.push(op('t' + i, 1000 + i, opData));
  const r = app.post({ ...A, since: 0, changes });
  assert.strictEqual(r.applied, 1500);
  assert.strictEqual(app.sheets.operations.cells.length, 1501);
});

test('brouillon : transmis et lisible', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('d1', 1000, { ...opData, brouillon: true })] });
  const r = app.post({ ...B, since: 0, changes: [] });
  assert.strictEqual(r.rows.operations[0].brouillon, true);
  assert.ok(app.sheets.journal.cells[1][6].includes('(brouillon)'));
});

test('ancienne feuille sans colonne « brouillon » : colonne ajoutée à la fin, données intactes', () => {
  const app = fresh();
  app.post({ ...A, since: 0, changes: [op('t1', 1000, opData)] });
  // Simule une feuille créée par l'ancienne version : on retire la colonne « brouillon ».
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

console.log(`${n} tests réussis`);
