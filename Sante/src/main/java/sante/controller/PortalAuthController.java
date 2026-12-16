package sante.controller;

import Fitahianafw.annotation.*;
import Fitahianafw.mapping.UrlHTTPMethod;
import Fitahianafw.model.JsonResponse;
import jakarta.servlet.http.HttpServletRequest;
import sante.config.Application;
import sante.dto.LoginDto;
import sante.helper.Json;

@Controller
public class PortalAuthController {
  @UrlMapping(value="/api/auth/login",httpMethod=UrlHTTPMethod.POST)
  public JsonResponse login(LoginDto dto,HttpServletRequest request) {
    var login=Application.get(request).portalSessions.login(dto.getEmail(),dto.getPassword());
    return login==null?Json.error(401,"Identifiants incorrects."):Json.response(200,login);
  }

  @UrlMapping(value="/api/auth/logout",httpMethod=UrlHTTPMethod.POST)
  public JsonResponse logout(HttpServletRequest request) {
    Application.get(request).portalSessions.logout(request.getHeader("X-Sante-Session"));
    return Json.response(200,java.util.Map.of("ok",true));
  }
}
