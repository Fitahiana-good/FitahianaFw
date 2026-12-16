package sante.repository;

import java.sql.*;
import java.util.List;
import sante.model.*;
import sante.dto.ConsultationSummaryDto;

public class ConsultationMereRepository {
  private final Database db;
  public ConsultationMereRepository(Database db) { this.db=db; }
  public long create(ConsultationMere consultation,List<ConsultationFille> mesures,List<OrdonnanceFille> prescriptions) {
    try (var c=db.open()) {
      c.setAutoCommit(false);
      try {
        long id=insert(c,consultation);
        var filles=new ConsultationFilleRepository(db);
        for(var v:mesures) filles.insert(c,new ConsultationFille(0,id,v.parametreId(),v.valeur()));
        long ordonnance=new OrdonnanceMereRepository(db).insert(c,id);
        var lignes=new OrdonnanceFilleRepository(db);
        for(var v:prescriptions) lignes.insert(c,new OrdonnanceFille(0,ordonnance,v.medicamentId(),v.posologie(),v.nombreJours()));
        c.commit();
        return id;
      } catch(SQLException | RuntimeException e) {
        c.rollback();
        throw e;
      }
    } catch(SQLException e) { throw Jdbc.failure(e); }
  }
  public long insert(Connection c,ConsultationMere value) throws SQLException {
    return Jdbc.insert(c,"INSERT INTO consultation_mere(patient_id,medecin_id,etablissement_id,date_heure) VALUES(?,?,?,?)",value.patientId(),value.medecinId(),value.etablissementId(),Timestamp.valueOf(value.dateHeure()));
  }
  public ConsultationMere find(long id) {
    return Jdbc.first(Jdbc.list(db,"SELECT id,patient_id,medecin_id,etablissement_id,date_heure FROM consultation_mere WHERE id=?",r->new ConsultationMere(r.getLong(1),r.getLong(2),r.getLong(3),r.getLong(4),r.getTimestamp(5).toLocalDateTime()),id));
  }
  public List<ConsultationSummaryDto> listByPatientAccount(long accountId) {
    return Jdbc.list(db,"SELECT c.id,c.date_heure,m.id AS medecin_id,m.utilisateur_id,u.nom,m.specialite,e.id AS etablissement_id,e.nom AS etablissement_nom,e.adresse FROM consultation_mere c JOIN patient p ON p.id=c.patient_id JOIN medecin m ON m.id=c.medecin_id JOIN utilisateur u ON u.id=m.utilisateur_id JOIN etablissement e ON e.id=c.etablissement_id WHERE p.utilisateur_id=? ORDER BY c.date_heure DESC,c.id DESC",r->new ConsultationSummaryDto(r.getLong("id"),r.getTimestamp("date_heure").toLocalDateTime().toString(),new Medecin(r.getLong("medecin_id"),r.getLong("utilisateur_id"),r.getString("nom"),r.getString("specialite")),new Etablissement(r.getLong("etablissement_id"),r.getString("etablissement_nom"),r.getString("adresse"))),accountId);
  }
  public Medecin doctor(long id) {
    return Jdbc.first(Jdbc.list(db,"SELECT m.id,m.utilisateur_id,u.nom,m.specialite FROM medecin m JOIN utilisateur u ON u.id=m.utilisateur_id WHERE m.id=?",r->new Medecin(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4)),id));
  }
}
