/**
 * Budget Foyer — service de synchronisation (Google Apps Script).
 *
 * Installation : voir google-sheets/README.md.
 * 1. Créez une Google Sheet, puis Extensions > Apps Script, et collez ce fichier.
 * 2. Remplacez SECRET par une phrase secrète (la même sera saisie dans l'application).
 * 3. Déployer > Nouveau déploiement > Application Web :
 *    « Exécuter en tant que : Moi », « Qui a accès : Tout le monde ».
 * 4. Copiez l'URL du déploiement dans l'application (Réglages > Synchronisation).
 */
const SECRET = 'CHANGEZ-MOI';

/** Colonnes métier de chaque onglet (après « uid »). */
const TABLES = {
  categories: ['nom', 'type', 'couleur', 'ordre', 'icone'],
  sous_categories: ['categorie_uid', 'categorie', 'nom', 'ordre', 'epargne'],
  membres: ['nom'],
  operations: ['date', 'mois_budgetaire', 'type', 'montant', 'categorie_uid', 'categorie',
    'sous_categorie_uid', 'sous_categorie', 'membre_uid', 'membre', 'deja_consomme', 'note', 'brouillon', 'epargne_uid', 'epargne', 'conflit', 'conflit_details'],
  budgets: ['sous_categorie_uid', 'sous_categorie', 'mois', 'plafond', 'description', 'conflit', 'conflit_details'],
};
/**
 * Onglets où un conflit (même ligne modifiée sur deux appareils sans synchronisation entre-temps)
 * est fusionné : montants additionnés, descriptions réunies avec leurs auteurs, compteur « conflit ».
 */
const MERGE = {
  operations: { amount: 'montant', text: 'note' },
  budgets: { amount: 'plafond', text: 'description' },
};
/** Colonnes de suivi ajoutées à chaque onglet. */
const META = ['supprime', 'maj_ms', 'modifie_le', 'appareil', 'appareil_id', 'rev'];
/** Colonnes à garder en texte brut (sinon Sheets convertit « 2026-12 » en date). */
const TEXT_COLUMNS = ['uid', 'categorie_uid', 'sous_categorie_uid', 'membre_uid', 'epargne_uid', 'date',
  'mois_budgetaire', 'mois', 'type', 'appareil_id'];
const JOURNAL = 'journal';
const JOURNAL_HEADERS = ['horodatage', 'appareil', 'appareil_id', 'onglet', 'uid', 'action', 'detail'];

function doGet() {
  return ContentService.createTextOutput('Budget Foyer : service de synchronisation actif.');
}

function doPost(e) {
  let req;
  try {
    req = JSON.parse(e.postData.contents);
  } catch (err) {
    return json_({ ok: false, error: 'Requête illisible' });
  }
  if (req.key !== SECRET) return json_({ ok: false, error: 'Clé secrète invalide' });

  const lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    return json_(sync_(req));
  } catch (err) {
    return json_({ ok: false, error: String(err) });
  } finally {
    lock.releaseLock();
  }
}

/**
 * Une synchronisation = 1) appliquer les changements envoyés par l'appareil
 * (la modification la plus récente gagne), 2) renvoyer tout ce qui a changé depuis
 * la dernière synchronisation de cet appareil (curseur « rev »).
 */
function sync_(req) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const props = PropertiesService.getScriptProperties();
  let rev = Number(props.getProperty('rev') || 0);
  const deviceName = String(req.deviceName || 'Appareil inconnu');
  const deviceId = String(req.deviceId || '');
  const now = new Date();
  const tables = {};
  const journal = [];
  let applied = 0;
  let rejected = 0;

  const table = (name) => tables[name] || (tables[name] = loadTable_(ss, name));

  const acks = {};
  const forceReturn = {};
  let conflicts = 0;

  (req.changes || []).forEach((c) => {
    if (!TABLES[c.table] || !c.uid) return;
    const t = table(c.table);
    const idx = t.index[c.uid];
    const existing = idx === undefined ? null : t.values[idx];
    const updatedAt = Number(c.updatedAt || 0);
    const isDelete = c.op === 'delete';
    const merge = MERGE[c.table];
    const get = (row, f) => row[t.col[f]];
    const exDeleted = existing && (get(existing, 'supprime') === true || get(existing, 'supprime') === 'TRUE');

    // Conflit : la ligne a été modifiée par un autre appareil depuis la version que celui-ci connaissait.
    // baseRev inconnu (0 : ancienne version de l'app, ligne jamais resynchronisée) : pas de fusion.
    const baseRev = Number(c.baseRev || 0);
    const isConflict = merge && existing && baseRev > 0 &&
      Number(get(existing, 'rev') || 0) > baseRev &&
      String(get(existing, 'appareil_id')) !== deviceId &&
      !(isDelete && exDeleted) &&
      !(!isDelete && !exDeleted && sameData_(t, existing, c.data));

    if (!isConflict && !(merge && baseRev > 0) && existing && updatedAt < Number(get(existing, 'maj_ms') || 0)) {
      rejected++;
      journal.push([now, deviceName, deviceId, c.table, c.uid, 'ignorée (version plus récente déjà enregistrée)', '']);
      return;
    }
    rev++;
    applied++;
    const row = new Array(t.headers.length).fill('');
    if (existing) for (let i = 0; i < row.length; i++) row[i] = existing[i];
    row[t.col.uid] = c.uid;
    let action;

    if (isConflict) {
      conflicts++;
      const exDevice = String(get(existing, 'appareil') || 'Appareil inconnu');
      const exAt = Number(get(existing, 'maj_ms') || 0);
      let details = parseDetails_(get(existing, 'conflit_details'));
      if (!details.length) {
        details.push(exDeleted
          ? { appareil: exDevice, maj_ms: exAt, action: 'suppression' }
          : { appareil: exDevice, maj_ms: exAt, montant: Number(get(existing, merge.amount) || 0), description: String(get(existing, merge.text) || '') });
      }
      if (isDelete) {
        // Supprimée ici mais modifiée ailleurs : on garde la ligne et on signale la demande de suppression.
        details.push({ appareil: deviceName, maj_ms: updatedAt, action: 'suppression' });
        action = 'conflit : suppression demandée, ligne conservée';
      } else {
        const inAmount = Number((c.data || {})[merge.amount] || 0);
        const inText = String((c.data || {})[merge.text] || '');
        TABLES[c.table].forEach((f) => {
          const v = (c.data || {})[f];
          row[t.col[f]] = v === undefined || v === null ? '' : v;
        });
        // Montant : somme des versions (la version supprimée ne compte pas).
        row[t.col[merge.amount]] = (exDeleted ? 0 : Number(get(existing, merge.amount) || 0)) + inAmount;
        details.push({ appareil: deviceName, maj_ms: updatedAt, montant: inAmount, description: inText });
        action = 'conflit : montants additionnés, descriptions fusionnées';
      }
      row[t.col[merge.text]] = mergedText_(details);
      row[t.col.conflit] = Number(get(existing, 'conflit') || 0) + 1;
      row[t.col.conflit_details] = JSON.stringify(details);
      row[t.col.supprime] = false;
      row[t.col.maj_ms] = Math.max(updatedAt, exAt);
      // L'appareil qui a déclenché le conflit doit recevoir la version fusionnée.
      (forceReturn[c.table] = forceReturn[c.table] || {})[c.uid] = true;
    } else {
      if (!isDelete) {
        TABLES[c.table].forEach((f) => {
          const v = (c.data || {})[f];
          row[t.col[f]] = v === undefined || v === null ? '' : v;
        });
      }
      row[t.col.supprime] = isDelete;
      row[t.col.maj_ms] = updatedAt;
      action = isDelete ? 'suppression' : (existing && !exDeleted ? 'modification' : 'création');
    }
    row[t.col.modifie_le] = new Date(Number(row[t.col.maj_ms]) || now.getTime());
    row[t.col.appareil] = deviceName;
    row[t.col.appareil_id] = deviceId;
    row[t.col.rev] = rev;
    (acks[c.table] = acks[c.table] || {})[c.uid] = rev;

    if (existing) {
      t.values[idx] = row;
    } else {
      t.index[c.uid] = t.values.length;
      t.values.push(row);
    }
    t.dirty = true;
    journal.push([now, deviceName, deviceId, c.table, c.uid, action, isDelete && !isConflict ? '' : summary_(c.table, c.data)]);
  });

  Object.keys(tables).forEach((name) => { if (tables[name].dirty) saveTable_(tables[name]); });
  if (journal.length) appendJournal_(ss, journal);
  props.setProperty('rev', String(rev));

  const since = Number(req.since || 0);
  const rows = {};
  Object.keys(TABLES).forEach((name) => {
    const t = table(name);
    rows[name] = t.values
      // Inutile de renvoyer à l'appareil ses propres modifications.
      // (sauf une version fusionnée après conflit, qu'il doit recevoir).
      .filter((r) => (forceReturn[name] || {})[String(r[t.col.uid])] ||
        (Number(r[t.col.rev] || 0) > since && String(r[t.col.appareil_id]) !== deviceId))
      .map((r) => toObject_(t, r));
  });
  return { ok: true, rev: rev, applied: applied, rejected: rejected, conflicts: conflicts, acks: acks, rows: rows };
}

/**
 * Lit un onglet. Les colonnes sont repérées par leur en-tête : une colonne ajoutée
 * dans une nouvelle version du script est créée en fin de tableau, sans décaler les données.
 */
function loadTable_(ss, name) {
  const wanted = ['uid'].concat(TABLES[name], META);
  let sheet = ss.getSheetByName(name);
  if (!sheet) {
    sheet = ss.insertSheet(name);
    sheet.getRange(1, 1, 1, wanted.length).setValues([wanted]);
    sheet.setFrozenRows(1);
  }
  const width = Math.max(sheet.getLastColumn(), 1);
  const headers = sheet.getRange(1, 1, 1, width).getValues()[0].map(String).filter((h) => h !== '');
  const missing = wanted.filter((h) => headers.indexOf(h) < 0);
  if (missing.length) {
    if (sheet.getMaxColumns() < headers.length + missing.length) {
      sheet.insertColumnsAfter(sheet.getMaxColumns(), headers.length + missing.length - sheet.getMaxColumns());
    }
    sheet.getRange(1, headers.length + 1, 1, missing.length).setValues([missing]);
    missing.forEach((h) => headers.push(h));
  }
  const lastRow = sheet.getLastRow();
  const values = lastRow > 1 ? sheet.getRange(2, 1, lastRow - 1, headers.length).getValues() : [];
  const col = {};
  headers.forEach((h, i) => { col[h] = i; });
  const index = {};
  values.forEach((r, i) => { if (r[0] !== '') index[String(r[0])] = i; });
  return { name: name, sheet: sheet, headers: headers, col: col, values: values, index: index, dirty: false };
}

function saveTable_(t) {
  const n = t.values.length;
  if (n === 0) return;
  const needed = n + 1;
  if (t.sheet.getMaxRows() < needed) t.sheet.insertRowsAfter(t.sheet.getMaxRows(), needed - t.sheet.getMaxRows());
  TEXT_COLUMNS.forEach((h) => {
    if (t.col[h] !== undefined) t.sheet.getRange(2, t.col[h] + 1, n, 1).setNumberFormat('@');
  });
  t.sheet.getRange(2, 1, n, t.headers.length).setValues(t.values);
}

function appendJournal_(ss, rows) {
  let sheet = ss.getSheetByName(JOURNAL);
  if (!sheet) {
    sheet = ss.insertSheet(JOURNAL);
    sheet.getRange(1, 1, 1, JOURNAL_HEADERS.length).setValues([JOURNAL_HEADERS]);
    sheet.setFrozenRows(1);
  }
  const start = sheet.getLastRow() + 1;
  const needed = start + rows.length - 1;
  if (sheet.getMaxRows() < needed) sheet.insertRowsAfter(sheet.getMaxRows(), needed - sheet.getMaxRows());
  sheet.getRange(start, 1, rows.length, JOURNAL_HEADERS.length).setValues(rows);
}

function toObject_(t, r) {
  const o = { uid: String(r[t.col.uid]) };
  TABLES[t.name].forEach((f) => { o[f] = normalize_(r[t.col[f]], f); });
  o.supprime = r[t.col.supprime] === true || r[t.col.supprime] === 'TRUE';
  o.maj_ms = Number(r[t.col.maj_ms] || 0);
  o.appareil = String(r[t.col.appareil] || '');
  o.appareil_id = String(r[t.col.appareil_id] || '');
  o.rev = Number(r[t.col.rev] || 0);
  return o;
}

/** Les données envoyées sont-elles identiques à la ligne existante (pas de vrai conflit) ? */
function sameData_(t, row, data) {
  return TABLES[t.name]
    .filter((f) => f !== 'conflit' && f !== 'conflit_details')
    .every((f) => String(normalize_(row[t.col[f]], f) === '' ? '' : normalize_(row[t.col[f]], f)) ===
      String((data || {})[f] === undefined || (data || {})[f] === null ? '' : data[f]));
}

function parseDetails_(v) {
  if (!v) return [];
  try { const a = JSON.parse(String(v)); return Array.isArray(a) ? a : []; } catch (e) { return []; }
}

/** Description fusionnée : une ligne par version, précédée de son auteur. */
function mergedText_(details) {
  return details.map((d) => '• ' + d.appareil + ' : ' +
    (d.action === 'suppression' ? '(a supprimé)' : (d.description ? d.description : '(sans description)'))).join('\n');
}

/** Remet en texte les dates que Sheets aurait converties malgré tout. */
function normalize_(v, field) {
  if (v instanceof Date) {
    const tz = Session.getScriptTimeZone();
    return Utilities.formatDate(v, tz, field === 'date' ? 'yyyy-MM-dd' : 'yyyy-MM');
  }
  return v;
}

function summary_(tableName, data) {
  if (!data) return '';
  switch (tableName) {
    case 'operations':
      return [data.date, data.type === 'INCOME' ? 'revenu' : 'dépense', data.montant,
        data.sous_categorie || data.categorie || '', data.deja_consomme ? '(déjà consommé)' : '',
        data.brouillon ? '(brouillon)' : ''].join(' ').replace(/\s+/g, ' ').trim();
    case 'budgets':
      return [data.sous_categorie, data.mois, data.plafond, data.description || ''].join(' ').trim();
    default:
      return String(data.nom || '');
  }
}

function json_(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}
