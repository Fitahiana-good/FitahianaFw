<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.model.Utilisateur" %><%@ include file="header.jspf" %>
<% Utilisateur patient=(Utilisateur)request.getAttribute("patient"); %>
<h1>Détails du patient</h1><dl><dt>Identifiant utilisateur</dt><dd><%= patient.getId() %></dd><dt>Nom</dt><dd><%= Html.escape(patient.getNom()) %></dd><dt>Mail</dt><dd><%= Html.escape(patient.getEmail()) %></dd></dl>
<p><a href="<%= request.getContextPath() %>/patients/edit?id=<%= patient.getId() %>">Modifier</a> · <a href="<%= request.getContextPath() %>/patients">Retour à la liste</a></p><%@ include file="footer.jspf" %>
