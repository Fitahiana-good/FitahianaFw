package sante.repository;

import java.sql.*;
import java.util.List;
import sante.model.OrdonnanceFille;
import sante.dto.ConsultationDetailsDto.Prescription;

public class OrdonnanceFilleRepository {
  private final Database db;
  public OrdonnanceFilleRepository(Database db) { this.db=db; }
  public void insert(Connection c,OrdonnanceFille v) throws SQLException {
    Jdbc.insert(c,"INSERT INTO ordonnance_fille(ordonnance_id,medicament_id,posologie,nombre_jours) VALUES(?,?,?,?)",v.ordonnanceId(),v.medicamentId(),v.posologie(),v.nombreJours());
  }
  public List<Prescription> list(long id) {
    return Jdbc.list(db,"SELECT f.id,m.id,m.libelle,f.posologie,f.nombre_jours FROM ordonnance_fille f JOIN medicament m ON m.id=f.medicament_id WHERE f.ordonnance_id=? ORDER BY f.id",r->new Prescription(r.getLong(1),new sante.model.Medicament(r.getLong(2),r.getString(3)),r.getString(4),r.getInt(5)),id);
  }
}
