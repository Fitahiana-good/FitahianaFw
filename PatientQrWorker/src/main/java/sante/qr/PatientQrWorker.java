package sante.qr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.io.IOException;
import java.net.http.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.*;

public class PatientQrWorker {
  private final WorkerConfig config;
  private final HttpClient client =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  private final ObjectMapper mapper = new ObjectMapper();

  public PatientQrWorker(WorkerConfig config) {
    this.config = config;
  }

  public List<Patient> fetch() throws IOException, InterruptedException {
    var request =
        HttpRequest.newBuilder(config.getAllUrl())
            .timeout(Duration.ofSeconds(30))
            .header("Authorization", "Bearer " + config.token())
            .header("Accept", "application/json")
            .GET()
            .build();
    var response = client.send(request, HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 200)
      throw new IOException("L'API getAll a répondu HTTP " + response.statusCode());
    var patients = mapper.readValue(response.body(), Patient[].class);
    if (patients == null) throw new IOException("Liste de patients absente");
    for (var patient : patients)
      if (patient == null || patient.id() <= 0)
        throw new IOException("Identifiant patient invalide dans l'API");
    return Arrays.asList(patients);
  }

  public boolean generate(Patient patient) throws IOException, WriterException {
    String url = config.patientUrl(patient.id());
    Path directory =
        config
            .directory()
            .resolve("patient")
            .resolve(Long.toString(patient.id()))
            .resolve("qrcode");
    Path target = directory.resolve(patient.id() + "-qrcode.jpeg");
    if (Files.exists(target)) return false;
    Files.createDirectories(directory);
    Path temporary = Files.createTempFile(directory, ".qrcode-", ".tmp");
    try {
      var matrix =
          new MultiFormatWriter()
              .encode(
                  url,
                  BarcodeFormat.QR_CODE,
                  320,
                  320,
                  Map.of(
                      EncodeHintType.CHARACTER_SET,
                      "UTF-8",
                      EncodeHintType.MARGIN,
                      4,
                      EncodeHintType.ERROR_CORRECTION,
                      ErrorCorrectionLevel.M));
      MatrixToImageWriter.writeToPath(matrix, "JPEG", temporary);
      if (Files.getFileStore(temporary).supportsFileAttributeView("posix")) {
        Files.setPosixFilePermissions(
            temporary, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--"));
      }
      try {
        Files.move(temporary, target);
      } catch (FileAlreadyExistsException e) {
        return false;
      }
      return true;
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  public int runOnce() throws IOException, InterruptedException, WriterException {
    List<Patient> patients = fetch();
    int created = 0;
    for (Patient patient : patients) if (generate(patient)) created++;
    removeOrphans(patients);
    return created;
  }

  private void removeOrphans(List<Patient> patients) throws IOException {
    // Une liste vide peut signaler une anomalie : conserver tous les fichiers.
    if (patients.isEmpty()) return;
    Set<java.math.BigInteger> ids = new HashSet<>();
    for (Patient patient : patients) ids.add(java.math.BigInteger.valueOf(patient.id()));
    Path root = config.directory().resolve("patient");
    if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return;
    try (var entries = Files.newDirectoryStream(root)) {
      for (Path entry : entries) {
        String name = entry.getFileName().toString();
        if (!name.matches("[0-9]+")
            || !Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)
            || ids.contains(new java.math.BigInteger(name))) continue;
        // Ne pas suivre les liens symboliques vers des fichiers extérieurs au CDN.
        Files.walkFileTree(
            entry,
            new SimpleFileVisitor<Path>() {
              @Override
              public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                  throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
              }

              @Override
              public FileVisitResult postVisitDirectory(Path directory, IOException error)
                  throws IOException {
                if (error != null) throw error;
                Files.delete(directory);
                return FileVisitResult.CONTINUE;
              }
            });
      }
    }
  }

  public static void main(String[] args) {
    if (Arrays.asList(args).contains("--help")) {
      System.out.println(
          "--api-url URL_JAVA --directory REPERTOIRE --php-url URL_PHP [--interval-seconds 30]"
              + " [--once] ; clé dans SANTE_API_TOKEN");
      return;
    }
    try {
      var config = WorkerConfig.parse(args, System.getenv("SANTE_API_TOKEN"));
      var worker = new PatientQrWorker(config);
      do {
        try {
          System.out.println(worker.runOnce() + " code(s) QR créé(s).");
        } catch (IOException | WriterException e) {
          if (config.once()) throw e;
          System.err.println(
              "Synchronisation interrompue : " + e.getMessage() + " ; nouvel essai au prochain cycle.");
        }
        if (config.once()) break;
        Thread.sleep(config.intervalSeconds() * 1000);
      } while (!Thread.currentThread().isInterrupted());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (Exception e) {
      System.err.println("Erreur : " + e.getMessage());
      System.exit(1);
    }
  }
}
