<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html><html lang="fr"><meta charset="UTF-8"><title>Upload · FitahianaFw</title><body>
<h1>Upload de fichier</h1>
<form action="${pageContext.request.contextPath}/upload" method="post" enctype="multipart/form-data">
<label>Titre <input name="titre"></label><label>Fichier <input type="file" name="fichier" required></label><button>Envoyer</button></form>
<h2>Avec un DTO</h2><form action="${pageContext.request.contextPath}/upload/objet" method="post" enctype="multipart/form-data">
<label>Titre <input name="document.titre"></label><label>Fichier <input type="file" name="document.fichier" required></label><button>Envoyer le DTO</button></form>
</body></html>
