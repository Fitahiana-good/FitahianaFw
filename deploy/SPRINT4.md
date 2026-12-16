# Sprint 4 — consultations, paramètres et ordonnances

Le médecin ouvre **Consultation**, choisit le patient et l'établissement, renseigne la date/heure et les quatre mesures, puis ajoute les lignes d'ordonnance. Le médecin enregistré est celui de la session : les identifiants de médecin envoyés par le formulaire sont ignorés. La page de résultat présente les détails ; la fiche patient liste l'historique.

## Tables et migration

```mermaid
erDiagram
  utilisateur ||--o| patient : compte
  utilisateur ||--o| medecin : compte
  patient ||--o{ consultation_mere : consulte
  medecin ||--o{ consultation_mere : realise
  etablissement ||--o{ consultation_mere : accueille
  consultation_mere ||--|{ consultation_fille : mesures
  parametre ||--o{ consultation_fille : definit
  consultation_mere ||--|| ordonnance_mere : ordonnance
  ordonnance_mere ||--o{ ordonnance_fille : lignes
  medicament ||--o{ ordonnance_fille : prescrit
```

| Table | Informations |
| --- | --- |
| `medecin` | Compte utilisateur unique, spécialité (initialement « Non renseignée ») |
| `etablissement` | Nom et adresse |
| `parametre` | Code, libellé, unité : pouls/bpm, température/°C, tension/mmHg, poids/kg |
| `medicament` | Libellé unique |
| `consultation_mere` | Patient, médecin, établissement, date et heure |
| `consultation_fille` | Consultation, paramètre et valeur ; un paramètre ne peut pas être répété |
| `ordonnance_mere` | Une ordonnance par consultation |
| `ordonnance_fille` | Médicament, posologie et nombre de jours |

Les entités et repositories correspondants sont dans `Sante/src/main/java/sante/model` et `repository`. `ConsultationService` valide les références et les valeurs, puis le repository insère les quatre tables de consultation/ordonnance dans une seule transaction. Une erreur sur une ligne annule toutes les insertions.

`schema.sql` ajoute les tables sans effacer les données existantes. Les rôles et les quatre paramètres sont insérés seulement s'ils manquent. Au démarrage, les comptes médecins existants et celui du bootstrap reçoivent une ligne `medecin` sans duplication.

Deux identifiants sont distingués : `patient.id` est utilisé dans les tables et le formulaire ; `patient.utilisateur_id` reste l'identifiant de l'API et des QR existants. Ainsi `/patient/{id}`, `getAll()` et `findById?id=` gardent leurs identifiants. La lecture des fiches utilise désormais `PatientRepository`, qui joint le patient et son compte.

Les quatre mesures sont obligatoires. Le pouls est un entier positif, la température et le poids des nombres positifs avec trois décimales au plus, et la tension utilise deux nombres séparés par `/`. Ces contrôles concernent le format des données, sans interprétation clinique. Une ordonnance peut être vide ; une ligne partielle est refusée. Maximum 50 lignes, posologie de 500 caractères, durée entière de 1 à 3650 jours.

Les consultations sont consultables, sans modification ni suppression dans ce sprint. Un patient avec historique et un médicament prescrit ne peuvent pas être supprimés. Le libellé d'un médicament reste modifiable ; les détails affichent son libellé actuel.

## Pages Java

| Route relative à `/Sante` | Fonction |
| --- | --- |
| `GET /consultations/create` | `showConsultationForm` et listes des patients, établissements, paramètres et médicaments |
| `POST /consultations/save` | `ConsultationFormDto`, binding des lignes, validation et insertion |
| `GET /consultations/detail?id=…` | Détail des paramètres et de l'ordonnance |
| `GET /patients/detail?id=…` | Fiche, QR et composant de liste des consultations |
| `/medicaments`, `/medicaments/detail?id=…` | Liste et détail des médicaments |
| `/medicaments/create`, `/medicaments/edit?id=…` | Formulaire avec `MedicamentFormDto` |
| `POST /medicaments/save`, `POST /medicaments/delete` | Création, modification et suppression contrôlée |
| `/etablissements`, `/etablissements/create`, `POST /etablissements/save` | Liste et ajout des établissements |

Toutes ces routes sont réservées au médecin ; les POST exigent le jeton CSRF existant. Créer un établissement et les médicaments nécessaires avant la première consultation : ces catalogues ne contiennent pas de données fictives. Le formulaire conserve les valeurs après une erreur et permet d'ajouter/retirer les prescriptions avec `/assets/consultation.js`.

## Portail PHP et droits d'accès

Le portail PHP existant est conservé. Le dépôt n'a pas d'application Vite : `VITE_USE_MOCK` ne s'applique pas et aucune réponse simulée n'est utilisée. Les composants `PatientPortal/views/consultations.php` et `consultation.php` affichent les réponses de l'API Java réelle via cURL.

Les anciens QR ouvrent toujours `/patient/{id}`. La page demande maintenant une connexion avec le même compte que Java. Un médecin peut lire les fiches ; un patient ne peut lire que la sienne. `/patient/{id}/consultation/{consultationId}` charge une consultation appartenant au patient demandé.

La clé de service reste côté PHP. Pour lire les données cliniques, Java exige aussi un jeton opaque `X-Sante-Session`, émis après vérification des identifiants. PHP conserve ce jeton dans sa session, jamais dans le HTML ou les URL. Les sessions durent 30 minutes, sont révocables à la déconnexion et sont invalidées par un redémarrage Java. Java vérifie à chaque requête le compte actuel, son identifiant et son rôle.

Les pages utilisent des cookies HttpOnly/SameSite, une protection CSRF pour connexion/déconnexion, `Cache-Control: no-store` et l'échappement HTML. PHP ne conserve pas le mot de passe. La configuration HTTPS suit les consignes de déploiement existantes.

## Contrat de l'API

Toutes les routes demandent `Authorization: Bearer <SANTE_API_TOKEN>`. Les lectures cliniques demandent en plus `X-Sante-Session: <token>`. Les sessions du navigateur Java et du portail PHP sont distinctes.

| Méthode et route relative à `/Sante` | Résultat |
| --- | --- |
| `POST /api/auth/login` | Formulaire URL-encodé `email`, `password` ; réponse `{token, expiresAt}` |
| `POST /api/auth/logout` | Révoque `X-Sante-Session` |
| `GET /api/patients/getAll` | Liste inchangée `{id, nom, email}`, sans historique : aucun changement pour RabbitMQ/QR |
| `GET /api/patients/findById?id=…` | Identité et consultations triées de la plus récente à la plus ancienne |
| `GET /api/patients/consultations?id=…` | Liste des consultations du même patient |
| `GET /api/consultations/getConsultationDetails?id=…&patientId=…` | Détail appartenant au patient de compte `patientId` |

Exemple de `findById` :

```json
{
  "id": 2,
  "nom": "Patient de test",
  "email": "patient@example.test",
  "consultations": [{
    "id": 1,
    "dateHeure": "2026-12-16T10:30",
    "medecin": {"id": 1, "utilisateurId": 1, "nom": "Docteur", "specialite": "Non renseignée"},
    "etablissement": {"id": 1, "nom": "Clinique", "adresse": "Adresse"}
  }]
}
```

Le détail contient `id`, `dateHeure`, `patient: {id, nom, email}`, `medecin`, `etablissement`, `parametres: [{parametreId, code, libelle, unite, valeur}]` et `ordonnance: {id, lignes: [{id, medicament: {id, libelle}, posologie, nombreJours}]}`. Aucun mot de passe ni hash n'est sérialisé.

Les dates représentent l'heure locale de consultation saisie par le médecin, sans conversion implicite en UTC. Statuts : 400 pour des identifiants/données invalides, 401 pour une authentification absente/expirée, 403 pour un autre patient, 404 pour un élément absent ou une consultation qui ne correspond pas au patient, 405 pour une mauvaise méthode.

## Déploiement et vérifications

Conserver la configuration Tomcat, RabbitMQ et CDN du [Sprint 3](SPRINT3.md), lancer `mvn verify`, puis déployer `Sante/target/Sante.war` et redémarrer Tomcat.

Dans l'environnement du processus PHP/Apache :

```sh
export SANTE_API_BASE_URL='http://127.0.0.1:8080/Sante'
# Définir SANTE_API_TOKEN avec la même valeur que Tomcat.
php -S 127.0.0.1:7777 -t PatientPortal/public PatientPortal/public/router.php
```

Avec Apache, conserver le VirtualHost du Sprint 2 et transmettre les deux variables à PHP. `SANTE_PHP_SESSION_PATH` peut désigner un répertoire de sessions accessible en écriture ; sinon PHP utilise sa configuration habituelle.

Test complet avec Tomcat et PHP 8+ / cURL :

```sh
TOMCAT_HOME='/chemin/vers/apache-tomcat-11' \
PHP='/chemin/vers/php' python3 Sante/tests/sprint4_smoke.py
```

Ce test utilise une base, un Tomcat et un serveur PHP isolés, sur des ports temporaires. Il vérifie les catalogues, le formulaire multilignes, les validations, le médecin de session, les API, le portail réel, les refus entre patients, les CSRF, la déconnexion et la conservation des données après redémarrage. Les tests Maven couvrent aussi le rollback d'une erreur sur la dernière prescription, la migration idempotente, l'expiration/révocation des sessions et la conservation des références historiques.

Les scripts des Sprints 2 et 3 restent utilisables. Celui du Sprint 2 est adapté à la connexion PHP et au contrat enrichi de `findById`.
