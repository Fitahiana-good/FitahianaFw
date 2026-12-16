package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.*;

@Controller
public class CatalogueController {
  @UrlMapping("/medicaments")
  public ModelView list(HttpServletRequest request) {
    return new ModelView("/WEB-INF/views/medicamentList").addObject("medicaments",Application.get(request).medicaments.list());
  }
  @UrlMapping("/medicaments/create")
  public ModelView create() { return medicineForm(null,new MedicamentFormDto()); }
  @UrlMapping("/medicaments/edit")
  public ModelView edit(long id,HttpServletRequest request) {
    var med=Application.get(request).medicaments.find(id);
    if(med==null) return missing();
    var dto=new MedicamentFormDto(); dto.setLibelle(med.libelle());
    return medicineForm(id,dto);
  }
  @UrlMapping("/medicaments/detail")
  public ModelView detail(long id,HttpServletRequest request) {
    var med=Application.get(request).medicaments.find(id);
    return med==null?missing():new ModelView("/WEB-INF/views/medicamentDetail").addObject("medicament",med);
  }
  @UrlMapping(value="/medicaments/save",httpMethod=UrlHTTPMethod.POST)
  public ModelView save(Long id,MedicamentFormDto dto,HttpServletRequest request) {
    try {
      long saved=Application.get(request).medicaments.save(id,dto.getLibelle());
      return ModelView.redirect("/medicaments/detail?id="+saved);
    } catch(IllegalArgumentException e) { return medicineForm(id,dto).addObject("error",e.getMessage()); }
  }
  @UrlMapping(value="/medicaments/delete",httpMethod=UrlHTTPMethod.POST)
  public ModelView delete(long id,HttpServletRequest request) {
    try {
      return Application.get(request).medicaments.delete(id)?ModelView.redirect("/medicaments"):missing();
    } catch(IllegalArgumentException e) {
      return new ModelView("/WEB-INF/views/message").addObject("error",e.getMessage());
    }
  }
  @UrlMapping("/etablissements")
  public ModelView establishments(HttpServletRequest request) {
    return new ModelView("/WEB-INF/views/etablissementList").addObject("etablissements",Application.get(request).etablissements.list());
  }
  @UrlMapping("/etablissements/create")
  public ModelView createEstablishment() {
    return new ModelView("/WEB-INF/views/etablissementForm").addObject("form",new EtablissementFormDto());
  }
  @UrlMapping(value="/etablissements/save",httpMethod=UrlHTTPMethod.POST)
  public ModelView saveEstablishment(EtablissementFormDto dto,HttpServletRequest request) {
    try {
      Application.get(request).etablissements.create(dto.getNom(),dto.getAdresse());
      return ModelView.redirect("/etablissements");
    } catch(IllegalArgumentException e) {
      return new ModelView("/WEB-INF/views/etablissementForm").addObject("form",dto).addObject("error",e.getMessage());
    }
  }
  private ModelView medicineForm(Long id,MedicamentFormDto dto) {
    return new ModelView("/WEB-INF/views/medicamentForm").addObject("id",id).addObject("form",dto);
  }
  private ModelView missing() {
    return new ModelView("/WEB-INF/views/message").addObject("error","Médicament introuvable.");
  }
}
