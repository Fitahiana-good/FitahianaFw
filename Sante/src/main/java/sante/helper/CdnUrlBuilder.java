package sante.helper;

import java.net.URI;

public final class CdnUrlBuilder {
  private final String base;
  private final String origin;

  public CdnUrlBuilder(String baseUrl) {
    URI uri = URI.create(baseUrl);
    if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
        || uri.getHost() == null
        || uri.getRawQuery() != null
        || uri.getRawFragment() != null
        || uri.getUserInfo() != null)
      throw new IllegalArgumentException(
          "SANTE_CDN_BASE_URL doit être une URL HTTP(S) sans paramètres ni identifiants.");
    base = uri.toASCIIString().replaceAll("/+$", "");
    origin = uri.getScheme() + "://" + uri.getRawAuthority();
  }

  public String patientQrCode(long id) {
    if (id <= 0) throw new IllegalArgumentException("Identifiant patient invalide");
    return base + "/patient/" + id + "/qrcode/" + id + "-qrcode.jpeg";
  }

  public String origin() {
    return origin;
  }
}
