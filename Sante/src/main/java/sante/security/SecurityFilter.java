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
            + " 'none'; base-uri 'self'");
    String path = request.getRequestURI().substring(request.getContextPath().length());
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
      if (path.startsWith("/patients") && !"medecin".equals(user.getRole())) {
        response.sendError(403, "Accès réservé au médecin.");
        return;
      }
    }
    chain.doFilter(request, response);
  }
}
