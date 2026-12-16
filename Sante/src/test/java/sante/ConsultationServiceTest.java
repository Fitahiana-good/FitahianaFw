package sante;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.*;
import sante.dto.*;
import sante.helper.Json;
import sante.model.*;
import sante.repository.*;
import sante.service.ConsultationService;

class ConsultationServiceTest {
  Database db;
  UtilisateurRepository users;
  PatientRepository patients;
  MedicamentRepository medicaments;
  ConsultationService service;
  long doctor,account,patient,etablissement,medicament;

  @BeforeEach void setup() {
    db=new Database("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa",""); db.initialize();
    users=new UtilisateurRepository(db);
    users.bootstrapDoctor("Docteur Test","doctor@example.test","secret-hash");
    doctor=users.findByEmail("doctor@example.test").getId();
    new MedecinRepository(db).synchronize();
    var dto=new PatientDto(); dto.setNom("Aina"); dto.setEmail("aina@example.test");
    account=users.createPatient(dto,"secret-patient-hash");
    patients=new PatientRepository(db); patient=patients.findByAccountId(account).id();
    etablissement=new EtablissementRepository(db).create("Clinique Test","Adresse test");
    medicaments=new MedicamentRepository(db); medicament=medicaments.save(null,"Médicament de test");
    service=new ConsultationService(db);
  }

  ConsultationFormDto form() {
    var f=new ConsultationFormDto(); f.setPatientId(Long.toString(patient));
    f.setEtablissementId(Long.toString(etablissement)); f.setDateHeure("2026-12-16T10:30");
    var values=Map.of("pouls","72","temperature","36,8","tension","120/80","poids","65.2");
    for(var p:new ParametreRepository(db).list())
      f.getParametres().add(new ConsultationFormDto.ParametreInput(Long.toString(p.id()),values.get(p.code())));
    f.getOrdonnances().add(new ConsultationFormDto.OrdonnanceInput(Long.toString(medicament),"Texte libre <test>","5"));
    return f;
  }

  long count(String table) throws Exception {
    try(var c=db.open();var s=c.createStatement();var r=s.executeQuery("SELECT COUNT(*) FROM "+table)) {
      r.next(); return r.getLong(1);
    }
  }

  @Test void storesCompleteConsultationWithAuthenticatedDoctorAndMultiplePrescriptions() throws Exception {
    long second=medicaments.save(null,"Second médicament");
    var f=form(); f.getOrdonnances().add(new ConsultationFormDto.OrdonnanceInput(Long.toString(second),"Autre texte","2"));
    long id=service.create(doctor,f);
    var detail=service.getConsultationDetails(id,account);
    assertEquals(doctor,detail.medecin().utilisateurId());
    assertEquals(account,detail.patient().id()); assertNotEquals(account,patient);
    assertEquals(4,detail.parametres().size()); assertEquals(2,detail.ordonnance().lignes().size());
    assertEquals("36.8",detail.parametres().stream().filter(p->p.code().equals("temperature")).findFirst().orElseThrow().valeur());
    assertNull(service.getConsultationDetails(id,99999));
    assertEquals(id,service.findById(account).consultations().get(0).id());
    assertFalse(Json.response(200,detail).body().contains("secret-"));
    assertEquals(1,count("consultation_mere")); assertEquals(1,count("ordonnance_mere"));
  }

  @Test void rejectsInvalidFormsBeforeWritingAnyRows() throws Exception {
    List<java.util.function.Consumer<ConsultationFormDto>> invalid=List.of(
        f->f.setPatientId("99999"),f->f.setEtablissementId("99999"),f->f.setDateHeure("bad-date"),
        f->f.getParametres().remove(0),f->f.getParametres().add(f.getParametres().get(0)),
        f->f.getParametres().set(0,new ConsultationFormDto.ParametreInput(f.getParametres().get(0).parametreId(),"NaN")),
        f->f.getOrdonnances().set(0,new ConsultationFormDto.OrdonnanceInput("99999","texte","5")),
        f->f.getOrdonnances().set(0,new ConsultationFormDto.OrdonnanceInput(Long.toString(medicament),"","5")),
        f->f.getOrdonnances().set(0,new ConsultationFormDto.OrdonnanceInput(Long.toString(medicament),"texte","0")));
    for(var change:invalid) { var f=form(); change.accept(f); assertThrows(IllegalArgumentException.class,()->service.create(doctor,f)); }
    assertThrows(IllegalArgumentException.class,()->service.create(account,form()));
    assertEquals(0,count("consultation_mere")); assertEquals(0,count("consultation_fille"));
    assertEquals(0,count("ordonnance_mere")); assertEquals(0,count("ordonnance_fille"));
  }

  @Test void rollsBackAllTablesWhenLastPrescriptionInsertFails() throws Exception {
    var repository=new ConsultationMereRepository(db);
    long doctorId=new MedecinRepository(db).findByAccountId(doctor).id();
    long parametreId=new ParametreRepository(db).list().get(0).id();
    assertThrows(IllegalArgumentException.class,()->repository.create(
        new ConsultationMere(0,patient,doctorId,etablissement,LocalDateTime.now()),
        List.of(new ConsultationFille(0,0,parametreId,"72")),
        List.of(new OrdonnanceFille(0,0,medicament,"texte",5),new OrdonnanceFille(0,0,99999,"invalide",5))));
    for(String table:List.of("consultation_mere","consultation_fille","ordonnance_mere","ordonnance_fille")) assertEquals(0,count(table));
  }

  @Test void preservesHistoryAndSupportsMedicineCrudAndSchemaRestart() throws Exception {
    long id=service.create(doctor,form());
    assertThrows(IllegalArgumentException.class,()->users.deletePatient(account));
    assertThrows(IllegalArgumentException.class,()->medicaments.delete(medicament));
    medicaments.save(medicament,"Libellé modifié");
    assertEquals("Libellé modifié",medicaments.find(medicament).libelle());
    long unused=medicaments.save(null,"À supprimer"); assertTrue(medicaments.delete(unused)); assertNull(medicaments.find(unused));
    assertThrows(IllegalArgumentException.class,()->medicaments.save(null,"Libellé modifié"));
    db.initialize(); new MedecinRepository(db).synchronize();
    assertEquals(4,new ParametreRepository(db).list().size()); assertEquals(1,count("medecin"));
    assertNotNull(service.getConsultationDetails(id,account));
  }

  @Test void listsNewestFirstAndAllowsConsultationWithoutPrescription() {
    var f=form(); f.getOrdonnances().clear(); long first=service.create(doctor,f);
    f.setDateHeure("2026-12-17T10:30"); long second=service.create(doctor,f);
    assertTrue(service.getConsultationDetails(first,account).ordonnance().lignes().isEmpty());
    assertEquals(List.of(second,first),service.findById(account).consultations().stream().map(ConsultationSummaryDto::id).toList());
  }
}
