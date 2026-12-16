package sante.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import sante.config.Application;

public class SecurityFilter implements Filter {
  public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
      throws IOException, ServletException {
    HttpServletRequest request = (HttpServletRequest) req;
    HttpServletResponse response = (HttpServletResponse) res;
    request.setCharacterEncoding("UTF-8");
    response.setCharacterEncoding("UTF-8");
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Content-Type-Options", "nosniff");
    response.setHeader("X-Frame-Options", "DENY");
    response.setHeader(
        "Content-Security-Policy",
        "default-src 'self'; style-src 'self' 'unsafe-inline'; form-action 'self'; frame-ancestors"
            + " 'none'; base-uri 'self'; img-src 'self' "
            + Application.get(request).cdn.origin());
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (path.startsWith("/api/")) {
      String expected = System.getenv("SANTE_API_TOKEN");
      if (expected == null || expected.length() < 32) {
        apiError(response, 503, "API non configurée.");
        return;
      }
      String supplied = request.getHeader("Authorization");
      if (supplied == null
          || !MessageDigest.isEqual(
              ("Bearer " + expected).getBytes(StandardCharsets.UTF_8),
              supplied.getBytes(StandardCharsets.UTF_8))) {
        response.setHeader("WWW-Authenticate", "Bearer");
        apiError(response, 401, "Authentification API requise.");
        return;
      }
      String method=path.equals("/api/auth/login") || path.equals("/api/auth/logout")?"POST":"GET";
      if (!method.equals(request.getMethod())) {
        response.setHeader("Allow", method);
        apiError(response, 405, "Méthode non autorisée.");
        return;
      }
      if(path.equals("/api/patients/findById") || path.equals("/api/patients/consultations")
          || path.startsWith("/api/consultations/")) {
        var user=Application.get(request).portalSessions.resolve(request.getHeader("X-Sante-Session"));
        if(user==null) { apiError(response,401,"Connexion au portail requise."); return; }
        request.setAttribute("currentUser",user);
      }
      chain.doFilter(request, response);
      return;
    }
    HttpSession session = request.getSession();
    if (session.getAttribute("csrf") == null)
      session.setAttribute("csrf", UUID.randomUUID().toString());
    if ("POST".equals(request.getMethod())) {
      String token = request.getParameter("csrf");
      if (token == null
          || !MessageDigest.isEqual(
              token.getBytes(StandardCharsets.UTF_8),
              session.getAttribute("csrf").toString().getBytes(StandardCharsets.UTF_8))) {
        response.sendError(403, "Formulaire expiré. Rechargez la page.");
        return;
      }
    }
    if (!path.equals("/login")) {
      String email = (String) session.getAttribute("email");
      var user = email == null ? null : Application.get(request).users.findByEmail(email);
      if (user == null) {
        if (email != null) session.invalidate();
        response.sendRedirect(request.getContextPath() + "/login");
        return;
      }
      session.setAttribute("role", user.getRole());
      request.setAttribute("currentUser", user);
      if ((path.startsWith("/patients") || path.startsWith("/consultations")
          || path.startsWith("/medicaments") || path.startsWith("/etablissements"))
          && !"medecin".equals(user.getRole())) {
        response.sendError(403, "Accès réservé au médecin.");
        return;
      }
    }
    chain.doFilter(request, response);
  }

  private void apiError(HttpServletResponse response, int status, String error) throws IOException {
    var json = sante.helper.Json.error(status, error);
    response.setStatus(json.status());
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write(json.body());
  }
}
