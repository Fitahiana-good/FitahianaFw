<?php require __DIR__ . '/header.php'; ?>
<h1><?= escape($patient['nom']) ?></h1><dl><dt>Identifiant</dt><dd><?= $id ?></dd><dt>Mail</dt><dd><?= escape($patient['email']) ?></dd></dl>
<?php if ($consultation === null): require __DIR__ . '/consultations.php'; else: require __DIR__ . '/consultation.php'; endif ?>
</main></body></html>
