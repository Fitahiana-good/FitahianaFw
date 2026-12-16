package sante.repository;

import java.util.List;
import sante.model.Parametre;

public class ParametreRepository {
  private final Database db;
  public ParametreRepository(Database db) { this.db=db; }
  public List<Parametre> list() {
    return Jdbc.list(db,"SELECT id,code,libelle,unite FROM parametre ORDER BY id",r->new Parametre(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)));
  }
}
