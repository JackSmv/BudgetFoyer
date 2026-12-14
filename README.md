# Budget Foyer

Application Android de gestion du budget d'un foyer (Kotlin, Jetpack Compose, Room).
Devise par défaut : Ariary (MGA). Thème bleu poussiéreux et jaune.

## Organisation des dépenses
Trois niveaux :
- **Type** : Charges fixes / Charges variables
- **Catégorie** : ex. Transport
- **Sous-catégorie (intitulé)** : ex. Essence moto, Vidange moto, Frais bus…

Les budgets se fixent par sous-catégorie ; le total d'une catégorie est la somme de ses intitulés.
Tout est modifiable dans *Réglages* (on peut déplacer un intitulé d'une catégorie à une autre).

## « Déjà consommé »
Chaque opération a une **date** et un **mois budgétaire**.
- Un salaire reçu en avance (à partir du *jour de paie* défini dans les réglages, 25 par défaut) est imputé au **mois suivant**.
- Une dépense faite avec ce salaire avant le 1er du mois est marquée **« Déjà consommé »** : elle est imputée au mois suivant
  et **déduite de son salaire**.

Pour chaque mois, l'application affiche : Revenus − Déjà consommé = **Revenus nets disponibles**, puis ce qui reste à répartir
dans les budgets (« Reste à affecter »).

## Écrans
- **Accueil** : solde, revenus/dépenses, déjà consommé, avancement des budgets, charges fixes vs variables,
  % des dépenses par catégorie (anneau) et par sous-catégorie (barres), dernières opérations.
  L'icône **œil** de la carte du solde masque / affiche tous ses montants (choix gardé sur le téléphone).
  Dans l'anneau, toucher une catégorie affiche son **montant** au centre (le % est déjà dans la légende).
- **Opérations** : liste du mois groupée par jour, ou **par catégorie** (total et % de chaque catégorie) ;
  filtres par type (dépenses, revenus, déjà consommé) et **par catégorie** (ou « Sans catégorie ») ;
  **recherche** (icône 🔍) dans l'intitulé, la catégorie, la description, le membre, l'appareil ou le montant
  (« 30000 » ou « 30 000 », sans tenir compte des accents ni des majuscules), dans le mois affiché ou dans **tous les mois**.
- **Nouvelle opération** : choisir Dépense ou Revenu, puis **Charges fixes ou Charges variables**, puis l'**intitulé**
  dans un **menu déroulant** : intitulés rangés sous leur catégorie (icône et couleur), recherche en tapant
  (sans accents ni majuscules). La catégorie est sélectionnée automatiquement et rappelée sous le champ.
  Une catégorie sans intitulé se choisit telle quelle.
  **Brouillons** : une opération peut être enregistrée en brouillon ; elle apparaît en tête de liste (tous mois
  confondus) avec Modifier, Supprimer et Comptabiliser, et n'entre ni dans les totaux ni dans les budgets avant d'être comptabilisée.
  **Supprimer une opération** : glisser la ligne vers la gauche, ou bouton « Supprimer l'opération » (et icône 🗑) dans
  l'écran de modification ; une confirmation est toujours demandée.
  Chaque opération peut recevoir une **description** (plusieurs lignes), affichée sous son libellé.
  À l'enregistrement d'une dépense, une **alerte** prévient si le budget de l'intitulé est presque atteint
  (≥ 80 %), atteint ou dépassé (« Enregistrer quand même » ou « Modifier »).
- **Budgets** : plafonds par intitulé, avec une **description** facultative ; reprise du mois précédent en un clic (tout, par catégorie ou par intitulé).
  - Section **Revenus** (au-dessus des charges fixes) : ce qui a été reçu ce mois-ci par intitulé de revenu, avec ses
    opérations (toucher pour les modifier) ; **Saisir** enregistre un revenu (montant, date, description) directement
    comme opération du mois affiché. Une date du mois précédent = salaire anticipé, compté dans le mois affiché.
  - **Ordre des budgets alloués** : A → Z, « Moins de reste » (dépassés et presque épuisés d'abord), « Plus de reste »
    ou « Échéance » (la plus proche d'abord, sans échéance à la fin ; chaque catégorie affiche sa prochaine échéance),
    pour les catégories et leurs intitulés ; un bouton de tri par section (charges fixes, charges variables), réglable
    séparément (choix gardé sur le téléphone ; les non alloués restent alphabétiques).
  - **Date d'échéance** (facultative, dans *Allocation*) : badge sur l'intitulé (payé, bientôt, en retard) ; reprise du
    mois précédent = même jour du mois suivant. **Rappels** : une notification par jour (dès 8 h) liste les budgets à
    échéance dans les N jours (Réglages › Rappels d'échéance : le jour même, 1, 3 ou 7 jours avant) dont les dépenses
    n'atteignent pas encore le plafond, et ceux en retard depuis moins d'une semaine. Toucher la notification ouvre Budgets.
- **Vue globale** : « Tous les mois » (flux mensuels, cumul) ou « Par mois » : bilan complet du mois choisi
  (flux jour par jour avec solde cumulé, revenus − déjà consommé − dépenses, budgets, détail par catégorie, opérations).
- **Analyses** : évolution mensuelle d'une catégorie ou sous-catégorie (dépenses, revenus), ou d'une épargne sur 3, 6, 12 mois ou tout, moyenne, répartition.
- Sur toutes les pages : **cloche** des échéances à côté de Réglages (pastille rouge = nombre d'échéances en retard ou
  dans la fenêtre de rappel) ; elle ouvre la liste des budgets à échéance non payés (en retard, bientôt, plus tard sur
  31 jours) ; toucher une ligne (ou la notification) ouvre Budgets sur son mois, déplie la catégorie et fait défiler
  jusqu'à l'intitulé, mis en surbrillance quelques secondes.
- Sur toutes les pages : bouton **Réglages** en haut et barre de navigation en bas (masquée pendant la saisie au clavier).
- **Réglages** (icône ⚙ sur l'accueil) : synchronisation Google Sheets, nom de l'appareil, devise, jour de paie,
  membres du foyer, catégories et sous-catégories.

## Épargnes
Chaque épargne est suivie **séparément** : elle a ses propres allocations, dépenses et solde ; les épargnes ne sont
jamais additionnées entre elles.
- **Déclarer une épargne** : Réglages › sous-catégorie (dépenses) › case **« C'est une épargne »** (badge « Épargne »).
  Synchronisée (colonne `epargne` de `sous_categories`).
- **Allouer** : une opération sur l'intitulé d'épargne (ex. « Épargne » 50 000 Ar). Elle est **déduite du solde du mois
  dès qu'elle est faite** (c'est une dépense du mois) et s'ajoute au solde de l'épargne. Étiquette « → Épargne ».
- **Dépenser une épargne** : dans la saisie d'une dépense, activer **« Payée avec une épargne »** et choisir l'épargne
  (son solde avant / après est affiché, en rouge s'il devient négatif). La dépense est **déduite de cette épargne
  seulement** : elle n'entre ni dans le solde ni dans les dépenses ni dans les budgets du mois (pas d'alerte de plafond).
  Étiquette « Payée par : … ». Choisir un intitulé d'épargne comme intitulé = virement d'une épargne à une autre.
  Synchronisé (colonnes `epargne_uid` / `epargne` de `operations`).
- **Solde d'une épargne** = total alloué − total dépensé.
- **Affichages** :
  - **Accueil** (carte du haut) : uniquement le **solde de chaque épargne** à la fin du mois affiché ;
  - **Vue globale › Tous les mois** : section **« Cumul des épargnes »** sous « Cumul » : pour chaque épargne, solde,
    total alloué, total dépensé et, au choix, son évolution mois par mois (alloué, dépensé, courbe du solde) ;
  - **Vue globale › Par mois** : section **« Épargnes »** sous « Revenus » : pour chaque épargne, alloué et dépensé
    ce mois-ci, et solde à la fin du mois ;
  - **Analyses › Épargnes** (après « Revenus ») : choix d'**une** épargne ; solde actuel, alloué et dépensé sur la
    période (3/6/12 mois ou tout), graphique alloué / dépensé avec courbe du solde, et ce que l'épargne a payé, par catégorie.

## Icônes et couleurs
- **Icônes** : chaque catégorie a une icône (35 au choix dans Réglages › catégorie), synchronisée (colonne `icone`).
  **Toutes ses sous-catégories reprennent cette icône**, dans leur variante de couleur. Les icônes apparaissent dans
  les opérations, la saisie, les filtres, les budgets, la vue globale, l'accueil et les Réglages.
  Les 13 catégories d'origine reçoivent une icône par défaut (maison, repas, voiture…).
- **Catégories** : couleur choisie dans Réglages › catégorie, parmi 18 teintes bien distinctes. Elle est
  **synchronisée** sur tous les téléphones (colonne `couleur`) et utilisée partout (graphiques, listes, budgets).
  Un point blanc signale une couleur déjà prise par une autre catégorie, dont le nom est indiqué.
- **Sous-catégories** (couleur non réglable) : variante automatique de la couleur de leur catégorie, nettement
  différente pour chaque intitulé (plus sombre / plus claire, teinte décalée), visible dans les Réglages, la saisie,
  les budgets, la vue globale et les analyses. « Non précisé » et « Sans catégorie » sont en gris.

## Données partagées (Google Sheets) et hors ligne
Les données sont d'abord enregistrées sur le téléphone (fonctionne sans internet), puis synchronisées avec une
Google Sheet commune à tout le foyer via un petit script Apps Script. Chaque modification porte la date et le nom
de l'appareil qui l'a faite ; l'onglet `journal` de la feuille en garde l'historique.
Installation (une feuille par foyer, menu **Budget Foyer** dans la feuille, connexion des téléphones par QR code) :
[google-sheets/README.md](google-sheets/README.md).

### Conflits
Il y a **conflit** quand une opération ou un budget est modifié sur un téléphone alors qu'un autre téléphone l'avait
déjà modifié de son côté, sans synchronisation entre les deux (chacun hors ligne, par exemple). Chaque téléphone
envoie le numéro de version (`rev`) qu'il connaissait ; si la feuille a reçu entre-temps une autre version, le script
**fusionne** au lieu d'écraser :
- les **montants sont additionnés** (montant de l'opération, ou plafond du budget) ;
- les **descriptions sont réunies**, une ligne par version, précédée de son auteur
  (`• Hubby NP : Marché` / `• Wifey NP : Épicerie`) ;
- la ligne reçoit le badge **« Conflit »** (« Conflit ×2 », ×3… si d'autres versions arrivent avant rectification :
  chaque nouvelle version s'ajoute à la somme et aux descriptions) ;
- une suppression faite d'un côté pendant qu'une modification est faite de l'autre ne supprime pas la ligne :
  elle est gardée, en conflit, avec la mention « (a supprimé) ».

**Rectifier** : ouvrir la ligne (opération, ou intitulé dans Budgets). Une carte liste chaque version (appareil,
heure, montant, description) : « Garder » reprend le montant et la description d'une version, « Garder les valeurs
actuelles (résolu) » conserve la somme ou une correction faite à la main. Enregistrer retire le badge sur tous les
téléphones ; pour une ligne qui ne devait pas exister, la supprimer.

Les catégories, intitulés et membres ne sont pas fusionnés : la modification la plus récente gagne. Il en va de
même pour une modification envoyée sans numéro de version connu (ancienne version de l'appli).

### Champs synchronisés

Source : `google-sheets/Code.gs` et `app/src/main/java/com/foyer/budget/sync/SyncEngine.kt`.

#### Réglages : ce qui est partagé ou non

| Section des Réglages | Synchronisé ? | Où ça va / remarque |
|---|---|---|
| Catégories (nom, type, couleur, ordre) | ✅ Oui | Onglet `categories` |
| Sous-catégories (intitulés) | ✅ Oui | Onglet `sous_categories` |
| Membres du foyer | ✅ Oui | Onglet `membres` |
| Devise (Ar / € / $) | ❌ Non | Reste sur le téléphone. Seul l'affichage change : les montants sont envoyés sans devise. |
| Jour d'arrivée du salaire | ❌ Non | Reste sur le téléphone. Il ne fait que proposer le mois budgétaire d'une nouvelle saisie ; le mois retenu, lui, est synchronisé. |
| Nom de l'appareil | ⚠️ Pas comme réglage | Joint à chaque modification (colonne `appareil` et onglet `journal`), mais non partagé comme paramètre. |
| URL du script et clé secrète | ❌ Non | Intégrées à l'appli au moment de la compilation (`local.properties`, voir plus bas) : une nouvelle installation se connecte seule. Sinon, à saisir sur chaque téléphone |
| Rappels d'échéance, ordre des budgets, montants masqués | ❌ Non | Propres à chaque téléphone |
| Curseur de synchronisation, file d'attente | ❌ Non | Fonctionnement interne |

#### Onglet `categories`

| Colonne | Contenu | Exemple |
|---|---|---|
| `uid` | Identifiant commun à tous les téléphones | `seed-cat-3` |
| `nom` | Nom de la catégorie | Transport |
| `type` | `FIXED` (charges fixes), `VARIABLE` (charges variables) ou `INCOME` (revenus) | FIXED |
| `couleur` | Couleur ARGB, sous forme de nombre | 4287607753 |
| `ordre` | Position dans les listes | 2 |
| `icone` | Icône de la catégorie, reprise par ses sous-catégories | car |

#### Onglet `sous_categories`

| Colonne | Contenu | Exemple |
|---|---|---|
| `uid` | Identifiant de l'intitulé | `seed-sub-8` |
| `categorie_uid` | Catégorie parente (lien utilisé par l'appli) | `seed-cat-3` |
| `categorie` | Nom de la catégorie, pour la lecture seulement | Transport |
| `nom` | Intitulé | Essence moto |
| `ordre` | Position dans la catégorie | 1 |
| `epargne` | `TRUE` si l'intitulé est une épargne (case des Réglages) | FALSE |

#### Onglet `membres`

| Colonne | Contenu | Exemple |
|---|---|---|
| `uid` | Identifiant du membre | `e4073a9a…` |
| `nom` | Prénom | Nasolo |

#### Onglet `operations` (dépenses et revenus)

| Colonne | Contenu | Exemple |
|---|---|---|
| `uid` | Identifiant de l'opération | `618df02c…` |
| `date` | Date réelle de l'opération | 2026-11-28 |
| `mois_budgetaire` | Mois sur lequel elle est imputée | 2026-12 |
| `type` | `EXPENSE` (dépense) ou `INCOME` (revenu) | EXPENSE |
| `montant` | En unités, pas en centimes | 25000 |
| `categorie_uid` / `categorie` | Lien vers la catégorie / son nom pour la lecture | `seed-cat-2` / Alimentation |
| `sous_categorie_uid` / `sous_categorie` | Lien vers l'intitulé / son nom | `seed-sub-4` / Repas journalier |
| `membre_uid` / `membre` | Qui a payé (peut être vide) | … / Nasolo |
| `deja_consomme` | Dépense payée avec le salaire anticipé | TRUE |
| `note` | Description libre (plusieurs lignes) ; après un conflit, descriptions réunies avec leurs auteurs | Augmentation |
| `brouillon` | `TRUE` si l'opération est un brouillon (non comptabilisé, hors totaux et budgets) | FALSE |
| `epargne_uid` / `epargne` | Épargne qui a payé cette dépense (vide sinon) : déduite de l'épargne, pas du solde du mois | `seed-sub-20` / Épargne |
| `conflit` | Nombre de conflits fusionnés non rectifiés (0 = aucun) ; badge « Conflit » dans l'appli | 1 |
| `conflit_details` | Versions en conflit, en JSON (appareil, heure, montant, description ou suppression) | `[{"appareil":"Wifey NP",…}]` |

#### Onglet `budgets` (plafonds)

| Colonne | Contenu | Exemple |
|---|---|---|
| `uid` | Identifiant de l'intitulé suivi du mois | `seed-sub-8_2026-12` |
| `sous_categorie_uid` / `sous_categorie` | Lien vers l'intitulé / son nom | `seed-sub-8` / Essence moto |
| `mois` | Mois du plafond | 2026-12 |
| `plafond` | Montant maximum, en unités ; après un conflit, somme des plafonds | 90000 |
| `description` | Description libre du budget | Plein + vidange |
| `prix_unitaire` / `quantite` | Budget saisi en quantité (prix unitaire × quantité = plafond) | 2500 / 30 |
| `echeance` | Date d'échéance du paiement (rappels), vide si aucune | 2026-12-05 |
| `conflit` / `conflit_details` | Comme pour les opérations | 0 / *(vide)* |

#### Colonnes de suivi, ajoutées à chacun des 5 onglets ci-dessus

| Colonne | Contenu |
|---|---|
| `supprime` | `TRUE` si l'élément a été supprimé. La ligne est gardée pour l'historique et pour prévenir les autres téléphones. |
| `maj_ms` | Heure de la modification en millisecondes (départage les modifications des catégories, intitulés et membres : la plus récente gagne). |
| `modifie_le` | La même heure, lisible |
| `appareil` | Nom du téléphone qui a fait la modification |
| `appareil_id` | Identifiant technique de ce téléphone |
| `rev` | Numéro d'ordre attribué par le script : chaque téléphone ne reçoit que les nouveautés, et sait quelle version il modifie (détection des conflits) |

#### Onglet `journal` (traçabilité, ajout seulement)

| Colonne | Contenu | Exemple |
|---|---|---|
| `horodatage` | Moment de la réception par la feuille | 12/12/2026 12:27 |
| `appareil` / `appareil_id` | Téléphone auteur | Téléphone de Conjoint(e) |
| `onglet` | Table concernée | operations |
| `uid` | Élément concerné | `b-new-1` |
| `action` | création, modification, suppression, « conflit : … » (fusion), ou « ignorée » quand une version plus récente existait déjà | modification |
| `detail` | Résumé lisible | 2026-11-26 revenu 1950000 Salaire 1 |

Les colonnes de noms (`categorie`, `sous_categorie`, `membre`) ne servent qu'à rendre la feuille lisible. En réception, l'appli se fie uniquement aux colonnes `…_uid`.

## Structure
```
app/src/main/java/com/foyer/budget/
├── data/            Entités Room, DAO, base (migrations), MonthSummary (calculs), BudgetRepository, SettingsStore
├── sync/            Synchronisation Google Sheets (moteur, appel HTTP, tâche WorkManager)
└── ui/
    ├── dashboard/   Accueil
    ├── transactions/ Liste + saisie
    ├── budgets/     Plafonds mensuels
    ├── history/     Vue globale + détail d'un mois
    ├── analytics/   Graphiques par catégorie / sous-catégorie
    ├── settings/    Réglages
    ├── components/  Composants partagés (graphiques, cartes, formatage des montants)
    └── theme/
```

## Lancer
Connexion automatique à la Google Sheet du foyer : dans `local.properties` (non versionné), renseigner
```
budget.syncUrl=https://script.google.com/macros/s/…/exec
budget.syncSecret=la-clé-secrète
```
puis recompiler : à la première ouverture, l'appli se connecte seule à la feuille et récupère les données (seulement
si la connexion n'a jamais été réglée sur ce téléphone ; une modification ou déconnexion manuelle est conservée).

Ouvrir le dossier dans Android Studio puis *Run*. En ligne de commande : `./gradlew assembleDebug`, tests : `./gradlew testDebugUnitTest`.
Script de synchronisation : `google-sheets/Code.gs` (tests : `node google-sheets/test/test.js`).
