package sante.model;

public record OrdonnanceFille(long id, long ordonnanceId, long medicamentId, String posologie, int nombreJours) {}
