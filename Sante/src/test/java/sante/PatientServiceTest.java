package sante;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sante.dto.PatientDto;
import sante.repository.Database;
import sante.repository.UtilisateurRepository;
import sante.security.PasswordHasher;
import sante.service.AuthService;
import sante.service.PatientService;
import sante.service.UtilisateurService;

class PatientServiceTest {
  Database db;
  UtilisateurRepository repository;
  PatientService patients;
  AuthService auth;

  @BeforeEach
  void setup() {
    db = new Database("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    db.initialize();
    repository = new UtilisateurRepository(db);
    patients = new PatientService(repository);
    auth = new AuthService(new UtilisateurService(repository));
  }

  PatientDto dto(String nom, String email, String password) {
    PatientDto dto = new PatientDto();
    dto.setNom(nom);
    dto.setEmail(email);
    dto.setPassword(password);
    return dto;
  }

  @Test
  void createsLinkedPatientWithNormalizedEmailAndHashedPassword() throws Exception {
    long createdId = patients.save(null, dto("  Aina  ", " AINA@example.test ", "long-password-123"));
    var patient = patients.getAllPatients().get(0);
    assertEquals(patient.getId(), createdId);
    assertEquals("Aina", patient.getNom());
    assertEquals("aina@example.test", patient.getEmail());
    assertEquals("patient", patient.getRole());
    assertNotEquals("long-password-123", patient.getPasswordHash());
    assertTrue(auth.auth("AINA@example.test", "long-password-123"));
    assertFalse(auth.auth("aina@example.test", "incorrect"));
    assertFalse(auth.auth("absent@example.test", "long-password-123"));
    try (var c = db.open();
        var s = c.createStatement();
        var r = s.executeQuery("SELECT COUNT(*) FROM patient")) {
      r.next();
      assertEquals(1, r.getInt(1));
    }
  }

  @Test
  void preservesPasswordWhenUpdateLeavesItEmptyAndReplacesItWhenProvided() {
    patients.save(null, dto("Aina", "aina@example.test", "long-password-123"));
    long id = patients.getAllPatients().get(0).getId();
    patients.save(id, dto("Nouveau nom", "new@example.test", ""));
    assertTrue(auth.auth("new@example.test", "long-password-123"));
    assertNull(repository.findByEmail("aina@example.test"));
    patients.save(id, dto("Nouveau nom", "new@example.test", "replacement-1234"));
    assertFalse(auth.auth("new@example.test", "long-password-123"));
    assertTrue(auth.auth("new@example.test", "replacement-1234"));
  }

  @Test
  void duplicateEmailRollsBackWithoutOrphanAccount() throws Exception {
    patients.save(null, dto("Aina", "aina@example.test", "long-password-123"));
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(null, dto("Autre", "AINA@example.test", "long-password-123")));
    assertEquals(1, patients.getAllPatients().size());
    try (var c = db.open();
        var s = c.createStatement();
        var r = s.executeQuery("SELECT COUNT(*) FROM utilisateur")) {
      r.next();
      assertEquals(1, r.getInt(1));
    }
  }

  @Test
  void deletionRemovesBothAccountAndPatient() throws Exception {
    patients.save(null, dto("Aina", "aina@example.test", "long-password-123"));
    long id = patients.getAllPatients().get(0).getId();
    assertTrue(patients.delete(id));
    assertNull(patients.find(id));
    assertFalse(auth.auth("aina@example.test", "long-password-123"));
    try (var c = db.open();
        var s = c.createStatement();
        var r = s.executeQuery("SELECT COUNT(*) FROM patient")) {
      r.next();
      assertEquals(0, r.getInt(1));
    }
  }

  @Test
  void patientCrudCannotReadUpdateOrDeleteDoctor() {
    repository.bootstrapDoctor(
        "Médecin", "doctor@example.test", new PasswordHasher().hash("doctor-password-123"));
    long id = repository.findByEmail("doctor@example.test").getId();
    assertNull(patients.find(id));
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(id, dto("Hacked", "hack@example.test", "long-password-123")));
    assertFalse(patients.delete(id));
    assertTrue(auth.auth("doctor@example.test", "doctor-password-123"));
    assertTrue(patients.getAllPatients().isEmpty());
  }

  @Test
  void rejectsInvalidFormAndMissingPatient() {
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(null, dto("", "a@example.test", "long-password-123")));
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(null, dto("Aina", "invalid", "long-password-123")));
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(null, dto("Aina", "a@example.test", "short")));
    assertThrows(
        IllegalArgumentException.class,
        () -> patients.save(999L, dto("Aina", "a@example.test", "")));
    assertTrue(patients.getAllPatients().isEmpty());
  }

  @Test
  void bootstrapDoesNotOverwriteExistingAccount() {
    var hasher = new PasswordHasher();
    repository.bootstrapDoctor(
        "Médecin", "doctor@example.test", hasher.hash("doctor-password-123"));
    repository.bootstrapDoctor("Autre", "other@example.test", hasher.hash("other-password-123"));
    assertNull(repository.findByEmail("other@example.test"));
    assertTrue(auth.auth("doctor@example.test", "doctor-password-123"));
  }

  @Test
  void passwordHashesUseRandomSaltAndRejectMalformedValues() {
    var hasher = new PasswordHasher();
    assertNotEquals(hasher.hash("same-password"), hasher.hash("same-password"));
    assertFalse(hasher.verify("anything", "malformed"));
    assertFalse(hasher.verify(null, hasher.hash("same-password")));
  }
}
