<?php
declare(strict_types=1);
header('Content-Type: text/html; charset=UTF-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');
header("Content-Security-Policy: default-src 'self'; style-src 'self' 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'; base-uri 'self'");
require dirname(__DIR__) . '/src/client.php';
$path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH);
if (!is_string($path) || !preg_match('~^/patient/([1-9][0-9]{0,18})(?:/consultation/([1-9][0-9]{0,18}))?/?$~D', $path, $match)) {
    fail(404, 'Fiche patient introuvable.');
}
$id = filter_var($match[1], FILTER_VALIDATE_INT, ['options' => ['min_range' => 1]]);
$consultationId = isset($match[2]) ? filter_var($match[2], FILTER_VALIDATE_INT, ['options' => ['min_range' => 1]]) : null;
if ($id === false || $consultationId === false) fail(400, 'Identifiant invalide.');
$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
if (!in_array($method, ['GET', 'POST'], true)) { header('Allow: GET, POST'); fail(405, 'Méthode non autorisée.'); }
if ($savePath = getenv('SANTE_PHP_SESSION_PATH')) session_save_path($savePath);
session_name('sante_portal');
session_set_cookie_params(['httponly' => true, 'samesite' => 'Lax',
    'secure' => isset($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off']);
if (!session_start()) fail(503, 'Session du portail indisponible.');
$_SESSION['csrf'] ??= bin2hex(random_bytes(32));
$error = '';
if ($method === 'POST') {
    if (!is_string($_POST['csrf'] ?? null) || !hash_equals($_SESSION['csrf'], $_POST['csrf'])) fail(403, 'Formulaire expiré.');
    if (($_POST['action'] ?? '') === 'logout') {
        if (isset($_SESSION['grant'])) api('/api/auth/logout', [], true);
        $_SESSION = ['csrf' => bin2hex(random_bytes(32))];
        session_regenerate_id(true);
        header('Location: ' . $path, true, 303);
        exit;
    }
    if (($_POST['action'] ?? '') !== 'login') fail(400, 'Action invalide.');
    $email = is_string($_POST['email'] ?? null) ? $_POST['email'] : '';
    $password = is_string($_POST['password'] ?? null) ? $_POST['password'] : '';
    unset($_SESSION['grant']);
    [$status, $login] = api('/api/auth/login', ['email' => $email, 'password' => $password]);
    unset($password);
    if ($status === 200 && is_string($login['token'] ?? null) && preg_match('/^[a-f0-9]{64}$/D', $login['token'])) {
        session_regenerate_id(true);
        $_SESSION['grant'] = $login['token'];
        $_SESSION['csrf'] = bin2hex(random_bytes(32));
        header('Location: ' . $path, true, 303);
        exit;
    }
    http_response_code(401);
    $error = 'Identifiants incorrects.';
}
if (!isset($_SESSION['grant'])) {
    require dirname(__DIR__) . '/views/login.php';
    exit;
}
[$status, $patient] = api('/api/patients/findById?id=' . $id);
if ($status === 401) {
    unset($_SESSION['grant']);
    http_response_code(401);
    $error = 'Session expirée. Veuillez vous reconnecter.';
    require dirname(__DIR__) . '/views/login.php';
    exit;
}
if ($status === 403) fail(403, 'Cette fiche ne vous est pas accessible.');
if ($status === 404) fail(404, 'Patient introuvable.');
if ($status !== 200 || !validProfile($patient, $id)) fail(502, 'Réponse du service patient invalide.');
$consultation = null;
if ($consultationId !== null) {
    [$status, $consultation] = api('/api/consultations/getConsultationDetails?id=' . $consultationId . '&patientId=' . $id);
    if ($status === 404) fail(404, 'Consultation introuvable.');
    if ($status !== 200 || !validDetails($consultation, $consultationId, $id)) fail(502, 'Réponse du service consultation invalide.');
}
require dirname(__DIR__) . '/views/patient.php';
