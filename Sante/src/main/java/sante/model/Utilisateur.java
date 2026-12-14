package sante.model;

public class Utilisateur {
  private final long id;
  private final String nom, email, passwordHash, role;

  public Utilisateur(long id, String nom, String email, String passwordHash, String role) {
    this.id = id;
    this.nom = nom;
    this.email = email;
    this.passwordHash = passwordHash;
    this.role = role;
  }

  public long getId() {
    return id;
  }

  public String getNom() {
    return nom;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public String getRole() {
    return role;
  }
}
