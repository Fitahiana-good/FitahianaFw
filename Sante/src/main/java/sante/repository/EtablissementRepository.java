package sante.repository;

import java.util.List;
import sante.model.Etablissement;

public class EtablissementRepository {
  private final Database db;
  public EtablissementRepository(Database db) { this.db=db; }
  public List<Etablissement> list() { return Jdbc.list(db,"SELECT id,nom,adresse FROM etablissement ORDER BY nom,id",r->new Etablissement(r.getLong(1),r.getString(2),r.getString(3))); }
  public Etablissement find(long id) { return Jdbc.first(Jdbc.list(db,"SELECT id,nom,adresse FROM etablissement WHERE id=?",r->new Etablissement(r.getLong(1),r.getString(2),r.getString(3)),id)); }
  public long create(String nom,String adresse) {
    nom=sante.helper.FormValidation.text(nom,"Nom de l’établissement",160);
    adresse=adresse==null?"":adresse.trim();
    if (adresse.length()>300) throw new IllegalArgumentException("Adresse : 300 caractères maximum.");
    return Jdbc.insert(db,"INSERT INTO etablissement(nom,adresse) VALUES(?,?)",nom,adresse);
  }
}
