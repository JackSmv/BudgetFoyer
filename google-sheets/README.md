# Synchronisation Google Sheets — installation (5 minutes, une fois par foyer)

Tous les téléphones du foyer partagent la même Google Sheet. L'application reste
utilisable **hors ligne** : les saisies sont gardées sur le téléphone puis envoyées
automatiquement dès qu'internet revient.

Chaque foyer a **sa propre feuille** : ses données ne sont jamais mélangées à celles d'un autre foyer.

## 1. Créer la feuille et coller le script

1. Sur un ordinateur, créez une nouvelle Google Sheet (par exemple « Budget Foyer »).
2. Menu **Extensions › Apps Script**.
3. Effacez le contenu de `Code.gs`, collez celui du fichier [`Code.gs`](Code.gs) de ce dossier, puis enregistrez
   (icône disquette). **Rien à modifier dans le code** : la clé secrète est générée automatiquement.

## 2. Publier le script (seule étape que Google impose de faire à la main)

1. **Déployer › Nouveau déploiement**, type **Application Web**.
2. *Exécuter en tant que* : **Moi** ; *Qui a accès* : **Tout le monde**.
3. **Déployer**, puis autorisez l'accès à vos feuilles quand Google le demande
   (« Paramètres avancés › Accéder à … » si un avertissement s'affiche : c'est votre propre script).

> « Tout le monde » signifie que l'URL répond sans compte Google ; les données restent
> protégées par la clé secrète : sans elle, le script refuse toute lecture ou écriture.

## 3. Installer la feuille et connecter les téléphones

1. Revenez sur la feuille et **rechargez la page** : un menu **Budget Foyer** apparaît.
2. **Budget Foyer › Installer / connecter un téléphone** (la première fois, Google redemande l'autorisation).
   Le script crée tous les onglets et leurs colonnes, génère la clé secrète du foyer et affiche un **QR code**.
   Si l'URL du script n'apparaît pas, collez l'URL du déploiement (elle se termine par `/exec`) et touchez
   « Enregistrer l'URL ».
3. Sur chaque téléphone : **Réglages › Synchronisation › Connecter une feuille › Scanner le QR code**, visez le code,
   puis **Enregistrer**. On peut aussi copier le code de connexion et le coller dans le champ URL.
4. Un téléphone déjà connecté peut connecter les autres : **Réglages › Synchronisation › Connecter un autre
   téléphone** affiche le même QR code (ou l'envoie par message).
5. Donnez à chaque téléphone un nom clair (icône crayon à côté de « Cet appareil »).

Le premier téléphone connecté envoie toutes ses données ; les suivants les reçoivent.
Les catégories et intitulés par défaut sont reconnus comme identiques sur tous les téléphones.

Le menu peut être relancé à tout moment : il ne change pas la clé (les téléphones déjà connectés continuent
de fonctionner) et ajoute les colonnes manquantes après une mise à jour du script.

> Feuille installée avant ce menu : la clé écrite dans `const SECRET = '…'` reste valable et prioritaire.

> **Appli compilée avec une connexion intégrée** (`budget.syncUrl` / `budget.syncSecret` dans `local.properties`) :
> elle se connecte d'office à **cette** feuille. Pour un autre foyer, compilez sans ces deux lignes (ou changez la
> connexion dans Réglages) : sinon il écrirait dans votre feuille.

## Contenu de la feuille

| Onglet | Contenu |
|---|---|
| `operations` | Dépenses et revenus (date, mois budgétaire, montant, catégorie, intitulé, payé par, déjà consommé, note) |
| `budgets` | Plafonds par intitulé et par mois |
| `plafonds_sections` | Plafond de chaque section de Budgets (épargnes, charges fixes, charges variables) par mois : montant fixe ou % des revenus |
| `projets` | Projets du foyer : nom, montant total (`objectif`), note, terminé ou non |
| `projets_mouvements` | Registre de chaque projet : financements (`FUNDING`, pris sur une épargne `epargne_uid` ou une autre `source`) et dépenses (`EXPENSE`) |
| `categories`, `sous_categories`, `membres` | Catalogue du foyer (`epargne` : catégorie ou intitulé d'épargne) |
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
