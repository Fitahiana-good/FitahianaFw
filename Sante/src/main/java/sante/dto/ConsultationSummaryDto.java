package sante.dto;

import sante.model.*;

public record ConsultationSummaryDto(long id,String dateHeure,Medecin medecin,Etablissement etablissement) {}
