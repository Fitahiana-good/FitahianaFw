# QR generator — consumer RabbitMQ (Sprint 3)

Programme Java 17 autonome qui écoute la file durable `patients`, avec acquittement manuel et prélecture limitée à un message. Il ne consulte pas l’API et ne supprime aucun fichier.

```sh
mvn -pl PatientQrWorker -am verify
# Définir SANTE_RABBITMQ_URL dans l’environnement si les paramètres locaux ne conviennent pas.
java -jar PatientQrWorker/target/patient-qr-worker.jar \
  --directory /chemin/absolu/qr --php-url http://localhost:7777
```

Options : `--directory` et `--php-url` obligatoires, `--queue patients`, `--amqp-url URL`, `--help`. Préférer `SANTE_RABBITMQ_URL` à la ligne de commande pour les identifiants. Par défaut : `amqp://guest:guest@127.0.0.1:5672/%2f`. `SANTE_RABBITMQ_QUEUE` permet aussi de choisir la file.

Le corps UTF-8 contient uniquement l’identifiant positif du patient, par exemple `42`. Il est affiché sur la sortie standard. Le QR JPEG encode `{phpUrl}/patient/42` et est écrit dans `{directory}/patient/42/qrcode/42-qrcode.jpeg` avec le module partagé `standalone/qrcommun`.

Le message est acquitté après la génération, ou si le fichier existe déjà. Un message invalide est acquitté et ignoré. Une erreur de génération est journalisée et le message est rejeté sans remise en file pour éviter une boucle permanente ; le programme de rattrapage reconstruira le QR. La connexion rétablit automatiquement les consumers après une coupure du broker ; un échec de connexion initial termine le programme avec un code non nul.

Ctrl+C ou SIGTERM attend la fin du traitement en cours, annule le consumer et ferme la connexion. Un message non acquitté est remis en file par RabbitMQ. Les fichiers présents ne sont pas réécrits, ce qui rend les redéliveries sans effet supplémentaire.

La synchronisation périodique du Sprint 2B est désormais dans [standalone/synchro](../standalone/synchro/README.md). Configuration complète et vérification avec un vrai broker : [Sprint 3](../deploy/SPRINT3.md).
