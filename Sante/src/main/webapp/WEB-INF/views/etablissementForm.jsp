<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.dto.EtablissementFormDto" %><%@ include file="header.jspf" %>
<% EtablissementFormDto form=(EtablissementFormDto)request.getAttribute("form"); %>
<h1>Ajouter un établissement médical</h1><form method="post" action="<%= request.getContextPath() %>/etablissements/save">
<input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>">
<label>Nom<input name="nom" value="<%= Html.escape(form.getNom()) %>" maxlength="160" required></label>
<label>Adresse<input name="adresse" value="<%= Html.escape(form.getAdresse()) %>" maxlength="300"></label>
<button>Enregistrer</button> <a href="<%= request.getContextPath() %>/etablissements">Annuler</a></form><%@ include file="footer.jspf" %>
