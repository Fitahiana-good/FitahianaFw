package sante.config;

import jakarta.servlet.*;
import sante.dto.PatientDto;
import sante.helper.PatientHelper;
import sante.repository.*;
import sante.security.PasswordHasher;

public class ApplicationListener implements ServletContextListener {
  public void contextInitialized(ServletContextEvent event) {
    String url = System.getenv("SANTE_DB_URL");
    if (url == null || url.isBlank())
      throw new IllegalStateException(
          "Configurer SANTE_DB_URL, par exemple jdbc:h2:file:/chemin/absolu/sante");
    // L'application n'autorise pas les options H2 provenant d'une requête HTTP.
    Database db = new Database(url, env("SANTE_DB_USER", "sa"), env("SANTE_DB_PASSWORD", ""));
    db.initialize();
    String email = System.getenv("SANTE_ADMIN_EMAIL"),
        password = System.getenv("SANTE_ADMIN_PASSWORD");
    if (email != null && password != null) {
      PatientDto dto = new PatientDto();
      dto.setNom(env("SANTE_ADMIN_NOM", "Médecin"));
      dto.setEmail(email);
      dto.setPassword(password);
      String error = PatientHelper.validate(dto, true);
      if (error != null) throw new IllegalStateException("Compte médecin initial : " + error);
      PatientHelper.normalize(dto);
      new UtilisateurRepository(db)
          .bootstrapDoctor(dto.getNom(), dto.getEmail(), new PasswordHasher().hash(password));
    }
    event.getServletContext().setAttribute(Application.KEY, new Application(db));
  }

  private static String env(String name, String fallback) {
    String value = System.getenv(name);
    return value == null ? fallback : value;
  }

  public void contextDestroyed(ServletContextEvent event) {
    var application = (Application) event.getServletContext().getAttribute(Application.KEY);
    if (application != null) application.close();
  }
}
