<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.dto.ConsultationDetailsDto" %><%@ include file="header.jspf" %>
<% ConsultationDetailsDto consultation=(ConsultationDetailsDto)request.getAttribute("consultation"); %>
<h1>Consultation du <%= Html.escape(consultation.dateHeure().replace('T',' ')) %></h1>
<dl><dt>Patient</dt><dd><%= Html.escape(consultation.patient().nom()) %></dd><dt>Médecin</dt><dd><%= Html.escape(consultation.medecin().nom()) %> · <%= Html.escape(consultation.medecin().specialite()) %></dd><dt>Établissement</dt><dd><%= Html.escape(consultation.etablissement().nom()) %> · <%= Html.escape(consultation.etablissement().adresse()) %></dd></dl>
<h2>Paramètres</h2><dl><% for(var mesure:consultation.parametres()){ %><dt><%= Html.escape(mesure.libelle()) %></dt><dd><%= Html.escape(mesure.valeur()) %> <%= Html.escape(mesure.unite()) %></dd><% } %></dl>
<h2>Ordonnance</h2><% if(consultation.ordonnance().lignes().isEmpty()){ %><p>Aucune prescription.</p><% } else { %><table><thead><tr><th>Médicament</th><th>Posologie</th><th>Jours</th></tr></thead><tbody><% for(var ligne:consultation.ordonnance().lignes()){ %><tr><td><%= Html.escape(ligne.medicament().libelle()) %></td><td><%= Html.escape(ligne.posologie()) %></td><td><%= ligne.nombreJours() %></td></tr><% } %></tbody></table><% } %>
<p><a href="<%= request.getContextPath() %>/patients/detail?id=<%= consultation.patient().id() %>">Retour à la fiche patient</a></p><%@ include file="footer.jspf" %>
