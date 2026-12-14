package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;

@Controller
public class HomeController {
  @UrlMapping("/")
  public ModelView index() {
    return ModelView.redirect("/home");
  }

  @UrlMapping("/home")
  public ModelView home(HttpServletRequest request) {
    var user =
        Application.get(request)
            .users
            .findByEmail((String) request.getSession().getAttribute("email"));
    return new ModelView("/WEB-INF/views/home").addObject("user", user);
  }
}
