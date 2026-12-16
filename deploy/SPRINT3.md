# Sprint 3 — RabbitMQ, consumer QR et rattrapage

La création d'un patient suit ce parcours : `PatientController.save` valide la transaction SQL, puis appelle `MessageHandler.send("patients", id)` avec l'identifiant sous forme de texte UTF-8. Le consumer standalone génère le QR sans consulter l'API. Le rattrapage API/CDN reste un programme séparé.

## 1. Installer et démarrer RabbitMQ

Avec Docker et le plugin Compose, depuis la racine du dépôt :

```sh
export SANTE_RABBITMQ_USER='sante'
# Définir SANTE_RABBITMQ_PASSWORD avec un secret local.
docker compose -f deploy/rabbitmq/compose.yaml up -d --wait
```

La configuration fournie utilise RabbitMQ `4.2.0-management`, conserve les données dans un volume et publie seulement sur `127.0.0.1` : AMQP `5672`, interface web [http://localhost:15672](http://localhost:15672). Se connecter avec les identifiants définis ci-dessus. La définition de l'utilisateur initial s'applique lors de la première création du volume.

Sans Docker : installer une distribution Erlang compatible et la distribution générique RabbitMQ avec [le guide officiel](https://www.rabbitmq.com/docs/install-generic-unix). Le lanceur local du dépôt active le plugin management et isole données, journaux et cookie Erlang :

```sh
export ERLANG_HOME='/chemin/vers/erlang'
export RABBITMQ_HOME='/chemin/vers/rabbitmq_server-4.2.0'
export SANTE_RABBITMQ_DATA='/chemin/absolu/vers/donnees-rabbitmq'
python3 deploy/rabbitmq/local.py start
# Dans un second terminal avec les mêmes variables :
python3 deploy/rabbitmq/local.py status
# Pour arrêter proprement : python3 deploy/rabbitmq/local.py stop
```

Le mode local utilise l'utilisateur RabbitMQ initial `guest` / `guest`, limité à localhost. Pour le test effectué sur cette machine, les distributions sont dans `/private/tmp/sante-rabbit-tools/otp` et `/private/tmp/sante-rabbit-tools/rabbit/rabbitmq_server-4.2.0`, avec les données dans `/private/tmp/sante-rabbit-tools/runtime`. Ces emplacements temporaires peuvent être déplacés vers des répertoires persistants avec les variables précédentes.

## 2. Configurer et déployer le producer Java

Conserver les paramètres de base, de connexion et de CDN des [Sprints 1](../Sante/README.md) et [2](SPRINT2.md). Dans l'environnement du processus Tomcat :

```sh
export SANTE_RABBITMQ_HOST='127.0.0.1'
export SANTE_RABBITMQ_PORT='5672'
export SANTE_RABBITMQ_USER='sante'  # guest pour le serveur local natif
# SANTE_RABBITMQ_PASSWORD : même secret que le broker.
export SANTE_RABBITMQ_VHOST='/'
export SANTE_RABBITMQ_QUEUE='patients'
mvn verify
```

Déployer `Sante/target/Sante.war` dans Tomcat. Les propriétés `rabbitmq.*` sont dans `Sante/src/main/resources/application.properties` et utilisent ces variables ; les valeurs par défaut correspondent au serveur local natif (`guest` / `guest`).

La dépendance `spring-rabbit` est fixée à **3.2.6**. Un contexte Spring restreint gère `MessageHandler`, annoté `@Component`, sans remplacer le framework MVC existant. La classe crée `CachingConnectionFactory`, `RabbitTemplate` et `RabbitAdmin`, puis ferme la connexion via `DisposableBean` à l'arrêt du contexte web.

`send(String queue, Object message)` déclare la file durable si elle est absente, utilise `convertAndSend`, marque le message persistant et attend une confirmation du broker. Voir aussi [les confirmations Spring AMQP](https://docs.spring.io/spring-amqp/reference/3.2/amqp/template.html).

Seule une création réussie publie l'identifiant retourné par la transaction SQL. Une modification ou une validation refusée ne publie pas de création. Aucun nom, mail, mot de passe ni hash n'est envoyé. La transaction SQL et la publication ne sont pas atomiques : si la publication échoue, le patient reste enregistré, l'erreur est journalisée et le médecin reçoit un message de génération différée. Le rattrapage crée alors le QR manquant sans recréer de compte.

Pour constater l'envoi, laisser le consumer arrêté, créer un patient dans l'application puis ouvrir **Queues and Streams → patients** dans l'interface `:15672`. **Get messages** avec remise en file permet de voir le corps, par exemple `42`, sans le perdre avant le démarrage du consumer.

## 3. Démarrer qrgen, devenu consumer

Définir `SANTE_RABBITMQ_URL` avec l'URL AMQP du broker. Les identifiants et le vhost doivent être encodés pour une URL ; le vhost `/` s'écrit `%2f`. Exemple local natif :

```sh
export SANTE_RABBITMQ_URL='amqp://guest:guest@127.0.0.1:5672/%2f'
export SANTE_RABBITMQ_QUEUE='patients'
java -jar PatientQrWorker/target/patient-qr-worker.jar \
  --directory "$SANTE_QR_ROOT" --php-url http://localhost:7777
```

Le consumer ouvre une connexion et un channel, déclare la même file durable et écoute avec `autoAck=false` et `basicQos(1)`. Il affiche l'identifiant reçu, génère le QR, puis acquitte. Les messages invalides sont acquittés et ignorés. Une redélivrance conserve l'image existante. Si la génération échoue, l'erreur est journalisée et le message est rejeté sans remise en file ; le rattrapage est alors nécessaire. Ctrl+C / SIGTERM attend le traitement en cours, annule l'écoute et ferme la connexion.

Le client rétablit automatiquement la connexion et l'écoute après une coupure en cours d'exécution. Un échec de connexion au démarrage termine le programme avec un statut non nul. [Options détaillées du consumer](../PatientQrWorker/README.md).

## 4. Démarrer le rattrapage indépendant

Le module `standalone/synchro` conserve le fonctionnement du Sprint 2B, avec un seul appel `getAll()` par cycle, génération des QR manquants puis suppression des dossiers numériques orphelins. Une erreur API, une réponse invalide ou une liste vide interdit toute suppression.

```sh
# Conserver SANTE_API_TOKEN dans l'environnement, identique à celui de Tomcat.
java -jar standalone/synchro/target/patient-qr-sync.jar \
  --api-url http://localhost:8080/Sante \
  --directory "$SANTE_QR_ROOT" --php-url http://localhost:7777 --once
# Retirer --once pour une synchronisation toutes les 30 secondes.
```

Le consumer et le rattrapage doivent partager le même répertoire et la même URL PHP. Ils utilisent tous deux `QrGenerator` du module `standalone/qrcommun` pour écrire des JPEG et conserver les fichiers déjà présents. PHP et le CDN Apache restent configurés comme au Sprint 2. [Guide du rattrapage](../standalone/synchro/README.md).

## 5. Vérifier avec un vrai broker

Après `mvn verify`, démarrer RabbitMQ avec management puis lancer :

```sh
TOMCAT_HOME='/chemin/vers/apache-tomcat-11' python3 Sante/tests/sprint3_smoke.py
```

Le script utilise par défaut le broker natif local et `guest` / `guest`. Il accepte aussi `SANTE_RABBITMQ_HOST`, `SANTE_RABBITMQ_PORT`, `SANTE_RABBITMQ_USER`, `SANTE_RABBITMQ_PASSWORD`, `SANTE_RABBITMQ_VHOST`, `SANTE_RABBITMQ_URL` et `SANTE_RABBITMQ_MANAGEMENT_URL`.

Il démarre son propre Tomcat, crée une base et une file temporaires, vérifie le message persistant via l'API de gestion, la génération réelle, les acquittements, les invalides, les doublons et l'arrêt SIGTERM. Il redémarre ensuite ce Tomcat vers un port AMQP indisponible pour vérifier la conservation du patient et le rattrapage. Il vérifie enfin la suppression des orphelins et les protections API vide/indisponible. Sa file est supprimée et ses processus sont arrêtés à la fin ; le broker existant reste démarré.

La vérification Apache/PHP du Sprint 2 reste disponible avec `Sante/tests/sprint2_smoke.py`, mise à jour pour utiliser le nouveau JAR de synchronisation.
