package sante.dto;

import java.util.List;
import sante.model.*;

public record ConsultationDetailsDto(long id,String dateHeure,PatientApiDto patient,Medecin medecin,
    Etablissement etablissement,List<Mesure> parametres,Ordonnance ordonnance) {
  public record Mesure(long parametreId,String code,String libelle,String unite,String valeur) {}
  public record Prescription(long id,Medicament medicament,String posologie,int nombreJours) {}
  public record Ordonnance(long id,List<Prescription> lignes) {}
}
