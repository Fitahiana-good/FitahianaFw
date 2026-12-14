# FitahianaFw

Mini framework Java 17 / Jakarta Servlet 6 avec application de démonstration JSP. Le framework conserve ses packages `Fitahianafw`, ses annotations `@Controller`, `@UrlMapping` et le binding des paramètres des sprints 1 à 7.

## Compiler

```sh
mvn verify
```

Le build produit le JAR du framework dans `FitahianaFw/target/` et `TestFitahianaFw/target/TestFitahianaFw.war`. Déployer ce WAR dans Tomcat 10.1+ ou 11 ; les exemples sont accessibles sous `/TestFitahianaFw`.

## Sprint 8 — Réponses JSON

Un contrôleur peut retourner `ApiResponse.ok(data)` ou `ApiResponse.status(201, data)`. Le corps contient les données JSON, sans enveloppe HTML. La sérialisation prend en charge les scalaires, tableaux, collections, maps et propriétés publiques `get...` / `is...` des objets Java. Les cycles et les nombres non finis sont refusés.

```java
@UrlMapping("/api/test")
public ApiResponse apiTest() {
    return ApiResponse.ok(Map.of("message", "Bonjour"));
}
```

Exemples fournis : `/api/test`, `/api/primitives?nom=Aina&age=20&actif=true`, `/api/objet?nom=Aina&age=20`. Les anciens contrôleurs retournant un `ModelView`, du texte ou `void` restent compatibles.

Test HTTP sur un Tomcat temporaire, après compilation :

```sh
TOMCAT_HOME=/chemin/vers/tomcat python3 scripts/framework_smoke.py --stage 8
```

Les fonctionnalités ajoutées après le sprint 7 sont adaptées de l'archive de référence NyAinaFw fournie, en conservant l'identité et la structure de FitahianaFw. Aucun script de déploiement ni dépôt distant de l'archive n'est utilisé.

## Sprint 9 — Upload de fichiers

Le binding injecte un `jakarta.servlet.http.Part` dans un paramètre de contrôleur ou un champ de DTO. Pour un DTO `document`, les noms `document.titre` / `document.fichier` sont prioritaires ; les noms simples `titre` / `fichier` restent acceptés.

L'exemple `/upload` propose les deux formulaires `multipart/form-data`. Le stockage utilise un nom UUID avec l'extension `.upload`, hors du répertoire web. Le chemin fourni par le navigateur n'est jamais utilisé pour écrire sur le serveur. Choisir le répertoire avec le paramètre de contexte `UPLOAD_DIR`, ou avec la variable `FITAHIANA_UPLOAD_DIR` ; sinon, le stockage utilise `${java.io.tmpdir}/fitahianafw-uploads`.

Le servlet déclare `@MultipartConfig` : 10 Mio par fichier et 11 Mio par requête. Si `web.xml` utilise `metadata-complete="true"`, déclarer aussi `<multipart-config>` sur le servlet, comme dans l'application de démonstration. Une requête trop volumineuse répond 413 ; un multipart invalide répond 400. Le contrôleur traite l'absence de fichier sans erreur serveur.

```sh
TOMCAT_HOME=/chemin/vers/tomcat python3 scripts/framework_smoke.py --stage 9
```

## Sprint 10 — Sessions, authentification et rôles

Le framework injecte `HttpSession` ou `Fitahianafw.model.MySession` dans les méthodes des contrôleurs. `MySession` expose `getAttribute`, `setAttribute`, `removeAttribute`, `getSessionData`, `destroy` et `isDestroyed`. Après un retour réussi du contrôleur, ses modifications sont reportées sur la session HTTP ; les données des autres utilisateurs restent isolées. La synchronisation conserve les changements sans rapport apportés par une autre requête.

Le listener de contexte initialise un registre concurrent de sessions. `SessionLifecycleListener` retire les sessions expirées ou invalidées et suit les changements d'identifiant. Le déclarer explicitement dans `web.xml` lorsque `metadata-complete="true"`, comme dans l'exemple fourni.

```java
@UrlMapping("/profil")
@Authentification
public ApiResponse profil(MySession session) {
    return ApiResponse.ok(Map.of("nom", session.getAttribute("utilisateur")));
}

@UrlMapping("/admin")
@Role({"admin", "gestionnaire"})
public ApiResponse administration(MySession session) {
    return ApiResponse.ok(Map.of("autorise", true));
}
```

`@Authentification` exige une session contenant l'utilisateur. `@Role` exige aussi la connexion, puis un rôle parmi les valeurs indiquées. Le contrôle se fait avant l'invocation du contrôleur : 401 sans utilisateur, 403 avec un rôle insuffisant. Les routes sans annotation restent publiques ; une route inconnue garde son statut 404.

Les clés de session sont configurables dans les paramètres de contexte `auth.user-session-key` et `auth.role-session-key`. Par défaut, elles valent `utilisateur` et `role`, ce qui conserve le fonctionnement des anciennes applications. L'application de démonstration déclare ces clés explicitement.

L'exemple `/session` permet de simuler une connexion comme membre ou admin, puis de tester `/session/profil`, `/session/admin` et `/session/raw`. Le formulaire de démonstration choisit librement le rôle pour tester le framework ; une application réelle doit vérifier ses identifiants et charger le rôle côté serveur. L'exemple renouvelle l'identifiant de session à la connexion et invalide la session à la déconnexion. Il ne se substitue pas au module métier d'authentification du projet Santé, qui reste sur sa branche.

```sh
TOMCAT_HOME=/chemin/vers/tomcat python3 scripts/framework_smoke.py --stage 10
```

Cette vérification inclut les sprints 8 et 9, puis les sessions entre plusieurs requêtes, deux utilisateurs isolés, les refus 401/403, l'accès admin et la déconnexion.
