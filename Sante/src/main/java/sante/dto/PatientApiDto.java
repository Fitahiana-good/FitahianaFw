package sante.dto;

import sante.model.Utilisateur;

/** Liste blanche des informations exposées par les API. */
public record PatientApiDto(long id, String nom, String email) {
  public static PatientApiDto from(Utilisateur user) {
    return new PatientApiDto(user.getId(), user.getNom(), user.getEmail());
  }
}
