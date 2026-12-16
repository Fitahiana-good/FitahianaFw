# Portail patient PHP

PHP 8+ et extension cURL. Le document root est `public/` ; `views/` contient les composants de fiche, historique et détails, et `src/client.php` le client de l'API Java.

Dans l'environnement PHP : `SANTE_API_BASE_URL` pointe vers l'application Java (par exemple `http://127.0.0.1:8080/Sante`) et `SANTE_API_TOKEN` contient la même clé de service que Tomcat. `SANTE_PHP_SESSION_PATH` permet de choisir le répertoire de sessions si nécessaire.

```sh
php -S 127.0.0.1:7777 -t PatientPortal/public PatientPortal/public/router.php
```

Ouvrir `/patient/{id}` depuis un QR, puis se connecter avec le compte patient concerné ou un compte médecin. Le portail appelle `findById` pour l'historique, puis `getConsultationDetails` pour `/patient/{id}/consultation/{consultationId}`. La clé de service et la session Java restent côté serveur.

Le portail utilise directement l'API réelle : aucun mock et aucune variable Vite. Configuration Apache, contrat et tests : [Sprint 4](../deploy/SPRINT4.md).
