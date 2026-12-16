package sante.helper;

public final class FormValidation {
  private FormValidation() {}
  public static String text(String value,String label,int max) {
    if (value==null || value.trim().isEmpty() || value.trim().length()>max)
      throw new IllegalArgumentException(label+" obligatoire ("+max+" caractères maximum).");
    return value.trim();
  }
  public static long id(String value,String label) {
    try { long id=Long.parseLong(value); if(id>0) return id; }
    catch (NumberFormatException ignored) {}
    throw new IllegalArgumentException(label+" invalide.");
  }
}
