package sante.dto;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

public class ConsultationFormDto {
  private String patientId,etablissementId;
  private String dateHeure=java.time.LocalDateTime.now().withSecond(0).withNano(0).toString();
  // Le binder du framework gère les scalaires ; les lignes répétées sont liées explicitement.
  private final List<ParametreInput> parametres=new ArrayList<>();
  private final List<OrdonnanceInput> ordonnances=new ArrayList<>();
  public record ParametreInput(String parametreId,String valeur) {}
  public record OrdonnanceInput(String medicamentId,String posologie,String nombreJours) {}
  public String getPatientId() { return patientId; }
  public void setPatientId(String v) { patientId=v; }
  public String getEtablissementId() { return etablissementId; }
  public void setEtablissementId(String v) { etablissementId=v; }
  public String getDateHeure() { return dateHeure; }
  public void setDateHeure(String v) { dateHeure=v; }
  public List<ParametreInput> getParametres() { return parametres; }
  public List<OrdonnanceInput> getOrdonnances() { return ordonnances; }
  public String valeur(long id) {
    return parametres.stream().filter(p->Long.toString(id).equals(p.parametreId())).map(ParametreInput::valeur).findFirst().orElse("");
  }
  public void bindLines(HttpServletRequest request) {
    String[] ids=values(request,"parametreId"),vals=values(request,"valeur");
    String[] meds=values(request,"medicamentId"),pos=values(request,"posologie"),jours=values(request,"nombreJours");
    if (ids.length!=vals.length || meds.length!=pos.length || meds.length!=jours.length
        || ids.length>32 || meds.length>50)
      throw new IllegalArgumentException("Lignes de consultation invalides ou trop nombreuses.");
    parametres.clear(); ordonnances.clear();
    for(int i=0;i<ids.length;i++) parametres.add(new ParametreInput(ids[i],vals[i]));
    for(int i=0;i<meds.length;i++) ordonnances.add(new OrdonnanceInput(meds[i],pos[i],jours[i]));
  }
  private static String[] values(HttpServletRequest request,String name) {
    String[] values=request.getParameterValues(name);
    return values==null?new String[0]:values;
  }
}
