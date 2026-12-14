package sante.service;

import sante.security.PasswordHasher;

public class AuthService {
  private final UtilisateurService users;
  private final PasswordHasher hasher = new PasswordHasher();
  private final String dummy = hasher.hash("unused-dummy-password");

  public AuthService(UtilisateurService users) {
    this.users = users;
  }

  public boolean auth(String email, String password) {
    var user = users.findByEmail(email);
    boolean valid = hasher.verify(password, user == null ? dummy : user.getPasswordHash());
    return user != null && valid;
  }
}
