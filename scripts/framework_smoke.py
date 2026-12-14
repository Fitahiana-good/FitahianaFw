"""Tests HTTP réels du mini framework sur un Tomcat temporaire."""
import argparse
import http.cookiejar
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request


def run_checks(base, stage, work):
    def call(path, data=None, status=200, client=None, content_type=None):
        client = client or urllib.request.build_opener()
        if isinstance(data, dict):
            data = urllib.parse.urlencode(data).encode()
        headers = {"Content-Type": content_type} if content_type else {}
        req = urllib.request.Request(base + path, data=data, headers=headers)
        try:
            response = client.open(req, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            body = response.read().decode("utf-8")
            assert response.status == status, (path, response.status, body[:200])
            return body, response.headers

    assert "Bonjour" in call("/test")[0]
    assert "14.5" in call("/test/primitives", {"nom": "Aina", "age": "20", "actif": "true", "note": "14.5"})[0]
    assert "Aina" in call("/test/objet", {"nom": "Aina", "age": "20"})[0]
    call("/missing", status=404)
    call("/api/primitives?nom=Aina&age=oops&actif=true", status=400)
    body, headers = call("/api/test")
    assert "application/json" in headers["Content-Type"]
    assert json.loads(body)["nomFramework"] == "FitahianaFw"
    body, _ = call("/api/primitives?nom=%C3%89lodie&age=20&actif=true")
    assert json.loads(body) == {"nom": "Élodie", "age": 20, "actif": True, "note": None}
    body, _ = call("/api/objet?nom=Aina&age=20")
    assert json.loads(body)["nom"] == "Aina"
    print("OK : sprint 8, API JSON et régressions des sprints 1 à 7")
    if stage >= 9:
        def multipart(path, title_key, file_key, content, filename="../../payload.jsp"):
            boundary = "fitahiana-boundary"
            payload = (f'--{boundary}\r\nContent-Disposition: form-data; name="{title_key}"\r\n\r\nRapport <script>\r\n'
                       f'--{boundary}\r\nContent-Disposition: form-data; name="{file_key}"; filename="{filename}"\r\nContent-Type: application/octet-stream\r\n\r\n').encode() + content + f'\r\n--{boundary}--\r\n'.encode()
            return call(path, payload, content_type="multipart/form-data; boundary=" + boundary)
        assert "Upload" in call("/upload")[0]
        body, _ = multipart("/upload", "titre", "fichier", b"direct-file")
        assert "Fichier enregistré" in body and "&lt;script&gt;" in body
        body, _ = multipart("/upload/objet", "document.titre", "document.fichier", b"dto-file")
        assert "Fichier enregistré" in body
        files = list((work / "uploads").iterdir())
        assert len(files) == 2 and all(file.suffix == ".upload" for file in files)
        assert {file.read_bytes() for file in files} == {b"direct-file", b"dto-file"}
        body, _ = multipart("/upload", "titre", "fichier", b"", "")
        assert "Choisissez un fichier" in body
        boundary = "large-file"
        payload = (f'--{boundary}\r\nContent-Disposition: form-data; name="fichier"; filename="large.bin"\r\n\r\n').encode() + b"x" * (10 * 1024 * 1024 + 1) + f'\r\n--{boundary}--\r\n'.encode()
        call("/upload", payload, status=413, content_type="multipart/form-data; boundary=" + boundary)
        assert len(list((work / "uploads").iterdir())) == 2
        print("OK : sprint 9, upload direct/DTO, stockage, absence de fichier et limite 10 Mio")
    if stage >= 10:
        call("/session/profil", status=401)
        call("/session/admin", status=401)
        member_cookies, admin_cookies = http.cookiejar.CookieJar(), http.cookiejar.CookieJar()
        member = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(member_cookies))
        admin = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(admin_cookies))
        call("/session", client=member)
        before = next(c.value for c in member_cookies if c.name == "JSESSIONID")
        call("/session/connexion", {"utilisateur": "Aina <script>", "role": "membre"}, client=member)
        after = next(c.value for c in member_cookies if c.name == "JSESSIONID")
        assert before != after
        body, _ = call("/session/profil", client=member)
        assert json.loads(body) == {"utilisateur": "Aina <script>"}
        body, _ = call("/session/raw", client=member)
        assert json.loads(body) == {"utilisateur": "Aina <script>"}
        assert "&lt;script&gt;" in call("/session", client=member)[0]
        call("/session/admin", client=member, status=403)
        call("/session/connexion", {"utilisateur": "Docteur", "role": "admin"}, client=admin)
        body, _ = call("/session/admin", client=admin)
        assert json.loads(body) == {"utilisateur": "Docteur", "role": "admin"}
        assert json.loads(call("/session/profil", client=member)[0])["utilisateur"] == "Aina <script>"
        call("/session/deconnexion", {}, client=member)
        call("/session/profil", client=member, status=401)
        assert json.loads(call("/session/admin", client=admin)[0])["utilisateur"] == "Docteur"
        call("/session/deconnexion", {}, client=admin)
        call("/session/admin", client=admin, status=401)
        print("OK : sprint 10, persistance et isolation des sessions, rotation d’ID, rôles et déconnexion")




def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--tomcat-home", default=os.environ.get("TOMCAT_HOME"), required=not bool(os.environ.get("TOMCAT_HOME")))
    parser.add_argument("--build-root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--stage", type=int, choices=[8, 9, 10], default=8)
    args = parser.parse_args()
    home = Path(args.tomcat_home).resolve()
    work = Path(tempfile.mkdtemp(prefix="fitahiana-http-"))
    for name in ("logs", "temp", "webapps", "work", "bin", "uploads"):
        (work / name).mkdir()
    (work / "bin/setenv.sh").write_text("# Configuration de test isolée\n")
    shutil.copytree(home / "conf", work / "conf")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (work / "conf/server.xml").write_text(f'<Server port="-1"><Service name="Catalina"><Connector address="127.0.0.1" port="{port}" protocol="HTTP/1.1" maxSwallowSize="-1"/><Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false"/></Engine></Service></Server>')
    shutil.copy(args.build_root / "TestFitahianaFw/target/TestFitahianaFw.war", work / "webapps/TestFitahianaFw.war")
    env = dict(os.environ, CATALINA_HOME=str(home), CATALINA_BASE=str(work), FITAHIANA_UPLOAD_DIR=str(work / "uploads"))
    with (work / "logs/test.log").open("w") as log:
        process = subprocess.Popen([str(home / "bin/catalina.sh"), "run"], env=env, stdout=log, stderr=subprocess.STDOUT)
        try:
            base = f"http://127.0.0.1:{port}/TestFitahianaFw"
            deadline = time.monotonic() + 40
            while True:
                try:
                    with urllib.request.urlopen(base + "/test", timeout=2) as response:
                        if response.status == 200:
                            break
                except OSError:
                    pass
                if process.poll() is not None or time.monotonic() > deadline:
                    raise RuntimeError("Tomcat indisponible ; voir " + str(work / "logs"))
                time.sleep(.3)
            run_checks(base, args.stage, work)
        finally:
            process.terminate()
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
            print("Journaux :", work / "logs")


if __name__ == "__main__":
    main()
