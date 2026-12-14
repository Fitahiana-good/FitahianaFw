<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.dto.PatientDto" %><%@ include file="header.jspf" %>
<% PatientDto patient=(PatientDto)request.getAttribute("patient");Object id=request.getAttribute("id"); %>
<h1><%= id==null?"Ajouter un patient":"Modifier le patient" %></h1>
<form method="post" action="<%= request.getContextPath() %>/patients/save">
<input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>">
<% if(id!=null){ %><input type="hidden" name="id" value="<%= Html.escape(id) %>"><% } %>
<label>Nom<input name="nom" maxlength="120" required value="<%= Html.escape(patient.getNom()) %>" autocomplete="name"></label>
<label>Mail<input type="email" name="email" maxlength="254" required value="<%= Html.escape(patient.getEmail()) %>" autocomplete="email"></label>
<label>Mot de passe <%= id==null?"":"(laisser vide pour conserver le mot de passe)" %><input type="password" name="password" minlength="12" maxlength="128" <%= id==null?"required":"" %> autocomplete="new-password"></label><p class="muted">12 à 128 caractères.</p>
<button>Enregistrer</button> <a href="<%= request.getContextPath() %>/patients">Annuler</a></form><%@ include file="footer.jspf" %>
