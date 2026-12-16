package sante.service;

import java.util.List;
import sante.dto.PatientDto;
import sante.helper.PatientHelper;
import sante.model.Utilisateur;
import sante.repository.UtilisateurRepository;
import sante.security.PasswordHasher;

public class PatientService {
  private final UtilisateurRepository repository;
  private final PasswordHasher hasher = new PasswordHasher();

  public PatientService(UtilisateurRepository repository) {
    this.repository = repository;
  }

  public List<Utilisateur> getAllPatients() {
    return repository.getAllPatients();
  }

  public Utilisateur find(long id) {
    return repository.findPatient(id);
  }

  public long save(Long id, PatientDto dto) {
    String error = PatientHelper.validate(dto, id == null);
    if (error != null) throw new IllegalArgumentException(error);
    PatientHelper.normalize(dto);
    if (id == null) return repository.createPatient(dto, hasher.hash(dto.getPassword()));
    else if (!repository.updatePatient(
        id,
        dto,
        dto.getPassword() == null || dto.getPassword().isEmpty()
            ? null
            : hasher.hash(dto.getPassword())))
      throw new IllegalArgumentException("Patient introuvable.");
    return id;
  }

  public boolean delete(long id) {
    return repository.deletePatient(id);
  }
}
