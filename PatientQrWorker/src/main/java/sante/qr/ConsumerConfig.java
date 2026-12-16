package sante.qr;

import java.net.URI;
import java.nio.file.Path;
import java.util.*;

public record ConsumerConfig(String amqpUrl, String queue, Path directory, URI phpUrl) {
  public ConsumerConfig {
    URI uri = URI.create(amqpUrl);
    if (!("amqp".equals(uri.getScheme()) || "amqps".equals(uri.getScheme()))
        || uri.getHost() == null || uri.getRawQuery() != null || uri.getRawFragment() != null)
      throw new IllegalArgumentException("URL AMQP(S) valide obligatoire.");
    if (queue == null || queue.isBlank() || queue.startsWith("amq.") || queue.length() > 255)
      throw new IllegalArgumentException("Nom de file invalide.");
    new QrGenerator(directory, phpUrl); // validation commune des chemins et URL
  }

  public static ConsumerConfig parse(String[] args, Map<String, String> env) {
    Map<String, String> values = new HashMap<>();
    for (int i = 0; i < args.length; i++) {
      String key = args[i];
      if (!Set.of("--amqp-url", "--queue", "--directory", "--php-url").contains(key)
          || i + 1 == args.length || values.containsKey(key))
        throw new IllegalArgumentException("Option inconnue, répétée ou incomplète : " + key);
      values.put(key, args[++i]);
    }
    if (!values.containsKey("--directory") || !values.containsKey("--php-url"))
      throw new IllegalArgumentException("Options --directory et --php-url obligatoires.");
    return new ConsumerConfig(
        values.getOrDefault("--amqp-url", env.getOrDefault("SANTE_RABBITMQ_URL", "amqp://guest:guest@127.0.0.1:5672/%2f")),
        values.getOrDefault("--queue", env.getOrDefault("SANTE_RABBITMQ_QUEUE", "patients")),
        Path.of(values.get("--directory")), URI.create(values.get("--php-url")));
  }

  @Override
  public String toString() {
    return "ConsumerConfig[queue=" + queue + ", directory=" + directory + ", phpUrl=" + phpUrl + "]";
  }
}
