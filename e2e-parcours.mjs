import { writeFileSync } from 'fs';

const BASE = 'http://localhost:8080/api/v1';
const PWD = 'TestE2e#2026';
let failures = 0;
const log = [];

function step(name) {
  return async (fn) => {
    try {
      const r = await fn();
      log.push(`PASS  ${name}`);
      return r;
    } catch (e) {
      failures += 1;
      log.push(`FAIL  ${name} — ${e.message}`);
      throw e;
    }
  };
}

async function json(method, path, body, token) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(BASE + path, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });
  const txt = await res.text();
  let data;
  try { data = JSON.parse(txt); } catch { data = txt; }
  if (!res.ok) {
    const err = new Error(`HTTP ${res.status} ${path} → ${txt}`);
    (err).status = res.status;
    (err).body = data;
    throw err;
  }
  return data;
}

async function post(path, body, token) { return json('POST', path, body, token); }
async function get(path, token) { return json('GET', path, undefined, token); }
async function put(path, body, token) { return json('PUT', path, body, token); }

async function inscribe(email, nom, roles) {
  try {
    return await post('/auth/inscription', { nom, email, motDePasse: PWD, roles });
  } catch (e) {
    if (e.status === 409) return { utilisateur: { id: null, email } };
    throw e;
  }
}

async function login(email) {
  const r = await post('/auth/connexion', { email, motDePasse: PWD });
  return r.token;
}

(async () => {
  const s = step;

  // 1. Inscriptions
  const d1 = await s('inscription donateur')(() => inscribe('yassir.e2e.donateur@example.mr', 'Donateur E2e', []));
  const d2 = await s('inscription représentant')(() => inscribe('yassir.e2e.rep@example.mr', 'Rep E2e', ['REPRESENTANT']));
  const d3 = await s('inscription coordinateur')(() => inscribe('yassir.e2e.coord@example.mr', 'Coord E2e', ['COORDINATEUR']));
  const d4 = await s('inscription admin-cible')(() => inscribe('yassir.e2e.admin@example.mr', 'Admin E2e', []));
  writeFileSync('e2e-ids.json', JSON.stringify({
    adminId: d4.utilisateur?.id,
    donateurId: d1.utilisateur?.id,
    repId: d2.utilisateur?.id,
    coordId: d3.utilisateur?.id,
  }, null, 2));

  const tDonateur = await s('connexion donateur')(() => login('yassir.e2e.donateur@example.mr'));
  const tRep = await s('connexion représentant')(() => login('yassir.e2e.rep@example.mr'));
  const tCoord = await s('connexion coordinateur')(() => login('yassir.e2e.coord@example.mr'));
  const tAdmin = await s('connexion admin-cible')(() => login('yassir.e2e.admin@example.mr'));

  // 2. Structure par le représentant (idempotent : 409 si déjà rattaché)
  let structure;
  try {
    structure = await s('création structure')(() =>
      post('/structures', {
        nom: `École E2E ${Date.now()}`,
        type: 'ECOLE',
        region: 'Rabat-Salé-Kénitra',
        ville: 'Rabat',
        contact: '06 00 00 00 00',
      }, tRep)
    );
  } catch (e) {
    if (e.status !== 409) throw e;
    log.push('PASS  création structure (déjà rattaché — 409 ignoré)');
  }
  const structureId = structure?.id;

  // 3. Validation de la structure par l'ADMIN, puis re-connexion du représentant
  //    (le JWT doit porter l'identifiant de structure rattachée).
  if (structureId) {
    await s('validation structure par ADMIN')(() =>
      put(`/admin/structures/${structureId}/valider`, null, tAdmin)
    );
  }
  // Idempotence : valider aussi les structures déjà créées par les runs précédents.
  try {
    const toutes = await get('/admin/structures', tAdmin);
    for (const st of toutes) {
      if (st.statut !== 'VALIDEE') {
        await put(`/admin/structures/${st.id}/valider`, null, tAdmin).catch(() => {});
      }
    }
  } catch { /* non bloquant */ }
  const tRep2 = await s('re-connexion représentant')(() => login('yassir.e2e.rep@example.mr'));

  // 3. Besoin publié par le représentant (structure doit être validée par ADMIN — rôle ajouté en base après coup)
  const categories = await s('catégories besoins')(() => get('/categories'));
  const catId = categories[0]?.id ?? categories[0]?.categorieId;
  if (!catId) throw new Error('aucune catégorie reçue');

  const besoin = await s('création besoin')(() =>
    post('/besoins', {
      categorieId: catId,
      titre: 'Fournitures scolaires E2E',
      description: 'Cahiers et stylos pour la rentrée',
      quantiteDemandee: 50,
      unite: 'piece',
      priorite: 'HAUTE',
      region: 'Rabat-Salé-Kénitra',
      ville: 'Rabat',
      echeance: '2027-03-31',
    }, tRep2)
  );
  const besoinId = besoin.id;
  await s('publication besoin')(() => post(`/besoins/${besoinId}/publier`, null, tRep2));

  // 4. Don proposé par le donateur (ciblé sur le besoin réel)
  const catDons = await s('catégories dons')(() => get('/dons/categories', tDonateur));
  const catCode = catDons[0].code;
  const don = await s('proposition de don ciblé')(() =>
    post('/dons', {
      categorieCode: catCode,
      quantiteProposee: 20,
      unite: 'piece',
      besoinCibleId: besoinId,
      etatDescriptif: 'Neufs, sous blister',
    }, tDonateur)
  );
  const donId = don.id;

  // 5. Affectation créée par le coordinateur
  const aff = await s('création affectation')(() =>
    post('/affectations', {
      donId,
      besoinId,
      quantite: 12,
    }, tCoord)
  );
  const affectationId = aff.id;

  // 6. Décision d'acceptation — le REPRESENTANT de la structure décide (RM-04),
  //    pas le coordinateur (vérifié : 403 ACCES_REFUSE sinon).
  const dec = await s('décision acceptation (REPRESENTANT)')(() =>
    post(`/affectations/${affectationId}/decision`, {
      decision: 'ACCEPTEE',
      quantiteAcceptee: 12,
      motif: null,
    }, tRep2)
  );

  // 7. Réception partielle par le représentant (8 sur 12 acceptées)
  const rec1 = await s('réception partielle')(() =>
    post(`/affectations/${affectationId}/receptions`, {
      quantiteRecue: 8,
      dateReception: new Date().toISOString(),
      conforme: true,
    }, tRep2)
  );

  // 8. Réception complète (4 restantes)
  const rec2 = await s('réception complète')(() =>
    post(`/affectations/${affectationId}/receptions`, {
      quantiteRecue: 4,
      dateReception: new Date().toISOString(),
      conforme: true,
    }, tRep2)
  );

  // 9. Réception au-delà de l'accepté doit être refusée (garde-fou métier)
  try {
    await post(`/affectations/${affectationId}/receptions`, {
      quantiteRecue: 1,
      dateReception: new Date().toISOString(),
      conforme: true,
    }, tRep2);
    throw new Error('aucune erreur levée pour une réception dépassant l\'accepté');
  } catch (e) {
    if (e.status !== 400 && e.status !== 409 && e.status !== 422) throw e;
    log.push(`PASS  garde-fou réception sur-quantité (HTTP ${e.status})`);
  }

  // 10. Journal d'audit (ADMIN) + indicateurs
  const journal = await s('journal d\'audit ADMIN')(() => get('/audit/evenements', tAdmin));
  const indicateurs = await s('indicateurs F9')(() => get('/audit/indicateurs', tAdmin));

  writeFileSync('e2e-result.json', JSON.stringify({
    structureId, besoinId, donId, affectationId,
    receptionPartielle: rec1, receptionComplete: rec2,
    journalCount: journal.contenu?.length ?? journal.length ?? 0,
    indicateurs,
  }, null, 2));

  console.log(log.join('\n'));
  console.log(`\n${failures === 0 ? 'PARCOURS COMPLET OK' : failures + ' ÉCHEC(S)'}`);
  process.exit(failures === 0 ? 0 : 1);
})();
