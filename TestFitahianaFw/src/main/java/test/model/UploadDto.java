package test.model;
import jakarta.servlet.http.Part;
public class UploadDto {
    private String titre;
    private Part fichier;
    public String getTitre(){ return titre; }
    public Part getFichier(){ return fichier; }
}
