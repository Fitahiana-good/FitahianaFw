<section aria-label="Historique des consultations"><h2>Consultations</h2>
<?php if ($patient['consultations'] === []): ?><p>Aucune consultation enregistrée.</p><?php else: ?>
<div class="table-wrap"><table><thead><tr><th>Date et heure</th><th>Médecin</th><th>Établissement</th><th>Détail</th></tr></thead><tbody>
<?php foreach ($patient['consultations'] as $c): ?><tr><td><?= escape(str_replace('T', ' ', $c['dateHeure'])) ?></td><td><?= escape($c['medecin']['nom']) ?></td><td><?= escape($c['etablissement']['nom']) ?></td><td><a href="/patient/<?= $id ?>/consultation/<?= $c['id'] ?>">Voir la consultation</a></td></tr><?php endforeach ?>
</tbody></table></div><?php endif ?></section>
