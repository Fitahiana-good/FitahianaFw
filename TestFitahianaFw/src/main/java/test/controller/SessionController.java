package test.controller;
import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.*;
import jakarta.servlet.http.*;
import java.util.Map;
/** Démonstration du framework : le choix d'un rôle simule une connexion. */
@Controller public class SessionController {
    @UrlMapping("/session")
    public ModelView form(MySession session){return view(session);}
    @UrlMapping(value="/session/connexion",httpMethod=UrlHTTPMethod.POST)
    public ModelView login(String utilisateur,String role,MySession session,HttpServletRequest request){
        if(utilisateur==null||utilisateur.isBlank())return view(session).addObject("message","Entrez un nom d’utilisateur.");
        request.changeSessionId();
        session.setAttribute("utilisateur",utilisateur.trim());
        session.setAttribute("role","admin".equals(role)?"admin":"membre");
        return view(session).addObject("message","Connexion de démonstration enregistrée.");
    }
    @UrlMapping("/session/profil") @Authentification
    public ApiResponse profile(MySession session){return ApiResponse.ok(Map.of("utilisateur",session.getAttribute("utilisateur")));}
    @UrlMapping("/session/admin") @Role("admin")
    public ApiResponse admin(MySession session){return ApiResponse.ok(Map.of("utilisateur",session.getAttribute("utilisateur"),"role",session.getAttribute("role")));}
    @UrlMapping("/session/raw") @Authentification
    public ApiResponse raw(HttpSession session){return ApiResponse.ok(Map.of("utilisateur",session.getAttribute("utilisateur")));}
    @UrlMapping(value="/session/deconnexion",httpMethod=UrlHTTPMethod.POST)
    public ModelView logout(MySession session){session.destroy();return new ModelView("/WEB-INF/views/session").addObject("message","Session fermée.");}
    private ModelView view(MySession session){return new ModelView("/WEB-INF/views/session").addObject("utilisateur",session.getAttribute("utilisateur")).addObject("role",session.getAttribute("role"));}
}
