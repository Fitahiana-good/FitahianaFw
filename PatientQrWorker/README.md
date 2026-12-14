# Programme autonome de génération des QR patients

Java 17+, indépendant de Tomcat et de la base de données. Le programme lit l'API JSON du module `Sante`, puis produit des JPEG avec ZXing.

```sh
# Depuis la racine du dépôt
mvn -pl PatientQrWorker -am verify

# SANTE_API_TOKEN doit contenir le même secret que celui de Tomcat.
java -jar PatientQrWorker/target/patient-qr-worker.jar \
  --api-url http://localhost:8080/Sante \
  --directory /chemin/absolu/qr \
  --php-url http://localhost:7777 \
  --interval-seconds 30
```

- `--directory` : répertoire racine des images, correspondant au `DocumentRoot` du CDN Apache.
- `--php-url` : origine HTTP(S) du portail PHP ; le QR contient `{phpUrl}/patient/{id}`.
- `--api-url` : racine de l'application Java, sans `/api/patients/getAll`.
- `--interval-seconds` : délai entre deux cycles, 30 secondes par défaut, de 1 à 86400 secondes.
- `--once` : un seul cycle, puis arrêt. Une erreur produit un code de sortie non nul.
- `--help` : afficher l'aide.

Chaque patient est reçu dans une structure `Patient(id, nom, email)`. Le programme crée :

```text
{directory}/patient/{id}/qrcode/{id}-qrcode.jpeg
```

Un fichier présent est conservé, même si le nom ou le mail change. L'image encode seulement l'URL PHP ; la fiche charge les informations actuelles depuis Java. Un changement de l'URL PHP nécessite de supprimer explicitement les images concernées pour les régénérer.

Les images sont écrites dans un fichier temporaire du même répertoire, puis publiées par renommage. Les JPEG sont lisibles par Apache (`0644` sur les systèmes POSIX) ; le processus Apache doit aussi pouvoir traverser tous les répertoires parents. Les fichiers temporaires ne sont pas servis par le VirtualHost fourni.

En mode périodique, une erreur HTTP ou d'écriture est signalée et le programme réessaie au cycle suivant. Les fichiers des patients supprimés ne sont pas effacés automatiquement ; leur URL PHP répond 404. Arrêter le programme avec Ctrl+C.

Le jeton d'API est lu dans `SANTE_API_TOKEN`, sans être passé sur la ligne de commande ni inclus dans le QR. Ne partager le secret qu'avec les processus Tomcat, PHP et le générateur.
