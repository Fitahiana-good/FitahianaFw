package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.PatientDto;

@Controller
public class PatientController {
  @UrlMapping("/patients")
  public ModelView listerPatient(HttpServletRequest request) {
    return new ModelView("/WEB-INF/views/listePatient")
        .addObject("patients", Application.get(request).patients.getAllPatients());
  }

  @UrlMapping("/patients/create")
  public ModelView create() {
    return form(null, new PatientDto());
  }

  @UrlMapping("/patients/edit")
  public ModelView edit(long id, HttpServletRequest request) {
    var user = Application.get(request).patients.find(id);
    if (user == null) return missing();
    var dto = new PatientDto();
    dto.setNom(user.getNom());
    dto.setEmail(user.getEmail());
    return form(id, dto);
  }

  @UrlMapping("/patients/detail")
  public ModelView detail(long id, HttpServletRequest request) {
    var user = Application.get(request).patients.find(id);
    return user == null
        ? missing()
        : new ModelView("/WEB-INF/views/detailPatient").addObject("patient", user);
  }

  @UrlMapping(value = "/patients/save", httpMethod = UrlHTTPMethod.POST)
  public ModelView save(Long id, PatientDto dto, HttpServletRequest request) {
    try {
      Application.get(request).patients.save(id, dto);
      return ModelView.redirect("/patients");
    } catch (IllegalArgumentException e) {
      dto.setPassword(null);
      return form(id, dto).addObject("error", e.getMessage());
    }
  }

  @UrlMapping(value = "/patients/delete", httpMethod = UrlHTTPMethod.POST)
  public ModelView delete(long id, HttpServletRequest request) {
    return Application.get(request).patients.delete(id)
        ? ModelView.redirect("/patients")
        : missing();
  }

  private ModelView form(Long id, PatientDto dto) {
    return new ModelView("/WEB-INF/views/patientForm")
        .addObject("id", id)
        .addObject("patient", dto);
  }

  private ModelView missing() {
    return new ModelView("/WEB-INF/views/message").addObject("error", "Patient introuvable.");
  }
}
