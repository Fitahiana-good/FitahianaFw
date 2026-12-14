package Fitahianafw;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import Fitahianafw.annotation.*;
import Fitahianafw.mapping.*;
import jakarta.servlet.http.*;
import java.lang.reflect.Proxy;
import java.util.Map;

class MultipartBindingTest {
    public static class Document {
        private String titre;
        private Part fichier;
    }
    @Controller public static class UploadController {
        @UrlMapping("/direct") public Object direct(String titre,Part fichier){ return new Object[]{titre,fichier}; }
        @UrlMapping("/dto") public Document dto(Document document){ return document; }
    }
    HttpServletRequest request(Map<String,String> values, Map<String,Part> parts, boolean multipart) {
        return (HttpServletRequest)Proxy.newProxyInstance(HttpServletRequest.class.getClassLoader(),new Class[]{HttpServletRequest.class},(proxy,method,args)->switch(method.getName()) {
            case "getContentType" -> multipart?"multipart/form-data; boundary=demo":"application/x-www-form-urlencoded";
            case "getParameter" -> values.get(args[0]);
            case "getPart" -> parts.get(args[0]);
            default -> null;
        });
    }
    Part part(){ return (Part)Proxy.newProxyInstance(Part.class.getClassLoader(),new Class[]{Part.class},(proxy,method,args)->null); }
    UrlProcessor processor() throws Exception {var processor=new UrlProcessor();processor.processAnnotatedClass(UploadController.class);return processor;}
    @Test void injectsDirectFileAlongsideTextAndAllowsMissingFile()throws Exception {
        Part file=part();var processor=processor();
        var result=(Object[])processor.executeRequest(new UrlKey("/direct",UrlHTTPMethod.GET),request(Map.of("titre","Rapport"),Map.of("fichier",file),true));
        assertEquals("Rapport",result[0]);assertSame(file,result[1]);
        result=(Object[])processor.executeRequest(new UrlKey("/direct",UrlHTTPMethod.GET),request(Map.of(),Map.of(),false));assertNull(result[1]);
    }
    @Test void bindsPrefixedDtoFieldsAndFallsBackToFlatNames()throws Exception {
        Part file=part();var processor=processor();
        var doc=(Document)processor.executeRequest(new UrlKey("/dto",UrlHTTPMethod.GET),request(Map.of("document.titre","Préfixé","titre","Plat"),Map.of("document.fichier",file),true));
        assertEquals("Préfixé",doc.titre);assertSame(file,doc.fichier);
        doc=(Document)processor.executeRequest(new UrlKey("/dto",UrlHTTPMethod.GET),request(Map.of("titre","Plat"),Map.of("fichier",file),true));
        assertEquals("Plat",doc.titre);assertSame(file,doc.fichier);
    }
}
