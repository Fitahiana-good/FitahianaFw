<%@ page pageEncoding="UTF-8" %>
<%@ page import="java.util.List,sante.model.Utilisateur" %><%@ include file="header.jspf" %>
<h1>Patients</h1><a class="button" href="<%= request.getContextPath() %>/patients/create">Ajouter un patient</a>
<% if(request.getAttribute("warning") != null){ %><p role="status"><%= Html.escape(request.getAttribute("warning")) %></p><% } %>
<table><thead><tr><th>Nom</th><th>Mail</th><th>Actions</th></tr></thead><tbody>
<% List<Utilisateur> patients=(List<Utilisateur>)request.getAttribute("patients"); if(patients.isEmpty()){ %><tr><td colspan="3">Aucun patient enregistré.</td></tr><% } for(Utilisateur patient:patients){ %>
<tr><td><%= Html.escape(patient.getNom()) %></td><td><%= Html.escape(patient.getEmail()) %></td><td>
<a href="<%= request.getContextPath() %>/patients/detail?id=<%= patient.getId() %>">Détails</a><a href="<%= request.getContextPath() %>/patients/edit?id=<%= patient.getId() %>">Modifier</a>
<form method="post" action="<%= request.getContextPath() %>/patients/delete"><input type="hidden" name="id" value="<%= patient.getId() %>"><input type="hidden" name="csrf" value="<%= Html.escape(session.getAttribute("csrf")) %>"><button class="danger">Supprimer</button></form></td></tr><% } %>
</tbody></table><%@ include file="footer.jspf" %>
