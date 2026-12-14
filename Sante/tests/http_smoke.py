"""Parcours HTTP sur une instance de test ; utilise uniquement la bibliothèque standard."""
import http.cookiejar
import os
import re
import urllib.error
import urllib.parse
import urllib.request
import uuid

BASE = os.environ.get("SANTE_TEST_URL", "http://localhost:8080/Sante").rstrip("/")


def browser():
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))


def call(client, path, data=None, expected=200):
    payload = urllib.parse.urlencode(data).encode() if data is not None else None
    try:
        response = client.open(BASE + path, payload, timeout=15)
    except urllib.error.HTTPError as error:
        response = error
    body = response.read().decode("utf-8")
    assert response.status == expected, (path, response.status, body[:300])
    return body


def csrf(body):
    return re.search(r'name="csrf" value="([^"]+)"', body).group(1)


def login(client, email, password):
    page = call(client, "/login")
    return call(client, "/login", {"email": email, "password": password, "csrf": csrf(page)})


def main():
    doctor = browser()
    anonymous = browser()
    assert "Connexion" in call(anonymous, "/patients")
    call(anonymous, "/login", {"email": "x", "password": "x"}, expected=403)
    wrong = login(browser(), os.environ["SANTE_TEST_EMAIL"], "wrong-password")
    assert "Mail ou mot de passe incorrect" in wrong
    home = login(doctor, os.environ["SANTE_TEST_EMAIL"], os.environ["SANTE_TEST_PASSWORD"])
    assert "Gérer les patients" in home, home[:2000]
    email = "smoke-" + uuid.uuid4().hex + "@example.test"
    password = uuid.uuid4().hex
    page = call(doctor, "/patients/create")
    # Validation serveur : le navigateur n'intervient pas dans ce test.
    invalid = call(doctor, "/patients/save", {"nom": "", "email": "invalid", "password": "short", "csrf": csrf(page)})
    assert "Le nom est obligatoire" in invalid
    listing = call(doctor, "/patients/save", {"nom": "Test <script>alert(1)</script>", "email": email, "password": password, "csrf": csrf(invalid)})
    assert email in listing and "&lt;script&gt;" in listing
    row = next(row for row in listing.split("<tr>") if email in row)
    patient_id = re.search(r'detail\?id=(\d+)', row).group(1)
    try:
        assert email in call(doctor, "/patients/detail?id=" + patient_id)
        duplicate = call(doctor, "/patients/save", {"nom": "Doublon", "email": email, "password": password, "csrf": csrf(listing)})
        assert "déjà utilisée" in duplicate
        patient = browser()
        home = login(patient, email, password)
        assert email in home and "Gérer les patients" not in home
        for path in ("/patients", "/patients/create", "/patients/edit?id=" + patient_id, "/patients/detail?id=" + patient_id):
            call(patient, path, expected=403)
        for path in ("/patients/save", "/patients/delete"):
            call(patient, path, {"id": patient_id, "nom": "Interdit", "email": email, "password": password, "csrf": csrf(home)}, expected=403)
        page = call(doctor, "/patients/edit?id=" + patient_id)
        listing = call(doctor, "/patients/save", {"id": patient_id, "nom": "Nom modifié", "email": email, "password": "", "csrf": csrf(page)})
        assert "Nom modifié" in listing
        assert email in login(browser(), email, password)
        logged_out = call(patient, "/logout", {"csrf": csrf(home)})
        assert "Connexion" in logged_out
        assert "Connexion" in call(patient, "/home")
    finally:
        page = call(doctor, "/patients")
        listing = call(doctor, "/patients/delete", {"id": patient_id, "csrf": csrf(page)})
        assert email not in listing
    assert "Mail ou mot de passe incorrect" in login(browser(), email, password)
    print("OK : connexion, validation, CRUD, HTML échappé, CSRF, rôles et déconnexion")


if __name__ == "__main__":
    main()
