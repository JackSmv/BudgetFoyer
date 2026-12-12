# Synchronisation Google Sheets — installation (10 minutes, une seule fois)

Tous les téléphones du foyer partagent la même Google Sheet. L'application reste
utilisable **hors ligne** : les saisies sont gardées sur le téléphone puis envoyées
automatiquement dès qu'internet revient.

## 1. Créer la feuille et le script

1. Sur un ordinateur, créez une nouvelle Google Sheet (par exemple « Budget Foyer »).
2. Menu **Extensions › Apps Script**.
3. Effacez le contenu de `Code.gs` et collez celui du fichier [`Code.gs`](Code.gs) de ce dossier.
4. Ligne `const SECRET = 'CHANGEZ-MOI';` : remplacez `CHANGEZ-MOI` par une phrase
   secrète de votre choix (longue, sans la partager en dehors du foyer).
5. Enregistrez (icône disquette).

## 2. Publier le script

1. **Déployer › Nouveau déploiement**, type **Application Web**.
2. *Exécuter en tant que* : **Moi** ; *Qui a accès* : **Tout le monde**.
3. **Déployer**, puis autorisez l'accès à vos feuilles quand Google le demande
   (« Paramètres avancés › Accéder à … » si un avertissement s'affiche : c'est votre propre script).
4. Copiez l'**URL de l'application Web** (elle se termine par `/exec`).

> « Tout le monde » signifie que l'URL répond sans compte Google ; les données restent
> protégées par la clé secrète : sans elle, le script refuse toute lecture ou écriture.

## 3. Connecter chaque téléphone

Dans l'application : **Réglages › Synchronisation Google Sheets › Connecter une feuille**,
collez l'URL et la clé secrète. Faites de même sur chaque téléphone, et donnez à chacun
un nom clair (icône crayon à côté de « Cet appareil »), par exemple « Téléphone de Nasolo ».

Le premier téléphone connecté envoie toutes ses données ; les suivants les reçoivent.
Les catégories et intitulés par défaut sont reconnus comme identiques sur tous les téléphones.

## Contenu de la feuille

| Onglet | Contenu |
|---|---|
| `operations` | Dépenses et revenus (date, mois budgétaire, montant, catégorie, intitulé, payé par, déjà consommé, note) |
| `budgets` | Plafonds par intitulé et par mois |
| `categories`, `sous_categories`, `membres` | Catalogue du foyer |
| `journal` | **Traçabilité** : date, appareil, onglet, action (création, modification, suppression, ignorée) et résumé |

Chaque ligne indique aussi `modifie_le` et `appareil` : la dernière modification et
le téléphone qui l'a faite. Une ligne supprimée reste dans la feuille avec `supprime = TRUE`
(pour l'historique et pour prévenir les autres téléphones).

**Ne modifiez pas la feuille à la main** : passez par l'application, sinon les changements
ne sont pas diffusés aux téléphones.

## Règles de synchronisation

- Envoi automatique quelques secondes après chaque saisie, et toutes les 15 minutes environ
  pour recevoir les changements des autres (bouton « Synchroniser » pour forcer).
- Conflit (la même opération modifiée sur deux téléphones avant synchronisation) :
  **la modification la plus récente gagne** ; l'autre est notée « ignorée » dans le journal.
- Les heures viennent des téléphones : gardez-les à l'heure automatique.

## Mettre à jour le script

Après avoir modifié `Code.gs` : **Déployer › Gérer les déploiements › Modifier (crayon) ›
Version : Nouvelle version › Déployer**. L'URL ne change pas.

## Tester sans compte Google (développeurs)

```bash
cd google-sheets/test
node test.js                     # tests du script
node server.js 8787 ma-cle       # exécute Code.gs en local
adb reverse tcp:8787 tcp:8787    # le téléphone branché accède au PC
```
Dans l'application : URL `http://127.0.0.1:8787/exec`, clé `ma-cle`.
