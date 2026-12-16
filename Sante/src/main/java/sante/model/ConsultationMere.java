package sante.model;

public record ConsultationMere(long id, long patientId, long medecinId, long etablissementId, java.time.LocalDateTime dateHeure) {}
