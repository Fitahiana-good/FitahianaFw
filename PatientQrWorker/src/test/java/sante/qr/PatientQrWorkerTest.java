package sante.qr;

import static org.junit.jupiter.api.Assertions.*;

import com.google.zxing.*;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PatientQrWorkerTest {
  @TempDir Path directory;
  final String token = "a-test-token-with-at-least-32-characters";

  WorkerConfig config(URI api) {
    return new WorkerConfig(api, directory, URI.create("http://localhost:7777"), 1, true, token);
  }

  @Test
  void producesRealJpegWithDecodablePhpUrlAndPreservesExistingFile() throws Exception {
    var worker = new PatientQrWorker(config(URI.create("http://localhost:8080/Sante")));
    assertTrue(worker.generate(new Patient(42, "Aina", "aina@example.test")));
    Path file = directory.resolve("patient/42/qrcode/42-qrcode.jpeg");
    byte[] bytes = Files.readAllBytes(file);
    assertEquals(0xff, Byte.toUnsignedInt(bytes[0]));
    assertEquals(0xd8, Byte.toUnsignedInt(bytes[1]));
    var image = ImageIO.read(file.toFile());
    var bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
    assertEquals(
        "http://localhost:7777/patient/42", new MultiFormatReader().decode(bitmap).getText());
    assertFalse(worker.generate(new Patient(42, "Nouveau nom", "autre@example.test")));
    assertArrayEquals(bytes, Files.readAllBytes(file));
    assertThrows(IllegalArgumentException.class, () -> worker.generate(new Patient(-1, "", "")));
  }

  @Test
  void fetchesWithBearerTokenAndRejectsErrorsAndInvalidData() throws Exception {
    var status = new AtomicInteger(200);
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/Sante/api/patients/getAll",
        exchange -> {
          String authorization = exchange.getRequestHeaders().getFirst("Authorization");
          int responseCode = ("Bearer " + token).equals(authorization) ? status.get() : 401;
          String body =
              responseCode == 200
                  ? "[{\"id\":7,\"nom\":\"Aina\",\"email\":\"a@example.test\"}]"
                  : "{\"error\":\"Unavailable\"}";
          byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(responseCode, bytes.length);
          try (var stream = exchange.getResponseBody()) {
            stream.write(bytes);
          }
        });
    server.start();
    try {
      var worker =
          new PatientQrWorker(
              config(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/Sante")));
      assertEquals(7, worker.fetch().get(0).id());
      assertEquals(1, worker.runOnce());
      assertEquals(0, worker.runOnce());
      status.set(503);
      assertThrows(java.io.IOException.class, worker::fetch);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void synchronizesWithOneApiCallAndProtectsFilesWhenApiIsEmptyOrInvalid() throws Exception {
    var body = new AtomicReference<>("[{\"id\":7,\"nom\":\"Aina\",\"email\":\"a@example.test\"}]");
    var status = new AtomicInteger(200);
    var calls = new AtomicInteger();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/Sante/api/patients/getAll",
        exchange -> {
          calls.incrementAndGet();
          byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(status.get(), bytes.length);
          try (var stream = exchange.getResponseBody()) {
            stream.write(bytes);
          }
        });
    server.start();
    try {
      var worker = new PatientQrWorker(
          config(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/Sante")));
      worker.generate(new Patient(42, "Ancien", "ancien@example.test"));
      Path active = directory.resolve("patient/7/qrcode/7-qrcode.jpeg");
      Path orphan = directory.resolve("patient/42");
      Path ignored = directory.resolve("patient/notes/keep.txt");
      Files.createDirectories(ignored.getParent());
      Files.writeString(ignored, "conserver");
      Path numericFile = directory.resolve("patient/99");
      Files.writeString(numericFile, "conserver aussi");
      Path outside = directory.resolve("outside/keep.txt");
      Files.createDirectories(outside.getParent());
      Files.writeString(outside, "extérieur");
      Files.createSymbolicLink(orphan.resolve("external"), outside.getParent());
      Path linkedPatient = directory.resolve("patient/100");
      Files.createSymbolicLink(linkedPatient, outside.getParent());
      Path paddedActive = directory.resolve("patient/007");
      Files.createDirectories(paddedActive);

      assertEquals(1, worker.runOnce());
      assertEquals(1, calls.get());
      assertTrue(Files.exists(active));
      assertFalse(Files.exists(orphan));
      assertTrue(Files.exists(ignored));
      assertTrue(Files.exists(numericFile));
      assertTrue(Files.exists(outside));
      assertTrue(Files.isSymbolicLink(linkedPatient));
      assertTrue(Files.isDirectory(paddedActive));
      byte[] original = Files.readAllBytes(active);
      assertEquals(0, worker.runOnce());
      assertEquals(2, calls.get());
      assertArrayEquals(original, Files.readAllBytes(active));

      worker.generate(new Patient(42, "Ancien", "ancien@example.test"));
      body.set("[]");
      assertEquals(0, worker.runOnce());
      assertEquals(3, calls.get());
      assertTrue(Files.exists(orphan));
      status.set(503);
      assertThrows(java.io.IOException.class, worker::runOnce);
      assertEquals(4, calls.get());
      assertTrue(Files.exists(orphan));
      status.set(200);
      for (String invalid : new String[] {"invalid-json", "null", "[null]", "[{\"id\":0}]"}) {
        body.set(invalid);
        int before = calls.get();
        assertThrows(java.io.IOException.class, worker::runOnce);
        assertEquals(before + 1, calls.get());
        assertTrue(Files.exists(orphan));
        assertArrayEquals(original, Files.readAllBytes(active));
      }
      server.stop(0);
      assertThrows(java.io.IOException.class, worker::runOnce);
      assertTrue(Files.exists(orphan));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void validatesOptionsAndDoesNotPrintToken() {
    var config =
        WorkerConfig.parse(
            new String[] {
              "--api-url",
              "http://localhost:8080/Sante/",
              "--directory",
              directory.toString(),
              "--php-url",
              "http://localhost:7777/",
              "--interval-seconds",
              "5",
              "--once"
            },
            token);
    assertEquals("http://localhost:8080/Sante/api/patients/getAll", config.getAllUrl().toString());
    assertEquals("http://localhost:7777/patient/9", config.patientUrl(9));
    assertEquals(5, config.intervalSeconds());
    assertTrue(config.once());
    assertFalse(config.toString().contains(token));
    assertThrows(
        IllegalArgumentException.class,
        () -> WorkerConfig.parse(new String[] {"--directory"}, token));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new WorkerConfig(
                URI.create("file:/tmp/api"),
                directory,
                URI.create("http://localhost"),
                30,
                true,
                token));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new WorkerConfig(
                URI.create("http://localhost"),
                directory,
                URI.create("http://localhost"),
                0,
                true,
                token));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new WorkerConfig(
                URI.create("http://localhost"),
                directory,
                URI.create("http://localhost"),
                30,
                true,
                "short"));
  }
}
