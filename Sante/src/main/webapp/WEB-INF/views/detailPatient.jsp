<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.model.Utilisateur" %><%@ include file="header.jspf" %>
<% Utilisateur patient=(Utilisateur)request.getAttribute("patient"); %>
<h1>Détails du patient</h1><dl><dt>Identifiant utilisateur</dt><dd><%= patient.getId() %></dd><dt>Nom</dt><dd><%= Html.escape(patient.getNom()) %></dd><dt>Mail</dt><dd><%= Html.escape(patient.getEmail()) %></dd></dl>
<section aria-label="Code QR du patient"><h2>Code QR</h2>
<img src="<%= Html.escape(request.getAttribute("qrCodeUrl")) %>" alt="Code QR de la fiche du patient" width="256" height="256" loading="lazy">
<p class="muted">Scannez ce code pour ouvrir la fiche PHP. L’image devient disponible après le passage du générateur.</p></section>
<%@ include file="consultationList.jspf" %>
<p><a href="<%= request.getContextPath() %>/patients/edit?id=<%= patient.getId() %>">Modifier</a> · <a href="<%= request.getContextPath() %>/patients">Retour à la liste</a></p><%@ include file="footer.jspf" %>
