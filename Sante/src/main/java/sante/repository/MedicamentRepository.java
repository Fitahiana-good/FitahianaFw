package sante.repository;

import java.util.List;
import sante.model.Medicament;

public class MedicamentRepository {
  private final Database db;
  public MedicamentRepository(Database db) { this.db=db; }
  public List<Medicament> list() { return Jdbc.list(db,"SELECT id,libelle FROM medicament ORDER BY libelle,id",r->new Medicament(r.getLong(1),r.getString(2))); }
  public Medicament find(long id) { return Jdbc.first(Jdbc.list(db,"SELECT id,libelle FROM medicament WHERE id=?",r->new Medicament(r.getLong(1),r.getString(2)),id)); }
  public long save(Long id,String libelle) {
    libelle=sante.helper.FormValidation.text(libelle,"Libellé du médicament",160);
    if (id==null) return Jdbc.insert(db,"INSERT INTO medicament(libelle) VALUES(?)",libelle);
    if (!Jdbc.execute(db,"UPDATE medicament SET libelle=? WHERE id=?",libelle,id)) throw new IllegalArgumentException("Médicament introuvable.");
    return id;
  }
  public boolean delete(long id) { return Jdbc.execute(db,"DELETE FROM medicament WHERE id=?",id); }
}
