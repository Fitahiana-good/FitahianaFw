<?php
declare(strict_types=1);
header('Content-Type: text/html; charset=UTF-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
header("Content-Security-Policy: default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'self'");

function escape(string $value): string {
    return htmlspecialchars($value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}
function fail(int $status, string $message): void {
    http_response_code($status);
    echo '<!doctype html><html lang="fr"><meta charset="utf-8"><title>Fiche patient</title><h1>' . escape($message) . '</h1></html>';
    exit;
}
if (($_SERVER['REQUEST_METHOD'] ?? 'GET') !== 'GET') {
    header('Allow: GET');
    fail(405, 'Méthode non autorisée.');
}
$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH);
if (!is_string($path) || !preg_match('~^/patient/([1-9][0-9]{0,18})/?$~D', $path, $match)) {
    fail(404, 'Fiche patient introuvable.');
}
$id = filter_var($match[1], FILTER_VALIDATE_INT, ['options' => ['min_range' => 1]]);
if ($id === false) {
    fail(400, 'Identifiant patient invalide.');
}
$apiBase = rtrim(getenv('SANTE_API_BASE_URL') ?: '', '/');
$token = getenv('SANTE_API_TOKEN') ?: '';
$parts = parse_url($apiBase);
if (!$parts || !in_array($parts['scheme'] ?? '', ['http', 'https'], true) || empty($parts['host'])
    || isset($parts['user']) || isset($parts['pass']) || isset($parts['query']) || isset($parts['fragment'])
    || strlen($token) < 32 || str_contains($token, "\r") || str_contains($token, "\n")) {
    fail(503, 'Le service de fiches patients n’est pas configuré.');
}
if (!function_exists('curl_init')) {
    fail(503, 'Le service de fiches patients nécessite PHP cURL.');
}
$curl = curl_init($apiBase . '/api/patients/findById?id=' . $id);
curl_setopt_array($curl, [
    CURLOPT_RETURNTRANSFER => true,
    CURLOPT_FOLLOWLOCATION => false,
    CURLOPT_CONNECTTIMEOUT => 5,
    CURLOPT_TIMEOUT => 15,
    CURLOPT_HTTPHEADER => ['Accept: application/json', 'Authorization: Bearer ' . $token],
]);
$body = curl_exec($curl);
$status = (int) curl_getinfo($curl, CURLINFO_HTTP_CODE);
curl_close($curl);
if ($status === 404) {
    fail(404, 'Patient introuvable.');
}
if (!is_string($body) || $status !== 200) {
    fail(502, 'Le service patient est temporairement indisponible.');
}
try {
    $patient = json_decode($body, true, 512, JSON_THROW_ON_ERROR);
} catch (JsonException $error) {
    fail(502, 'Réponse du service patient invalide.');
}
if (!is_array($patient) || ($patient['id'] ?? null) !== $id
    || !is_string($patient['nom'] ?? null) || !is_string($patient['email'] ?? null)) {
    fail(502, 'Réponse du service patient invalide.');
}
?>
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Fiche patient · Santé</title>
<style>body{font:17px system-ui;background:#f1f6f5;color:#193b42;max-width:640px;margin:60px auto;padding:24px}main{background:white;border-radius:18px;padding:32px}dt{color:#617b80;margin-top:20px}dd{margin:6px 0}h1{margin-top:0}</style>
</head>
<body><main><p>Santé · Fiche patient</p><h1><?= escape($patient['nom']) ?></h1>
<dl><dt>Identifiant</dt><dd><?= $id ?></dd><dt>Nom</dt><dd><?= escape($patient['nom']) ?></dd>
<dt>Mail</dt><dd><?= escape($patient['email']) ?></dd></dl></main></body>
</html>
