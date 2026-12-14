package test.controller;
import Fitahianafw.annotation.Controller;
import Fitahianafw.annotation.UrlMapping;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import test.model.UploadDto;
@Controller
public class UploadController {
    @UrlMapping("/upload") public ModelView form(){ return new ModelView("/WEB-INF/views/upload"); }
    @UrlMapping(value="/upload",httpMethod=UrlHTTPMethod.POST)
    public ModelView upload(String titre, Part fichier, HttpServletRequest request) throws IOException {
        return save(titre,fichier,request);
    }
    @UrlMapping(value="/upload/objet",httpMethod=UrlHTTPMethod.POST)
    public ModelView uploadObject(UploadDto document, HttpServletRequest request) throws IOException {
        return save(document.getTitre(),document.getFichier(),request);
    }
    private ModelView save(String titre, Part fichier, HttpServletRequest request) throws IOException {
        ModelView view=new ModelView("/WEB-INF/views/upload-result");
        if (fichier==null || fichier.getSize()==0 || fichier.getSubmittedFileName()==null || fichier.getSubmittedFileName().isBlank()) {
            return view.addObject("message","Choisissez un fichier avant d’envoyer le formulaire.");
        }
        String configured=request.getServletContext().getInitParameter("UPLOAD_DIR");
        if(configured==null||configured.isBlank()) configured=System.getenv("FITAHIANA_UPLOAD_DIR");
        Path directory=configured==null||configured.isBlank()?Path.of(System.getProperty("java.io.tmpdir"),"fitahianafw-uploads"):Path.of(configured);
        Files.createDirectories(directory);
        // Le nom fourni par le client n'est jamais utilisé comme chemin de stockage.
        String storedName=UUID.randomUUID()+".upload";
        try(var input=fichier.getInputStream()){Files.copy(input,directory.resolve(storedName));}
        return view.addObject("message","Fichier enregistré.").addObject("titre",titre).addObject("storedName",storedName).addObject("size",fichier.getSize());
    }
}
