package sante.service;

import sante.helper.PatientHelper;
import sante.model.Utilisateur;
import sante.repository.UtilisateurRepository;

public class UtilisateurService {
  private final UtilisateurRepository repository;

  public UtilisateurService(UtilisateurRepository repository) {
    this.repository = repository;
  }

  public Utilisateur findByEmail(String email) {
    return repository.findByEmail(PatientHelper.email(email));
  }
}
