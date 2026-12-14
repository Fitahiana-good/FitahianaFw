package sante.helper;

import java.util.Locale;
import sante.dto.PatientDto;

public final class PatientHelper {
  public static String email(String email) {
    return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
  }

  public static String validate(PatientDto dto, boolean creation) {
    if (dto.getNom() == null || dto.getNom().trim().isEmpty() || dto.getNom().trim().length() > 120)
      return "Le nom est obligatoire (120 caractères maximum).";
    String email = email(dto.getEmail());
    if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
      return "Adresse mail invalide.";
    String password = dto.getPassword();
    if ((creation || password != null && !password.isEmpty())
        && (password == null || password.length() < 12 || password.length() > 128))
      return "Le mot de passe doit contenir entre 12 et 128 caractères.";
    return null;
  }

  public static PatientDto normalize(PatientDto dto) {
    dto.setNom(dto.getNom().trim());
    dto.setEmail(email(dto.getEmail()));
    return dto;
  }
}
