package sante.repository;

import java.sql.*;
import java.util.List;
import sante.model.ConsultationFille;
import sante.dto.ConsultationDetailsDto.Mesure;

public class ConsultationFilleRepository {
  private final Database db;
  public ConsultationFilleRepository(Database db) { this.db=db; }
  public void insert(Connection c,ConsultationFille v) throws SQLException {
    Jdbc.insert(c,"INSERT INTO consultation_fille(consultation_id,parametre_id,valeur) VALUES(?,?,?)",v.consultationId(),v.parametreId(),v.valeur());
  }
  public List<Mesure> list(long id) {
    return Jdbc.list(db,"SELECT p.id,p.code,p.libelle,p.unite,f.valeur FROM consultation_fille f JOIN parametre p ON p.id=f.parametre_id WHERE f.consultation_id=? ORDER BY p.id",r->new Mesure(r.getLong(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5)),id);
  }
}
