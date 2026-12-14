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
