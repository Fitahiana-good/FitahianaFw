<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.dto.MedicamentFormDto" %><%@ include file="header.jspf" %>
<% MedicamentFormDto form=(MedicamentFormDto)request.getAttribute("form"); Object id=request.getAttribute("id"); %>
<h1><%= id==null?"Ajouter un médicament":"Modifier le médicament" %></h1>
<form method="post" action="<%= request.getContextPath() %>/medicaments/save">
<input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>">
<% if(id!=null){ %><input type="hidden" name="id" value="<%= id %>"><% } %>
<label>Libellé<input name="libelle" value="<%= Html.escape(form.getLibelle()) %>" maxlength="160" required></label>
<button>Enregistrer</button> <a href="<%= request.getContextPath() %>/medicaments">Annuler</a></form><%@ include file="footer.jspf" %>
