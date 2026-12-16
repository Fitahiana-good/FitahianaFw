package sante.qr;

import java.net.URI;
import java.nio.file.Path;
import java.util.*;

public record WorkerConfig(
    URI apiUrl, Path directory, URI phpUrl, long intervalSeconds, boolean once, String token) {
  public WorkerConfig {
    validateUrl(apiUrl);
    validateUrl(phpUrl);
    if (apiUrl.getRawQuery() != null || phpUrl.getRawQuery() != null)
      throw new IllegalArgumentException("Les URL de base ne doivent pas contenir de paramètres.");
    if (directory == null || intervalSeconds < 1 || intervalSeconds > 86400)
      throw new IllegalArgumentException(
          "Répertoire obligatoire et intervalle entre 1 et 86400 secondes.");
    if (token == null || token.length() < 32 || token.contains("\r") || token.contains("\n"))
      throw new IllegalArgumentException("Configurer SANTE_API_TOKEN (32 caractères minimum).");
    directory = directory.toAbsolutePath().normalize();
  }

  private static void validateUrl(URI uri) {
    if (uri == null
        || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
        || uri.getHost() == null
        || uri.getUserInfo() != null
        || uri.getRawFragment() != null)
      throw new IllegalArgumentException(
          "URL HTTP(S) valide attendue, sans identifiants ni fragment.");
  }

  public URI getAllUrl() {
    return URI.create(apiUrl.toASCIIString().replaceAll("/+$", "") + "/api/patients/getAll");
  }

  public String patientUrl(long id) {
    if (id <= 0) throw new IllegalArgumentException("Identifiant patient invalide");
    return phpUrl.toASCIIString().replaceAll("/+$", "") + "/patient/" + id;
  }

  public static WorkerConfig parse(String[] args, String token) {
    Map<String, String> values = new HashMap<>();
    boolean once = false;
    for (int i = 0; i < args.length; i++) {
      if (args[i].equals("--once")) {
        once = true;
        continue;
      }
      String key = args[i];
      if (!Set.of("--api-url", "--directory", "--php-url", "--interval-seconds").contains(key)
          || i + 1 == args.length
          || values.containsKey(key))
        throw new IllegalArgumentException("Option inconnue, répétée ou incomplète : " + key);
      values.put(key, args[++i]);
    }
    for (String key : List.of("--api-url", "--directory", "--php-url"))
      if (!values.containsKey(key))
        throw new IllegalArgumentException("Option obligatoire : " + key);
    return new WorkerConfig(
        URI.create(values.get("--api-url")),
        Path.of(values.get("--directory")),
        URI.create(values.get("--php-url")),
        Long.parseLong(values.getOrDefault("--interval-seconds", "30")),
        once,
        token);
  }

  @Override
  public String toString() {
    return "WorkerConfig[apiUrl="
        + apiUrl
        + ", directory="
        + directory
        + ", phpUrl="
        + phpUrl
        + ", intervalSeconds="
        + intervalSeconds
        + ", once="
        + once
        + "]";
  }
}
