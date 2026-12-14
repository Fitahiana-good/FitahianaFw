package test.controller;

import Fitahianafw.annotation.Controller;
import Fitahianafw.annotation.UrlMapping;
import Fitahianafw.model.ModelView;
import test.model.Personne;

@Controller
public class TestController {
    @UrlMapping("/api/test")
    public Fitahianafw.model.ApiResponse apiTest() {
        return Fitahianafw.model.ApiResponse.ok(java.util.Map.of("message", "Bonjour depuis l’API", "nomFramework", "FitahianaFw"));
    }

    @UrlMapping("/api/primitives")
    public Fitahianafw.model.ApiResponse apiPrimitives(String nom, int age, boolean actif, Double note) {
        java.util.Map<String,Object> data = new java.util.LinkedHashMap<>();
        data.put("nom",nom); data.put("age",age); data.put("actif",actif); data.put("note",note);
        return Fitahianafw.model.ApiResponse.ok(data);
    }

    @UrlMapping("/api/objet")
    public Fitahianafw.model.ApiResponse apiObjet(Personne personne) {
        return Fitahianafw.model.ApiResponse.ok(personne);
    }


    @UrlMapping("/test")
    public ModelView test() {
        ModelView modelView = new ModelView("/test");
        modelView.addObject("message", "Bonjour depuis FitahianaFw");
        modelView.addObject("nomFramework", "FitahianaFw");
        return modelView;
    }

    @UrlMapping(value = "/test/primitives", httpMethod = Fitahianafw.mapping.UrlHTTPMethod.POST)
    public ModelView testPrimitives(String nom, int age,
            boolean actif, Double note) {
        return new ModelView("/primitives")
                .addObject("nom", nom)
                .addObject("age", age)
                .addObject("actif", actif)
                .addObject("note", note);
    }

    @UrlMapping(value = "/test/objet", httpMethod = Fitahianafw.mapping.UrlHTTPMethod.POST)
    public ModelView testObjet(Personne personne) {
        return new ModelView("/objet").addObject("personne", personne);
    }
}
