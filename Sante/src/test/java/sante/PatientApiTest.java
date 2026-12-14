package sante;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import sante.dto.PatientApiDto;
import sante.helper.CdnUrlBuilder;
import sante.helper.Json;
import sante.model.Utilisateur;

class PatientApiTest {
  @Test
  void exposesOnlyPatientPublicFieldsAndEscapesJson() throws Exception {
    var user =
        new Utilisateur(8, "Aina \"test\"", "a@example.test", "secret-password-hash", "patient");
    var response = Json.response(200, PatientApiDto.from(user));
    var json = new ObjectMapper().readTree(response.body());
    assertEquals(200, response.status());
    assertEquals(3, json.size());
    assertEquals(8, json.get("id").asLong());
    assertEquals(user.getNom(), json.get("nom").asText());
    assertEquals(user.getEmail(), json.get("email").asText());
    assertFalse(response.body().contains("secret-password-hash"));
  }

  @Test
  void buildsExactCdnPathAndRejectsUnsafeOrigins() {
    var cdn = new CdnUrlBuilder("https://cdn.example.test:8443/images/");
    assertEquals(
        "https://cdn.example.test:8443/images/patient/23/qrcode/23-qrcode.jpeg",
        cdn.patientQrCode(23));
    assertEquals("https://cdn.example.test:8443", cdn.origin());
    assertThrows(IllegalArgumentException.class, () -> cdn.patientQrCode(0));
    for (String url :
        new String[] {
          "javascript:alert(1)",
          "https://user:pass@example.test",
          "https://cdn.example.test/?q=x",
          "https://cdn.example.test/#x"
        }) assertThrows(IllegalArgumentException.class, () -> new CdnUrlBuilder(url));
  }
}
