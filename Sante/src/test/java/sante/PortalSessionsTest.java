package sante;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import sante.repository.*;
import sante.service.*;
import sante.security.*;

class PortalSessionsTest {
  @Test void authenticatesRevokesAndRejectsDeletedOrReusedAccounts() {
    var db=new Database("jdbc:h2:mem:"+java.util.UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa",""); db.initialize();
    var repository=new UtilisateurRepository(db);
    String password="test-password-long";
    var dto=new sante.dto.PatientDto(); dto.setNom("Test"); dto.setEmail("patient@example.test");
    long id=repository.createPatient(dto,new PasswordHasher().hash(password));
    var users=new UtilisateurService(repository);
    var now=new java.util.concurrent.atomic.AtomicReference<>(java.time.Instant.parse("2026-12-16T10:00:00Z"));
    var clock=new java.time.Clock() {
      public java.time.ZoneId getZone() { return java.time.ZoneOffset.UTC; }
      public java.time.Clock withZone(java.time.ZoneId zone) { return this; }
      public java.time.Instant instant() { return now.get(); }
    };
    var sessions=new PortalSessions(new AuthService(users),users,clock);
    assertNull(sessions.login(dto.getEmail(),"incorrect"));
    assertNull(sessions.resolve(null)); assertNull(sessions.resolve("bad-token"));
    var login=sessions.login(dto.getEmail(),password);
    assertEquals(64,login.token().length()); assertEquals(id,sessions.resolve(login.token()).getId());
    now.set(now.get().plusSeconds(1801)); assertNull(sessions.resolve(login.token()));
    login=sessions.login(dto.getEmail(),password);
    sessions.logout(login.token()); assertNull(sessions.resolve(login.token()));
    login=sessions.login(dto.getEmail(),password);
    repository.deletePatient(id);
    repository.createPatient(dto,new PasswordHasher().hash(password));
    assertNull(sessions.resolve(login.token()));
    login=sessions.login(dto.getEmail(),password); sessions.clear(); assertNull(sessions.resolve(login.token()));
  }
}
