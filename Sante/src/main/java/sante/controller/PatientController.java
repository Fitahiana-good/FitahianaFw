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
        Application.get(request).patientRecords.list().stream()
            .map(p -> new sante.dto.PatientApiDto(p.utilisateurId(),p.nom(),p.email()))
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
    var user=(sante.model.Utilisateur)request.getAttribute("currentUser");
    if(!"medecin".equals(user.getRole()) && user.getId()!=patientId)
      return sante.helper.Json.error(403,"Cette fiche ne vous est pas accessible.");
    var patient = Application.get(request).consultations.findById(patientId);
    return patient == null
        ? sante.helper.Json.error(404, "Patient introuvable.")
        : sante.helper.Json.response(200, patient);
  }

  @UrlMapping("/patients")
  public ModelView listerPatient(HttpServletRequest request) {
    Object warning = request.getSession().getAttribute("patientWarning");
    request.getSession().removeAttribute("patientWarning");
    return new ModelView("/WEB-INF/views/listePatient")
        .addObject("warning", warning)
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
            .addObject("consultations", Application.get(request).consultations.findById(id).consultations())
            .addObject("qrCodeUrl", Application.get(request).cdn.patientQrCode(user.getId()));
  }

  @UrlMapping(value = "/patients/save", httpMethod = UrlHTTPMethod.POST)
  public ModelView save(Long id, PatientDto dto, HttpServletRequest request) {
    try {
      var application = Application.get(request);
      long savedId = application.patients.save(id, dto);
      if (id == null) {
        try {
          application.messages.send(application.messages.patientQueue(), Long.toString(savedId));
        } catch (org.springframework.amqp.AmqpException e) {
          // La transaction SQL est déjà validée : ne pas inviter à créer un doublon.
          request.getServletContext().log(
              "Patient " + savedId + " enregistré ; publication RabbitMQ échouée.", e);
          request.getSession().setAttribute("patientWarning",
              "Patient enregistré. La génération du QR est différée ; le programme de rattrapage pourra le créer.");
        }
      }
      return ModelView.redirect("/patients");
    } catch (IllegalArgumentException e) {
      dto.setPassword(null);
      return form(id, dto).addObject("error", e.getMessage());
    }
  }

  @UrlMapping(value = "/patients/delete", httpMethod = UrlHTTPMethod.POST)
  public ModelView delete(long id, HttpServletRequest request) {
    try {
      return Application.get(request).patients.delete(id)
        ? ModelView.redirect("/patients")
        : missing();
    } catch(IllegalArgumentException e) {
      return new ModelView("/WEB-INF/views/message").addObject("error",e.getMessage());
    }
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
