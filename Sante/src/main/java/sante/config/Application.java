package sante.config;

import sante.repository.*;
import sante.service.*;

public class Application {
  public static final String KEY = Application.class.getName();
  public final UtilisateurService users;
  public final AuthService auth;
  public final PatientService patients;
  public final PatientRepository patientRecords;
  public final ParametreRepository parametres;
  public final MedicamentRepository medicaments;
  public final EtablissementRepository etablissements;
  public final ConsultationService consultations;
  public final sante.security.PortalSessions portalSessions;
  private final org.springframework.context.annotation.AnnotationConfigApplicationContext messaging;
  public final sante.messaging.MessageHandler messages;
  public final sante.helper.CdnUrlBuilder cdn =
      new sante.helper.CdnUrlBuilder(
          System.getenv().getOrDefault("SANTE_CDN_BASE_URL", "http://localhost:8081"));

  public Application(Database db) {
    var repository = new UtilisateurRepository(db);
    users = new UtilisateurService(repository);
    auth = new AuthService(users);
    patients = new PatientService(repository);
    patientRecords=new PatientRepository(db);
    parametres=new ParametreRepository(db);
    medicaments=new MedicamentRepository(db);
    etablissements=new EtablissementRepository(db);
    new MedecinRepository(db).synchronize();
    consultations=new ConsultationService(db);
    portalSessions=new sante.security.PortalSessions(auth,users);
    messaging = new org.springframework.context.annotation.AnnotationConfigApplicationContext(
        sante.messaging.MessagingConfiguration.class);
    messages = messaging.getBean(sante.messaging.MessageHandler.class);
  }

  public void close() {
    portalSessions.clear();
    messaging.close();
  }

  public static Application get(jakarta.servlet.http.HttpServletRequest request) {
    return (Application) request.getServletContext().getAttribute(KEY);
  }
}
