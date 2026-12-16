package sante.repository;

import java.util.List;
import sante.model.Patient;

public class PatientRepository {
  private final Database db;
  private static final String SELECT="SELECT p.id,u.id AS utilisateur_id,u.nom,u.email FROM patient p JOIN utilisateur u ON u.id=p.utilisateur_id JOIN role r ON r.id=u.role_id WHERE r.nom='patient'";
  public PatientRepository(Database db) { this.db=db; }
  private List<Patient> query(String suffix,Object... args) {
    return Jdbc.list(db,SELECT+suffix,r->new Patient(r.getLong("id"),r.getLong("utilisateur_id"),r.getString("nom"),r.getString("email")),args);
  }
  public List<Patient> list() { return query(" ORDER BY u.nom,u.id"); }
  public Patient findById(long id) { return Jdbc.first(query(" AND p.id=?",id)); }
  public Patient findByAccountId(long id) { return Jdbc.first(query(" AND u.id=?",id)); }
}
