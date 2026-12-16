package sante.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import sante.dto.*;
import sante.helper.FormValidation;
import sante.model.*;
import sante.repository.*;

public class ConsultationService {
  private final PatientRepository patients;
  private final MedecinRepository medecins;
  private final ParametreRepository parametres;
  private final EtablissementRepository etablissements;
  private final MedicamentRepository medicaments;
  private final ConsultationMereRepository consultations;
  private final ConsultationFilleRepository mesures;
  private final OrdonnanceMereRepository ordonnances;
  private final OrdonnanceFilleRepository prescriptions;

  public ConsultationService(Database db) {
    patients=new PatientRepository(db); medecins=new MedecinRepository(db);
    parametres=new ParametreRepository(db); etablissements=new EtablissementRepository(db);
    medicaments=new MedicamentRepository(db); consultations=new ConsultationMereRepository(db);
    mesures=new ConsultationFilleRepository(db); ordonnances=new OrdonnanceMereRepository(db);
    prescriptions=new OrdonnanceFilleRepository(db);
  }

  public long create(long doctorAccountId,ConsultationFormDto form) {
    Medecin doctor=medecins.findByAccountId(doctorAccountId);
    if(doctor==null) throw new IllegalArgumentException("Médecin authentifié requis.");
    long patientId=FormValidation.id(form.getPatientId(),"Patient");
    long etablissementId=FormValidation.id(form.getEtablissementId(),"Établissement");
    if(patients.findById(patientId)==null) throw new IllegalArgumentException("Patient introuvable.");
    if(etablissements.find(etablissementId)==null) throw new IllegalArgumentException("Établissement introuvable.");
    LocalDateTime date;
    try {
      date=LocalDateTime.parse(form.getDateHeure());
      if(date.getYear()<1900 || date.getYear()>9999) throw new DateTimeParseException("Année", "",0);
    } catch(DateTimeParseException | NullPointerException e) {
      throw new IllegalArgumentException("Date et heure de consultation invalides.");
    }
    var definitions=parametres.list();
    Map<Long,Parametre> byId=new HashMap<>();
    for(var p:definitions) byId.put(p.id(),p);
    Set<Long> seen=new HashSet<>();
    List<ConsultationFille> values=new ArrayList<>();
    if(form.getParametres().size()>32) throw new IllegalArgumentException("Trop de paramètres.");
    for(var input:form.getParametres()) {
      long id=FormValidation.id(input.parametreId(),"Paramètre");
      Parametre p=byId.get(id);
      if(p==null || !seen.add(id)) throw new IllegalArgumentException("Paramètre inconnu ou répété.");
      String value=FormValidation.text(input.valeur(),p.libelle(),80);
      if("tension".equals(p.code())) {
        if(!value.matches("[1-9][0-9]{0,3}/[1-9][0-9]{0,3}"))
          throw new IllegalArgumentException("Tension : deux nombres positifs séparés par / (ex. 120/80).");
      } else {
        value=value.replace(',','.');
        if(!value.matches("[0-9]{1,5}(\\.[0-9]{1,3})?") || new BigDecimal(value).signum()<=0
            || ("pouls".equals(p.code()) && new BigDecimal(value).stripTrailingZeros().scale()>0))
          throw new IllegalArgumentException(p.libelle()+" : nombre positif"+("pouls".equals(p.code())?" entier":"")+" attendu.");
      }
      values.add(new ConsultationFille(0,0,id,value));
    }
    if(!seen.equals(byId.keySet())) throw new IllegalArgumentException("Renseigner tous les paramètres de la consultation.");
    if(form.getOrdonnances().size()>50) throw new IllegalArgumentException("50 lignes d’ordonnance maximum.");
    List<OrdonnanceFille> lines=new ArrayList<>();
    for(var input:form.getOrdonnances()) {
      if(blank(input.medicamentId()) && blank(input.posologie()) && blank(input.nombreJours())) continue;
      long id=FormValidation.id(input.medicamentId(),"Médicament");
      if(medicaments.find(id)==null) throw new IllegalArgumentException("Médicament introuvable.");
      String posologie=FormValidation.text(input.posologie(),"Posologie",500);
      long jours=FormValidation.id(input.nombreJours(),"Nombre de jours");
      if(jours>3650) throw new IllegalArgumentException("Nombre de jours : 1 à 3650.");
      lines.add(new OrdonnanceFille(0,0,id,posologie,(int)jours));
    }
    return consultations.create(new ConsultationMere(0,patientId,doctor.id(),etablissementId,date),values,lines);
  }

  private static boolean blank(String value) { return value==null || value.isBlank(); }

  public PatientFileDto findById(long accountId) {
    Patient patient=patients.findByAccountId(accountId);
    return patient==null?null:new PatientFileDto(patient.utilisateurId(),patient.nom(),patient.email(),consultations.listByPatientAccount(accountId));
  }

  public ConsultationDetailsDto getConsultationDetails(long id,long patientAccountId) {
    var c=consultations.find(id);
    if(c==null) return null;
    Patient patient=patients.findById(c.patientId());
    if(patient==null || patient.utilisateurId()!=patientAccountId) return null;
    var ordonnance=ordonnances.findByConsultation(id);
    return new ConsultationDetailsDto(c.id(),c.dateHeure().toString(),
        new PatientApiDto(patient.utilisateurId(),patient.nom(),patient.email()),
        consultations.doctor(c.medecinId()),etablissements.find(c.etablissementId()),mesures.list(id),
        new ConsultationDetailsDto.Ordonnance(ordonnance.id(),prescriptions.list(ordonnance.id())));
  }

  public ConsultationDetailsDto getConsultationDetails(long id) {
    var c=consultations.find(id);
    if(c==null) return null;
    var patient=patients.findById(c.patientId());
    return getConsultationDetails(id,patient.utilisateurId());
  }
}
