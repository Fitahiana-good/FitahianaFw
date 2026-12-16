package sante.qr;

import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.util.Map;

/** Génération idempotente de QR partagée entre le consumer et le rattrapage. */
public class QrGenerator {
  private final Path directory;
  private final URI phpUrl;

  public QrGenerator(Path directory, URI phpUrl) {
    if (directory == null || phpUrl == null
        || !("http".equals(phpUrl.getScheme()) || "https".equals(phpUrl.getScheme()))
        || phpUrl.getHost() == null || phpUrl.getUserInfo() != null
        || phpUrl.getRawQuery() != null || phpUrl.getRawFragment() != null)
      throw new IllegalArgumentException("Répertoire et URL PHP HTTP(S) valides obligatoires.");
    this.directory = directory.toAbsolutePath().normalize();
    this.phpUrl = phpUrl;
  }

  public String patientUrl(long id) {
    if (id <= 0) throw new IllegalArgumentException("Identifiant patient invalide");
    return phpUrl.toASCIIString().replaceAll("/+$", "") + "/patient/" + id;
  }

  public boolean generate(long id) throws IOException, WriterException {
    String url = patientUrl(id);
    Path directory =
        this.directory
            .resolve("patient")
            .resolve(Long.toString(id))
            .resolve("qrcode");
    Path target = directory.resolve(id + "-qrcode.jpeg");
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

}
