package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.*;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.*;
import sante.helper.*;
import sante.model.Utilisateur;

@Controller
public class ConsultationController {
  @UrlMapping("/consultations/create")
  public ModelView showConsultationForm(String patientId,HttpServletRequest request) {
    var dto=new ConsultationFormDto();
    dto.setPatientId(patientId);
    return form(dto,request);
  }

  @UrlMapping(value="/consultations/save",httpMethod=UrlHTTPMethod.POST)
  public ModelView save(ConsultationFormDto dto,HttpServletRequest request) {
    try {
      dto.bindLines(request);
      var doctor=(Utilisateur)request.getAttribute("currentUser");
      long id=Application.get(request).consultations.create(doctor.getId(),dto);
      return ModelView.redirect("/consultations/detail?id="+id);
    } catch(IllegalArgumentException e) {
      return form(dto,request).addObject("error",e.getMessage());
    }
  }

  private ModelView form(ConsultationFormDto dto,HttpServletRequest request) {
    var app=Application.get(request);
    return new ModelView("/WEB-INF/views/consultationForm").addObject("form",dto)
        .addObject("patients",app.patientRecords.list()).addObject("parametres",app.parametres.list())
        .addObject("etablissements",app.etablissements.list()).addObject("medicaments",app.medicaments.list());
  }

  @UrlMapping("/consultations/detail")
  public ModelView detail(long id,HttpServletRequest request) {
    var detail=Application.get(request).consultations.getConsultationDetails(id);
    return detail==null?new ModelView("/WEB-INF/views/message").addObject("error","Consultation introuvable.")
        :new ModelView("/WEB-INF/views/consultationDetail").addObject("consultation",detail);
  }

  @UrlMapping("/api/patients/consultations")
  public JsonResponse list(String id,HttpServletRequest request) {
    try {
      long patientId=FormValidation.id(id,"Patient");
      if(!allowed(patientId,request)) return Json.error(403,"Cette fiche ne vous est pas accessible.");
      var patient=Application.get(request).consultations.findById(patientId);
      return patient==null?Json.error(404,"Patient introuvable."):Json.response(200,patient.consultations());
    } catch(IllegalArgumentException e) { return Json.error(400,e.getMessage()); }
  }

  @UrlMapping("/api/consultations/getConsultationDetails")
  public JsonResponse getConsultationDetails(String id,String patientId,HttpServletRequest request) {
    try {
      long consultationId=FormValidation.id(id,"Consultation");
      long accountId=FormValidation.id(patientId,"Patient");
      if(!allowed(accountId,request)) return Json.error(403,"Cette fiche ne vous est pas accessible.");
      var detail=Application.get(request).consultations.getConsultationDetails(consultationId,accountId);
      return detail==null?Json.error(404,"Consultation introuvable."):Json.response(200,detail);
    } catch(IllegalArgumentException e) { return Json.error(400,e.getMessage()); }
  }

  private boolean allowed(long patientId,HttpServletRequest request) {
    var user=(Utilisateur)request.getAttribute("currentUser");
    return "medecin".equals(user.getRole()) || user.getId()==patientId;
  }
}
