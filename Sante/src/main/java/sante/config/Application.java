package sante.config;

import sante.repository.*;
import sante.service.*;

public class Application {
  public static final String KEY = Application.class.getName();
  public final UtilisateurService users;
  public final AuthService auth;
  public final PatientService patients;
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
    messaging = new org.springframework.context.annotation.AnnotationConfigApplicationContext(
        sante.messaging.MessagingConfiguration.class);
    messages = messaging.getBean(sante.messaging.MessageHandler.class);
  }

  public void close() {
    messaging.close();
  }

  public static Application get(jakarta.servlet.http.HttpServletRequest request) {
    return (Application) request.getServletContext().getAttribute(KEY);
  }
}
