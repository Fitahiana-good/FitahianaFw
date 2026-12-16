package sante.qr;

import com.rabbitmq.client.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.logging.*;

/** Consumer standalone : aucun polling de l'API ni suppression de fichiers. */
public class PatientQrWorker implements AutoCloseable {
  private static final Logger LOG = Logger.getLogger(PatientQrWorker.class.getName());
  private final QrGenerator generator;
  private Connection connection;
  private Channel channel;
  private String consumerTag;
  private boolean closed;

  public PatientQrWorker(QrGenerator generator) {
    this.generator = generator;
  }

  public synchronized void start(ConsumerConfig config) throws Exception {
    if (closed) throw new IllegalStateException("Consumer déjà arrêté.");
    var factory = new ConnectionFactory();
    factory.setUri(config.amqpUrl());
    factory.setConnectionTimeout(5000);
    factory.setRequestedHeartbeat(30);
    factory.setAutomaticRecoveryEnabled(true);
    factory.setTopologyRecoveryEnabled(true);
    connection = factory.newConnection("sante-qrgen");
    channel = connection.createChannel();
    channel.queueDeclare(config.queue(), true, false, false, null);
    channel.basicQos(1);
    consumerTag = channel.basicConsume(config.queue(), false,
        (tag, delivery) -> handle(channel, delivery),
        tag -> LOG.warning("Consumer annulé par le broker : " + tag));
    LOG.info("Écoute de la file " + config.queue() + " (ack manuel).");
  }

  synchronized void handle(Channel source, Delivery delivery) throws IOException {
    if (closed) return; // message non acquitté, remis en file à la fermeture
    long tag = delivery.getEnvelope().getDeliveryTag();
    long id;
    try {
      String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
      if (!body.matches("[1-9][0-9]{0,18}")) throw new NumberFormatException();
      id = Long.parseLong(body);
    } catch (NumberFormatException e) {
      LOG.warning("Message patient invalide : acquitté et ignoré.");
      source.basicAck(tag, false);
      return;
    }
    System.out.println("Patient reçu : " + id);
    try {
      boolean created = generator.generate(id);
      LOG.info("Patient " + id + (created ? " : QR créé." : " : QR déjà présent."));
    } catch (Exception e) {
      LOG.log(Level.SEVERE, "Échec QR patient " + id + " ; utiliser le rattrapage.", e);
      source.basicNack(tag, false, false);
      return;
    }
    source.basicAck(tag, false);
  }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    try {
      if (channel != null && channel.isOpen() && consumerTag != null)
        channel.basicCancel(consumerTag);
    } catch (Exception e) {
      LOG.log(Level.WARNING, "Annulation du consumer", e);
    } finally {
      if (connection != null) {
        try {
          connection.close(5000);
        } catch (Exception e) {
          connection.abort();
        }
      }
    }
    LOG.info("Consumer arrêté ; connexion RabbitMQ fermée.");
  }

  public static void main(String[] args) {
    if (Arrays.asList(args).contains("--help")) {
      System.out.println("--directory REPERTOIRE --php-url URL [--queue patients] [--amqp-url URL]"
          + " ; URL secrète de préférence dans SANTE_RABBITMQ_URL. Rattrapage : patient-qr-sync.jar.");
      return;
    }
    try {
      var config = ConsumerConfig.parse(args, System.getenv());
      var stopped = new CountDownLatch(1);
      try (var worker = new PatientQrWorker(new QrGenerator(config.directory(), config.phpUrl()))) {
        Thread hook = new Thread(() -> {
          worker.close();
          stopped.countDown();
        }, "qrgen-shutdown");
        Runtime.getRuntime().addShutdownHook(hook);
        try {
          worker.start(config);
          stopped.await();
        } finally {
          try { Runtime.getRuntime().removeShutdownHook(hook); }
          catch (IllegalStateException ignored) { /* arrêt JVM en cours */ }
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (Exception e) {
      // Les exceptions de connexion peuvent contenir l'URL et ses identifiants.
      LOG.severe("Démarrage du consumer impossible (" + e.getClass().getSimpleName() + ").");
      System.exit(1);
    }
  }
}
