package sante.repository;

import java.sql.*;
import java.util.*;
import sante.dto.PatientDto;
import sante.model.Utilisateur;

public class UtilisateurRepository {
  private final Database db;
  private static final String SELECT =
      "SELECT u.*, r.nom AS role_nom FROM utilisateur u JOIN role r ON r.id=u.role_id ";

  public UtilisateurRepository(Database db) {
    this.db = db;
  }

  private Utilisateur map(ResultSet rs) throws SQLException {
    return new Utilisateur(
        rs.getLong("id"),
        rs.getString("nom"),
        rs.getString("email"),
        rs.getString("password_hash"),
        rs.getString("role_nom"));
  }

  public Utilisateur findByEmail(String email) {
    try (var c = db.open();
        var s = c.prepareStatement(SELECT + "WHERE u.email=?")) {
      s.setString(1, email);
      try (var r = s.executeQuery()) {
        return r.next() ? map(r) : null;
      }
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  public List<Utilisateur> getAllPatients() {
    try (var c = db.open();
        var s =
            c.prepareStatement(
                SELECT
                    + "JOIN patient p ON p.utilisateur_id=u.id WHERE r.nom='patient' ORDER BY"
                    + " u.nom,u.id");
        var r = s.executeQuery()) {
      List<Utilisateur> users = new ArrayList<>();
      while (r.next()) users.add(map(r));
      return users;
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  public Utilisateur findPatient(long id) {
    try (var c = db.open();
        var s =
            c.prepareStatement(
                SELECT
                    + "JOIN patient p ON p.utilisateur_id=u.id WHERE u.id=? AND r.nom='patient'")) {
      s.setLong(1, id);
      try (var r = s.executeQuery()) {
        return r.next() ? map(r) : null;
      }
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  public long createPatient(PatientDto dto, String hash) {
    try (var c = db.open()) {
      c.setAutoCommit(false);
      try {
        long id = insert(c, dto.getNom(), dto.getEmail(), hash, "patient");
        try (var s = c.prepareStatement("INSERT INTO patient(utilisateur_id) VALUES (?)")) {
          s.setLong(1, id);
          s.executeUpdate();
        }
        c.commit();
        return id;
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  private long insert(Connection c, String nom, String email, String hash, String role)
      throws SQLException {
    try (var s =
        c.prepareStatement(
            "INSERT INTO utilisateur(nom,email,password_hash,role_id) SELECT ?,?,?,id FROM role"
                + " WHERE nom=?",
            Statement.RETURN_GENERATED_KEYS)) {
      s.setString(1, nom);
      s.setString(2, email);
      s.setString(3, hash);
      s.setString(4, role);
      s.executeUpdate();
      try (var r = s.getGeneratedKeys()) {
        if (!r.next()) throw new SQLException("Rôle absent");
        return r.getLong(1);
      }
    }
  }

  public void bootstrapDoctor(String nom, String email, String hash) {
    try (var c = db.open();
        var s = c.createStatement();
        var r = s.executeQuery("SELECT COUNT(*) FROM utilisateur")) {
      r.next();
      if (r.getLong(1) == 0) insert(c, nom, email, hash, "medecin");
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  public boolean updatePatient(long id, PatientDto dto, String hash) {
    String sql =
        "UPDATE utilisateur SET nom=?,email=?"
            + (hash == null ? "" : ",password_hash=?")
            + " WHERE id=? AND role_id=(SELECT id FROM role WHERE nom='patient') AND EXISTS(SELECT"
            + " 1 FROM patient WHERE utilisateur_id=utilisateur.id)";
    try (var c = db.open();
        var s = c.prepareStatement(sql)) {
      s.setString(1, dto.getNom());
      s.setString(2, dto.getEmail());
      int i = 3;
      if (hash != null) s.setString(i++, hash);
      s.setLong(i, id);
      return s.executeUpdate() == 1;
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  public boolean deletePatient(long id) {
    try (var c = db.open();
        var s =
            c.prepareStatement(
                "DELETE FROM utilisateur WHERE id=? AND role_id=(SELECT id FROM role WHERE"
                    + " nom='patient') AND EXISTS(SELECT 1 FROM patient WHERE"
                    + " utilisateur_id=utilisateur.id)")) {
      s.setLong(1, id);
      return s.executeUpdate() == 1;
    } catch (SQLException e) {
      throw failure(e);
    }
  }

  private RuntimeException failure(SQLException e) {
    if("23503".equals(e.getSQLState()))
      return new IllegalArgumentException("Ce patient possède des consultations et ne peut pas être supprimé.");
    if ("23505".equals(e.getSQLState()))
      return new IllegalArgumentException("Cette adresse mail est déjà utilisée.");
    return new IllegalStateException("Erreur de base de données", e);
  }
}
