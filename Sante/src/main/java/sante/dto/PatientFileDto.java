package sante.dto;

import java.util.List;

/** id reste l'identifiant du compte utilisé depuis les premiers QR. */
public record PatientFileDto(long id,String nom,String email,List<ConsultationSummaryDto> consultations) {}
