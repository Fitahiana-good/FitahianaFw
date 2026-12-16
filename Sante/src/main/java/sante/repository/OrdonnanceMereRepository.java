package sante.repository;

import java.sql.*;
import sante.model.OrdonnanceMere;

public class OrdonnanceMereRepository {
  private final Database db;
  public OrdonnanceMereRepository(Database db) { this.db=db; }
  public long insert(Connection c,long consultationId) throws SQLException {
    return Jdbc.insert(c,"INSERT INTO ordonnance_mere(consultation_id) VALUES(?)",consultationId);
  }
  public OrdonnanceMere findByConsultation(long id) {
    return Jdbc.first(Jdbc.list(db,"SELECT id,consultation_id FROM ordonnance_mere WHERE consultation_id=?",r->new OrdonnanceMere(r.getLong(1),r.getLong(2)),id));
  }
}
