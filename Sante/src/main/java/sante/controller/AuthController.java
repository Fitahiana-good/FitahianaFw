package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.ModelView;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.LoginDto;

@Controller
public class AuthController {
  @UrlMapping("/login")
  public ModelView login() {
    return new ModelView("/WEB-INF/views/login");
  }

  @UrlMapping(value = "/login", httpMethod = UrlHTTPMethod.POST)
  public ModelView authenticate(LoginDto dto, HttpServletRequest request) {
    var app = Application.get(request);
    if (dto.getPassword() == null
        || dto.getPassword().length() > 128
        || dto.getEmail() == null
        || dto.getEmail().length() > 254
        || !app.auth.auth(dto.getEmail(), dto.getPassword()))
      return login().addObject("error", "Mail ou mot de passe incorrect.");
    var user = app.users.findByEmail(dto.getEmail());
    request.changeSessionId();
    var session = request.getSession();
    session.setAttribute("email", user.getEmail());
    session.setAttribute("role", user.getRole());
    session.setAttribute("csrf", java.util.UUID.randomUUID().toString());
    return ModelView.redirect("/home");
  }

  @UrlMapping(value = "/logout", httpMethod = UrlHTTPMethod.POST)
  public ModelView logout(HttpServletRequest request) {
    request.getSession().invalidate();
    return ModelView.redirect("/login");
  }
}
