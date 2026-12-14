<%@ page pageEncoding="UTF-8" %>
<%@ include file="header.jspf" %>
<h1>Connexion</h1><p class="muted">Accédez à votre espace personnel.</p>
<form method="post" action="<%= request.getContextPath() %>/login">
<input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>">
<label>Mail<input type="email" name="email" maxlength="254" required autocomplete="username"></label>
<label>Mot de passe<input type="password" name="password" maxlength="128" required autocomplete="current-password"></label><button>Se connecter</button></form>
<%@ include file="footer.jspf" %>
