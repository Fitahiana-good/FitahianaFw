# Sprint 2 — API, programme autonome, QR, PHP et CDN Apache

Les changements utilisent le mini framework existant. Une réponse explicite `JsonResponse` lui permet de retourner du JSON avec le bon statut HTTP, sans modifier le rendu des pages JSP.

## 1. Compiler

À la racine du dépôt, Java 17+ et Maven 3.9+ :

```sh
mvn verify
```

Artefacts : `Sante/target/Sante.war` et `standalone/synchro/target/patient-qr-sync.jar` (programme de synchronisation depuis le Sprint 3). Le consumer RabbitMQ est décrit dans [SPRINT3.md](SPRINT3.md).

## 2. Tomcat : base, clé API et CDN

Conserver la configuration de la base et du médecin décrite dans [le guide Sprint 1](../Sante/README.md). Ajouter dans l'environnement du processus Tomcat :

```sh
# Générer une seule fois et conserver la même valeur pour les trois processus.
export SANTE_API_TOKEN="$(openssl rand -hex 32)"
export SANTE_CDN_BASE_URL='http://localhost:8081'
```

Déployer le nouveau `Sante.war` puis démarrer Tomcat. La clé doit contenir au moins 32 caractères. Sans clé configurée, les API répondent 503 ; l'application web reste utilisable.

## 3. API dans PatientController

| Fonction | Requête |
| --- | --- |
| `getAll()` | `GET /Sante/api/patients/getAll` |
| `findById()` | `GET /Sante/api/patients/findById?id=42` |

Les deux routes demandent `Authorization: Bearer <SANTE_API_TOKEN>`. Une session médecin ou patient ne remplace pas ce jeton. Depuis le Sprint 4, `findById` demande aussi une session utilisateur `X-Sante-Session` et inclut l’historique ; `getAll` conserve son contrat initial. Le `getAll` est destiné au programme autonome et le `findById` au portail PHP.

```json
[{"id":42,"nom":"Aina","email":"aina@example.test"}]
```

`findById` renvoie cet objet enrichi de `consultations` depuis le Sprint 4, sans tableau à la racine. L'identifiant est celui du compte utilisateur patient, comme dans le CRUD du Sprint 1. Aucun médecin, rôle, mot de passe ou hash n'est exposé.

Statuts : 200 pour un résultat (dont `[]` si la liste est vide), 400 pour un identifiant invalide, 404 pour un patient absent, 401 pour un jeton absent ou invalide, 405 pour une méthode autre que GET.

## 4. PHP : fiche consultée après scan

PHP 8+ avec l'extension cURL. Définir dans l'environnement du processus PHP ou Apache :

```sh
export SANTE_API_BASE_URL='http://127.0.0.1:8080/Sante'
# SANTE_API_TOKEN : même secret que celui de Tomcat, défini à l'étape 2.
```

Le document root est `PatientPortal/public`. L'URL `http://localhost:7777/patient/42` appelle `findById` côté serveur et affiche le nom et le mail. Le jeton reste côté serveur. Depuis le Sprint 4, la fiche exige une connexion avec le compte patient concerné ou un compte médecin ; voir [SPRINT4.md](SPRINT4.md).

La page répond 404 si le patient a été supprimé, 502 si Java est indisponible et 503 si sa configuration est absente. Les valeurs affichées sont échappées en HTML.

Pour tester PHP sans Apache, depuis la racine du projet :

```sh
php -S 127.0.0.1:7777 -t PatientPortal/public PatientPortal/public/router.php
```

## 5. Apache : VirtualHost pour le CDN et pour PHP

La configuration complète à inclure est [apache/sante-vhosts.conf.example](apache/sante-vhosts.conf.example). Elle définit :

| VirtualHost | ServerName | DocumentRoot |
| --- | --- | --- |
| Port 8081, CDN | `cdn.sante.local` | `${SANTE_QR_ROOT}` |
| Port 7777, PHP | `php.sante.local` | `${SANTE_PHP_ROOT}` |

Exemple d'environnement avant le démarrage d'Apache :

```sh
export SANTE_QR_ROOT='/chemin/absolu/qr'
export SANTE_PHP_ROOT='/chemin/absolu/FitahianaFw/PatientPortal/public'
mkdir -p "$SANTE_QR_ROOT"
# SANTE_API_BASE_URL et SANTE_API_TOKEN : valeurs de l'étape 4.
```

Inclure le fichier avec `Include "/chemin/absolu/FitahianaFw/deploy/apache/sante-vhosts.conf.example"` dans la configuration Apache. Les ports ne doivent pas être déclarés deux fois. Activer les modules listés en tête du fichier et le gestionnaire PHP de votre installation, puis vérifier la configuration (`apachectl -t` ou `httpd -t`) avant de redémarrer Apache. Avec PHP-FPM, transmettre les deux variables d'API au pool PHP selon sa configuration ; `PassEnv` convient au module PHP Apache.

Les deux ports permettent aussi les URL `localhost:8081` et `localhost:7777` en local, sans modifier le fichier hosts. Pour utiliser les noms indiqués, ajouter `127.0.0.1 cdn.sante.local php.sante.local` dans le fichier hosts, puis ajuster les URL du générateur et `SANTE_CDN_BASE_URL`.

Apache doit pouvoir lire et traverser le répertoire QR. Le CDN interdit le listing des répertoires et les fichiers autres que `{id}-qrcode.jpeg`. En déploiement HTTPS, configurer également le CDN et PHP avec des URL HTTPS accessibles aux appareils qui scanneront les QR ; `localhost` désigne l'appareil qui scanne.

## 6. Lancer le programme autonome et consulter la fiche Java

```sh
java -jar standalone/synchro/target/patient-qr-sync.jar \
  --api-url http://localhost:8080/Sante \
  --directory "$SANTE_QR_ROOT" \
  --php-url http://localhost:7777 \
  --interval-seconds 30
```

Créer un patient depuis le compte médecin. Le programme récupère la liste toutes les 30 secondes et crée les QR manquants. Le [guide du programme](../standalone/synchro/README.md) détaille les options et le mode `--once`.

Depuis le Sprint 2 bis, cette même liste sert aussi à supprimer les dossiers numériques des patients absents de l'API. Aucun nettoyage n'a lieu si l'API échoue, renvoie une réponse invalide ou une liste vide.

La fiche Java construit son image avec `CdnUrlBuilder` :

```text
http://localhost:8081/patient/42/qrcode/42-qrcode.jpeg
```

L'image devient disponible après un cycle du programme. La politique de contenu de l'application Java autorise l'origine CDN configurée.

## Validation complète isolée

Les tests Maven couvrent la sérialisation publique, la construction de l'URL CDN, les options du programme, la récupération API et le décodage du JPEG produit.

Pour tester ensemble Tomcat, les deux VirtualHost Apache, PHP, le polling du programme et la fiche Java, sur macOS avec XAMPP :

```sh
TOMCAT_HOME='/chemin/vers/apache-tomcat-11' \
XAMPP_HOME='/Applications/XAMPP/xamppfiles' \
python3 Sante/tests/sprint2_smoke.py
```

Ce test utilise des ports temporaires sur `127.0.0.1`, une base dédiée et une configuration Apache temporaire. Il ne modifie ni les services existants ni la configuration globale d'Apache. Il vérifie aussi les réponses 400/401/404, la conservation des fichiers existants, la création d'un nouveau QR au cycle suivant et le retour d'erreur PHP quand Java est arrêté.
