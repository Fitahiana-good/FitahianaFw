package Fitahianafw.model;
/** Réponse API : seule la propriété data est sérialisée dans le corps JSON. */
public class ApiResponse {
    private Object data;
    private int status = 200;
    public ApiResponse() {}
    public ApiResponse(Object data) { this.data = data; }
    public static ApiResponse ok(Object data) { return new ApiResponse(data); }
    public static ApiResponse status(int status, Object data) {
        ApiResponse response = new ApiResponse(data); response.setStatus(status); return response;
    }
    public Object getData() { return data; }
    public void setData(Object data) { this.data = data; }
    public int getStatus() { return status; }
    public void setStatus(int status) {
        if (status < 200 || status > 599) throw new IllegalArgumentException("Statut HTTP invalide");
        this.status = status;
    }
}
