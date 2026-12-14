package sante.qr;

/** Structure reçue depuis l'API ; aucun mot de passe n'est échangé. */
public record Patient(long id, String nom, String email) {}
