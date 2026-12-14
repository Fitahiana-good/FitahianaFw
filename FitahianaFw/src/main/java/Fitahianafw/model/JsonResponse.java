package Fitahianafw.model;
/** Réponse JSON explicite : le contrôleur fournit un document JSON sérialisé. */
public record JsonResponse(int status, String body) {
    public JsonResponse {
        if (status < 100 || status > 599 || body == null) throw new IllegalArgumentException("Réponse JSON invalide");
    }
    public JsonResponse(String body) { this(200, body); }
}
