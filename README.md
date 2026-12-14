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
