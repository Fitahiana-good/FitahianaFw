<%@ page pageEncoding="UTF-8" %>
<%@ page import="java.util.List,sante.model.Medicament" %><%@ include file="header.jspf" %>
<h1>Médicaments</h1><a class="button" href="<%= request.getContextPath() %>/medicaments/create">Ajouter un médicament</a>
<table><thead><tr><th>Libellé</th><th>Actions</th></tr></thead><tbody>
<% List<Medicament> medicaments=(List<Medicament>)request.getAttribute("medicaments"); if(medicaments.isEmpty()){ %><tr><td colspan="2">Aucun médicament enregistré.</td></tr><% } for(var med:medicaments){ %>
<tr><td><%= Html.escape(med.libelle()) %></td><td><a href="<%= request.getContextPath() %>/medicaments/detail?id=<%= med.id() %>">Détail</a><a href="<%= request.getContextPath() %>/medicaments/edit?id=<%= med.id() %>">Modifier</a></td></tr><% } %>
</tbody></table><%@ include file="footer.jspf" %>
