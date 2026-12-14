package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.PatientDto;

@Controller
public class PatientController {
  @UrlMapping("/api/patients/getAll")
  public Fitahianafw.model.JsonResponse getAll(HttpServletRequest request) {
    var patients =
        Application.get(request).patients.getAllPatients().stream()
            .map(sante.dto.PatientApiDto::from)
            .toList();
    return sante.helper.Json.response(200, patients);
  }

  @UrlMapping("/api/patients/findById")
  public Fitahianafw.model.JsonResponse findById(String id, HttpServletRequest request) {
    long patientId;
    try {
      patientId = Long.parseLong(id);
      if (patientId <= 0) throw new NumberFormatException();
    } catch (NumberFormatException e) {
      return sante.helper.Json.error(400, "Identifiant patient invalide.");
    }
    var patient = Application.get(request).patients.find(patientId);
    return patient == null
        ? sante.helper.Json.error(404, "Patient introuvable.")
        : sante.helper.Json.response(200, sante.dto.PatientApiDto.from(patient));
  }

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
        : new ModelView("/WEB-INF/views/detailPatient")
            .addObject("patient", user)
            .addObject("qrCodeUrl", Application.get(request).cdn.patientQrCode(user.getId()));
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
