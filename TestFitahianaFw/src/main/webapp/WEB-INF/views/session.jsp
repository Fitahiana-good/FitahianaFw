<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" session="false" %><%@ page import="test.util.Html" %>
<!DOCTYPE html><html lang="fr"><meta charset="UTF-8"><title>Sessions · FitahianaFw</title><body>
<h1>Démonstration des sessions et rôles</h1><p>Ce formulaire simule une connexion pour tester le framework.</p>
<p><%= Html.escape(request.getAttribute("message")) %></p><p>Utilisateur : <%= Html.escape(request.getAttribute("utilisateur")) %> · Rôle : <%= Html.escape(request.getAttribute("role")) %></p>
<form action="${pageContext.request.contextPath}/session/connexion" method="post"><label>Nom <input name="utilisateur" required></label><label>Rôle <select name="role"><option value="membre">Membre</option><option value="admin">Admin</option></select></label><button>Simuler la connexion</button></form>
<p><a href="${pageContext.request.contextPath}/session/profil">Profil privé</a> · <a href="${pageContext.request.contextPath}/session/admin">Page admin</a> · <a href="${pageContext.request.contextPath}/session/raw">Session HTTP</a></p>
<form action="${pageContext.request.contextPath}/session/deconnexion" method="post"><button>Déconnexion</button></form></body></html>
