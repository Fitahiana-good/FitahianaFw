<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.model.Utilisateur" %><%@ include file="header.jspf" %>
<% Utilisateur user=(Utilisateur)request.getAttribute("user"); %>
<h1>Mes informations personnelles</h1><dl><dt>Nom</dt><dd><%= Html.escape(user.getNom()) %></dd><dt>Mail</dt><dd><%= Html.escape(user.getEmail()) %></dd></dl>
<% if("medecin".equals(user.getRole())){ %><p><a class="button" href="<%= request.getContextPath() %>/patients">Gérer les patients</a></p><% } %>
<%@ include file="footer.jspf" %>
