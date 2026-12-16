<%@ page pageEncoding="UTF-8" %>
<%@ page import="java.util.List,sante.model.Etablissement" %><%@ include file="header.jspf" %>
<h1>Établissements médicaux</h1><a class="button" href="<%= request.getContextPath() %>/etablissements/create">Ajouter un établissement</a>
<table><thead><tr><th>Nom</th><th>Adresse</th></tr></thead><tbody>
<% List<Etablissement> etablissements=(List<Etablissement>)request.getAttribute("etablissements"); if(etablissements.isEmpty()){ %><tr><td colspan="2">Ajouter un établissement avant de faire une consultation.</td></tr><% } for(var e:etablissements){ %>
<tr><td><%= Html.escape(e.nom()) %></td><td><%= Html.escape(e.adresse()) %></td></tr><% } %>
</tbody></table><%@ include file="footer.jspf" %>
