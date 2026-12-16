<?php
declare(strict_types=1);
function escape(string $value): string {
    return htmlspecialchars($value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}
function fail(int $status, string $message): void {
    http_response_code($status);
    echo '<!doctype html><html lang="fr"><meta charset="utf-8"><title>Fiche patient</title><h1>' . escape($message) . '</h1></html>';
    exit;
}
function api(string $path, ?array $form = null, bool $optional = false): array {
    $base = rtrim(getenv('SANTE_API_BASE_URL') ?: '', '/');
    $token = getenv('SANTE_API_TOKEN') ?: '';
    $parts = parse_url($base);
    if (!$parts || !in_array($parts['scheme'] ?? '', ['http', 'https'], true) || empty($parts['host'])
        || isset($parts['user']) || isset($parts['pass']) || isset($parts['query']) || isset($parts['fragment'])
        || strlen($token) < 32 || str_contains($token, "\r") || str_contains($token, "\n")) {
        fail(503, 'Le service de fiches patients n’est pas configuré.');
    }
    if (!function_exists('curl_init')) fail(503, 'Le service de fiches patients nécessite PHP cURL.');
    $headers = ['Accept: application/json', 'Authorization: Bearer ' . $token];
    if (isset($_SESSION['grant'])) $headers[] = 'X-Sante-Session: ' . $_SESSION['grant'];
    $curl = curl_init($base . $path);
    curl_setopt_array($curl, [CURLOPT_RETURNTRANSFER => true, CURLOPT_FOLLOWLOCATION => false,
        CURLOPT_CONNECTTIMEOUT => 5, CURLOPT_TIMEOUT => 20, CURLOPT_HTTPHEADER => $headers]);
    if ($form !== null) {
        curl_setopt($curl, CURLOPT_POST, true);
        curl_setopt($curl, CURLOPT_POSTFIELDS, http_build_query($form));
    }
    $body = curl_exec($curl);
    $status = (int) curl_getinfo($curl, CURLINFO_HTTP_CODE);
    curl_close($curl);
    if (!is_string($body) || $status === 0 || $status >= 500) {
        if ($optional) return [502, []];
        fail(502, 'Le service patient est temporairement indisponible.');
    }
    try { $data = json_decode($body, true, 512, JSON_THROW_ON_ERROR); }
    catch (JsonException $error) {
        if ($optional) return [502, []];
        fail(502, 'Réponse du service patient invalide.');
    }
    if (!is_array($data)) fail(502, 'Réponse du service patient invalide.');
    return [$status, $data];
}
function validProfile(array $patient, int $id): bool {
    if (($patient['id'] ?? null) !== $id || !is_string($patient['nom'] ?? null)
        || !is_string($patient['email'] ?? null) || !is_array($patient['consultations'] ?? null)) return false;
    foreach ($patient['consultations'] as $c) {
        if (!is_array($c) || !is_int($c['id'] ?? null) || !is_string($c['dateHeure'] ?? null)
            || !is_string($c['medecin']['nom'] ?? null) || !is_string($c['etablissement']['nom'] ?? null)) return false;
    }
    return true;
}
function validDetails(array $c, int $consultationId, int $patientId): bool {
    if (($c['id'] ?? null) !== $consultationId || ($c['patient']['id'] ?? null) !== $patientId
        || !is_string($c['dateHeure'] ?? null) || !is_string($c['medecin']['nom'] ?? null)
        || !is_string($c['medecin']['specialite'] ?? null) || !is_string($c['etablissement']['nom'] ?? null)
        || !is_string($c['etablissement']['adresse'] ?? null) || !is_array($c['parametres'] ?? null)
        || !is_array($c['ordonnance']['lignes'] ?? null)) return false;
    foreach ($c['parametres'] as $p) {
        if (!is_array($p) || !is_string($p['libelle'] ?? null) || !is_string($p['valeur'] ?? null)
            || !is_string($p['unite'] ?? null)) return false;
    }
    foreach ($c['ordonnance']['lignes'] as $p) {
        if (!is_array($p) || !is_string($p['medicament']['libelle'] ?? null)
            || !is_string($p['posologie'] ?? null) || !is_int($p['nombreJours'] ?? null)) return false;
    }
    return true;
}
