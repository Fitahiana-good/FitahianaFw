# Santé — Sprint 1

Application Java 17 / Jakarta Servlet 6 et JSP utilisant le mini framework FitahianaFw du dépôt : `@Controller`, `@UrlMapping`, binding des DTO et `ModelView`. Le framework prend aussi en charge `ModelView.redirect("/chemin")` pour rediriger après une soumission.

## Fonctionnalités

- Connexion par mail et mot de passe ; session contenant `email` et `role`, renouvelée à la connexion ; déconnexion par POST.
- Médecin : informations personnelles, liste, création, détails, modification et suppression de patients.
- Patient : consultation de son nom et de son mail. Les routes patients sont réservées au médecin, y compris les POST directs.
- Validation côté serveur, mails normalisés et uniques, mots de passe hachés par PBKDF2-HMAC-SHA256 (600 000 itérations, sel aléatoire), formulaires protégés par un jeton CSRF et affichage HTML échappé.
- Une modification avec un mot de passe vide conserve l'ancien mot de passe. Aucun mot de passe ni hash n'est affiché dans les pages.

## Base de données

H2 embarquée via JDBC ; le schéma `src/main/resources/schema.sql` est appliqué au démarrage sans effacer les données.

- `role` : `id`, `nom` (`medecin`, `patient`).
- `utilisateur` : `id`, `nom`, `email` unique, `password_hash`, `role_id`.
- `patient` : `id`, `utilisateur_id` unique. Le nom, le mail et le mot de passe sont stockés dans `utilisateur`.

La création d'un patient et de son compte est transactionnelle. La suppression du compte patient supprime aussi sa ligne `patient`. Le CRUD patient ne peut pas modifier ou supprimer les médecins.

## Compiler et tester

Depuis la racine du dépôt, avec Maven 3.9+ et Java 17+ :

```sh
mvn verify
```

Le WAR produit est `Sante/target/Sante.war`. L'application de démonstration `TestFitahianaFw` reste disponible dans son propre module.

## Démarrer

Configurer ces variables **dans l'environnement du processus Tomcat** avant son démarrage :

```sh
export SANTE_DB_URL='jdbc:h2:file:/chemin/absolu/vers/donnees/sante'
export SANTE_DB_USER='sa'
# Définir SANTE_DB_PASSWORD avec un secret local.
export SANTE_ADMIN_EMAIL='medecin@example.test'
export SANTE_ADMIN_NOM='Docteur'
# Définir SANTE_ADMIN_PASSWORD avec un secret local de 12 à 128 caractères.
```

Le répertoire de données doit exister et être accessible en écriture par Tomcat. `SANTE_DB_URL` est obligatoire ; `SANTE_DB_USER` vaut `sa` par défaut et `SANTE_DB_PASSWORD` est vide par défaut pour le développement local.

Au premier démarrage, si `utilisateur` est vide, `SANTE_ADMIN_EMAIL` et `SANTE_ADMIN_PASSWORD` créent le médecin initial. Ces deux variables sont nécessaires pour disposer du premier compte ; il n'y a pas de mot de passe prédéfini. Après création, retirer le secret de bootstrap de l'environnement. Les redémarrages ne changent pas les comptes existants.

Copier le WAR dans `webapps/` de Tomcat 10.1+ ou 11, puis démarrer Tomcat. Ouvrir `http://localhost:8080/Sante/login`. Se connecter comme médecin et créer un patient pour tester le second parcours. Les données sont conservées dans le fichier H2 indiqué.

Pour un déploiement accessible sur le réseau, utiliser HTTPS et activer les cookies de session sécurisés dans la configuration du conteneur. Ce sprint ne comprend pas la récupération de mot de passe ni la limitation des tentatives de connexion.

## Vérification HTTP

Sur une instance de test dédiée et démarrée avec le médecin initial :

```sh
SANTE_TEST_URL=http://localhost:8080/Sante \
SANTE_TEST_EMAIL="$SANTE_ADMIN_EMAIL" \
SANTE_TEST_PASSWORD="$SANTE_ADMIN_PASSWORD" \
python3 Sante/tests/http_smoke.py
```

Le script crée un patient temporaire, vérifie les deux parcours et les refus d'accès, puis supprime le patient.

## Sprint 2

API patients, génération périodique de QR JPEG, consultation PHP et affichage depuis un CDN Apache : voir [le guide de configuration Sprint 2](../deploy/SPRINT2.md).

## Sprint 3

Publication RabbitMQ à la création d'un patient, consumer QR standalone et rattrapage API/CDN séparé : voir [le guide Sprint 3](../deploy/SPRINT3.md). Le module `standalone/qrcommun` partage le générateur entre le consumer et le rattrapage.

## Sprint 4

Consultations, paramètres, ordonnances, catalogues de médicaments/établissements et fiche PHP avec connexion et historique : voir [le guide Sprint 4](../deploy/SPRINT4.md). Les endpoints cliniques demandent désormais une session utilisateur en plus de la clé de service ; `getAll()` reste inchangé pour les QR.
