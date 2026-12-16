package sante.repository;

import java.util.List;
import sante.model.Medecin;

public class MedecinRepository {
  private final Database db;
  public MedecinRepository(Database db) { this.db=db; }
  public void synchronize() {
    Jdbc.execute(db,"INSERT INTO medecin(utilisateur_id) SELECT u.id FROM utilisateur u JOIN role r ON r.id=u.role_id WHERE r.nom='medecin' AND NOT EXISTS(SELECT 1 FROM medecin m WHERE m.utilisateur_id=u.id)");
  }
  public Medecin findByAccountId(long id) {
    return Jdbc.first(Jdbc.list(db,"SELECT m.id,m.utilisateur_id,u.nom,m.specialite FROM medecin m JOIN utilisateur u ON u.id=m.utilisateur_id JOIN role r ON r.id=u.role_id WHERE u.id=? AND r.nom='medecin'",r->new Medecin(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4)),id));
  }
}
