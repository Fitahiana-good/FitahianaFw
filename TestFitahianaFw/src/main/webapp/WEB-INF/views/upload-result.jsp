<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %><%@ page import="test.util.Html" %>
<!DOCTYPE html><html lang="fr"><meta charset="UTF-8"><title>Upload · Résultat</title><body>
<h1><%= Html.escape(request.getAttribute("message")) %></h1>
<p>Titre : <%= Html.escape(request.getAttribute("titre")) %></p>
<p>Fichier : <%= Html.escape(request.getAttribute("storedName")) %></p><p>Taille : <%= Html.escape(request.getAttribute("size")) %></p>
<a href="${pageContext.request.contextPath}/upload">Retour</a></body></html>
