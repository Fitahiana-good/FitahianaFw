<?php require __DIR__ . '/header.php'; ?>
<h1>Connexion à la fiche patient</h1><p>Connectez-vous avec votre compte patient ou médecin pour consulter l’historique médical.</p>
<?php if ($error !== ''): ?><p class="error" role="alert"><?= escape($error) ?></p><?php endif ?>
<form method="post"><input type="hidden" name="csrf" value="<?= escape($_SESSION['csrf']) ?>"><input type="hidden" name="action" value="login">
<label>Mail<input type="email" name="email" autocomplete="username" maxlength="254" required></label><label>Mot de passe<input type="password" name="password" autocomplete="current-password" maxlength="128" required></label><button>Se connecter</button></form></main></body></html>
