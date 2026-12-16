<%@ page pageEncoding="UTF-8" %>
<%@ page import="java.util.List,sante.model.*,sante.dto.ConsultationFormDto" %><%@ include file="header.jspf" %>
<% ConsultationFormDto form=(ConsultationFormDto)request.getAttribute("form");
List<Patient> patients=(List<Patient>)request.getAttribute("patients");
List<Etablissement> etablissements=(List<Etablissement>)request.getAttribute("etablissements");
List<Parametre> parametres=(List<Parametre>)request.getAttribute("parametres");
List<Medicament> medicaments=(List<Medicament>)request.getAttribute("medicaments"); %>
<h1>Nouvelle consultation</h1><p>Médecin : <strong><%= Html.escape(((Utilisateur)request.getAttribute("currentUser")).getNom()) %></strong></p>
<% if(patients.isEmpty() || etablissements.isEmpty()){ %><p class="error">Créer un patient et un établissement avant d’enregistrer une consultation.</p><% } %>
<form method="post" action="<%= request.getContextPath() %>/consultations/save">
<input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>">
<label>Patient<select name="patientId" required><option value="">Choisir le patient</option><% for(var patient:patients){ %><option value="<%= patient.id() %>" <%= Long.toString(patient.id()).equals(form.getPatientId())?"selected":"" %>><%= Html.escape(patient.nom()) %> · <%= Html.escape(patient.email()) %></option><% } %></select></label>
<label>Établissement<select name="etablissementId" required><option value="">Choisir l’établissement</option><% for(var e:etablissements){ %><option value="<%= e.id() %>" <%= Long.toString(e.id()).equals(form.getEtablissementId())?"selected":"" %>><%= Html.escape(e.nom()) %></option><% } %></select></label>
<label>Date et heure<input type="datetime-local" name="dateHeure" value="<%= Html.escape(form.getDateHeure()) %>" required></label>
<h2>Paramètres</h2><% for(var param:parametres){ %>
<input type="hidden" name="parametreId" value="<%= param.id() %>"><label><%= Html.escape(param.libelle()) %> (<%= Html.escape(param.unite()) %>)<input name="valeur" value="<%= Html.escape(form.valeur(param.id())) %>" maxlength="80" <%= "tension".equals(param.code())?"placeholder=120/80":"inputmode=decimal" %> required></label><% } %>
<h2>Ordonnance</h2><p class="muted">Une ligne par médicament. Laisser les lignes entièrement vides si aucune prescription.</p>
<div id="prescription-lines"><% var lignes=form.getOrdonnances().isEmpty()?List.of(new ConsultationFormDto.OrdonnanceInput("","","")):form.getOrdonnances(); for(var ligne:lignes){ %>
<fieldset class="prescription"><legend>Médicament prescrit</legend><label>Médicament<select name="medicamentId"><option value="">Aucun</option><% for(var med:medicaments){ %><option value="<%= med.id() %>" <%= Long.toString(med.id()).equals(ligne.medicamentId())?"selected":"" %>><%= Html.escape(med.libelle()) %></option><% } %></select></label>
<label>Posologie<textarea name="posologie" maxlength="500"><%= Html.escape(ligne.posologie()) %></textarea></label><label>Nombre de jours<input type="number" name="nombreJours" min="1" max="3650" value="<%= Html.escape(ligne.nombreJours()) %>"></label><button type="button" class="remove-prescription">Retirer la ligne</button></fieldset><% } %></div>
<p><button type="button" id="add-prescription">Ajouter une ligne</button> <a href="<%= request.getContextPath() %>/medicaments/create">Créer un médicament</a></p>
<button <%= patients.isEmpty() || etablissements.isEmpty()?"disabled":"" %>>Enregistrer la consultation</button></form>
<template id="prescription-template"><fieldset class="prescription"><legend>Médicament prescrit</legend><label>Médicament<select name="medicamentId"><option value="">Aucun</option><% for(var med:medicaments){ %><option value="<%= med.id() %>"><%= Html.escape(med.libelle()) %></option><% } %></select></label><label>Posologie<textarea name="posologie" maxlength="500"></textarea></label><label>Nombre de jours<input type="number" name="nombreJours" min="1" max="3650"></label><button type="button" class="remove-prescription">Retirer la ligne</button></fieldset></template>
<script src="<%= request.getContextPath() %>/assets/consultation.js" defer></script><%@ include file="footer.jspf" %>
