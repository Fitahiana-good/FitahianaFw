package sante.qr;

import static org.junit.jupiter.api.Assertions.*;

import com.rabbitmq.client.*;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PatientQrWorkerTest {
  @TempDir Path directory;

  Channel channel(List<String> outcomes) {
    return (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(), new Class<?>[] {Channel.class},
        (proxy, method, args) -> {
          if (method.getName().equals("basicAck")) {
            assertEquals(12L, args[0]);
            assertEquals(false, args[1]);
            outcomes.add("ack");
          } else if (method.getName().equals("basicNack")) {
            assertEquals(12L, args[0]);
            assertEquals(false, args[1]);
            assertEquals(false, args[2]);
            outcomes.add("nack");
          }
          return null;
        });
  }

  Delivery message(String body) {
    return new Delivery(new Envelope(12, false, "", "patients"),
        new AMQP.BasicProperties(), body.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void acknowledgesAfterGenerationAndAcceptsDuplicateDeliveries() throws Exception {
    var outcomes = new ArrayList<String>();
    var worker = new PatientQrWorker(new QrGenerator(directory, URI.create("http://localhost:7777")));
    Path file = directory.resolve("patient/42/qrcode/42-qrcode.jpeg");
    worker.handle(channel(outcomes), message("42"));
    byte[] original = Files.readAllBytes(file);
    worker.handle(channel(outcomes), message("42"));
    assertEquals(List.of("ack", "ack"), outcomes);
    assertArrayEquals(original, Files.readAllBytes(file));
  }

  @Test
  void acknowledgesInvalidMessagesWithoutGeneratingFiles() throws Exception {
    var outcomes = new ArrayList<String>();
    var worker = new PatientQrWorker(new QrGenerator(directory, URI.create("http://localhost:7777")));
    for (String invalid : List.of("", "abc", "-1", "0", "42\n", "{\"id\":42}", "9223372036854775808"))
      worker.handle(channel(outcomes), message(invalid));
    assertEquals(Collections.nCopies(7, "ack"), outcomes);
    assertFalse(Files.exists(directory.resolve("patient")));
  }

  @Test
  void rejectsGenerationFailureAndLeavesShutdownDeliveriesUnacknowledged() throws Exception {
    var outcomes = new ArrayList<String>();
    var failing = new QrGenerator(directory, URI.create("http://localhost:7777")) {
      @Override public boolean generate(long id) throws IOException {
        throw new IOException("Disque indisponible");
      }
    };
    var worker = new PatientQrWorker(failing);
    worker.handle(channel(outcomes), message("42"));
    assertEquals(List.of("nack"), outcomes);
    worker.close();
    worker.close();
    worker.handle(channel(outcomes), message("43"));
    assertEquals(List.of("nack"), outcomes);
  }

  @Test
  void validatesConfigAndDoesNotExposeBrokerCredentials() {
    var env = Map.of("SANTE_RABBITMQ_URL", "amqp://user:secret@localhost:5672/%2f");
    var config = ConsumerConfig.parse(new String[] {"--directory", directory.toString(),
        "--php-url", "http://localhost:7777"}, env);
    assertEquals("patients", config.queue());
    assertFalse(config.toString().contains("secret"));
    assertThrows(IllegalArgumentException.class, () -> ConsumerConfig.parse(new String[] {
        "--directory", directory.toString(), "--php-url", "file:/tmp"}, env));
    assertThrows(IllegalArgumentException.class, () -> ConsumerConfig.parse(new String[] {"--api-url", "http://localhost"}, env));
    assertThrows(IllegalArgumentException.class, () -> ConsumerConfig.parse(new String[] {
        "--directory", directory.toString(), "--php-url", "http://localhost", "--queue", "amq.reserved"}, env));
  }
}
