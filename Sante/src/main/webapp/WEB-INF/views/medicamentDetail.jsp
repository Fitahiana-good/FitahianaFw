<%@ page pageEncoding="UTF-8" %>
<%@ page import="sante.model.Medicament" %><%@ include file="header.jspf" %>
<% Medicament med=(Medicament)request.getAttribute("medicament"); %><h1>Médicament</h1>
<dl><dt>Identifiant</dt><dd><%= med.id() %></dd><dt>Libellé</dt><dd><%= Html.escape(med.libelle()) %></dd></dl>
<p><a href="<%= request.getContextPath() %>/medicaments/edit?id=<%= med.id() %>">Modifier</a> · <a href="<%= request.getContextPath() %>/medicaments">Retour</a></p>
<form method="post" action="<%= request.getContextPath() %>/medicaments/delete"><input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>"><input type="hidden" name="id" value="<%= med.id() %>"><button class="danger">Supprimer ce médicament</button></form>
<p class="muted">Un médicament utilisé dans une ordonnance ne peut pas être supprimé.</p><%@ include file="footer.jspf" %>
