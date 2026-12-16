"""Test complet isolé : Tomcat, Apache/PHP, programme autonome et CDN.

Prérequis : mvn verify ; JAVA_HOME/JAVA, TOMCAT_HOME et XAMPP_HOME.
Aucune configuration système ni fichier hosts n'est modifié.
"""
import contextlib
import importlib.util
import json
import os
from pathlib import Path
import shutil
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parents[2]


def free_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def request(url, expected=200, token=None, grant=None):
    headers = {"Authorization": "Bearer " + token} if token else {}
    if grant:
        headers["X-Sante-Session"] = grant
    try:
        response = urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        body = response.read()
        assert response.status == expected, (url, response.status, body[:300])
        return body, response.headers


def api_login(api, token, email, password):
    import urllib.parse
    data = urllib.parse.urlencode({"email": email, "password": password}).encode()
    req = urllib.request.Request(api + "/api/auth/login", data=data,
                                 headers={"Authorization": "Bearer " + token})
    with urllib.request.urlopen(req, timeout=20) as response:
        return json.loads(response.read())["token"]


def portal_request(client, url, data=None, expected=200):
    import urllib.parse
    payload = urllib.parse.urlencode(data).encode() if data is not None else None
    try:
        response = client.open(url, payload, timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        body = response.read()
        assert response.status == expected, (url, response.status, body[:300])
        return body, response.headers


def wait_until(check, description):
    deadline = time.monotonic() + 40
    while time.monotonic() < deadline:
        try:
            result = check()
            if result:
                return result
        except (OSError, AssertionError):
            pass
        time.sleep(0.3)
    raise AssertionError("Délai dépassé : " + description)


def stop(process):
    if process and process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=15)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()


def main():
    tomcat = Path(os.environ["TOMCAT_HOME"]).resolve()
    xampp = Path(os.environ.get("XAMPP_HOME", "/Applications/XAMPP/xamppfiles")).resolve()
    java = os.environ.get("JAVA", "java")
    work = Path(tempfile.mkdtemp(prefix="sante-sprint2-"))
    processes = []
    with contextlib.ExitStack() as stack:
        def start(command, env, name):
            log = stack.enter_context((work / (name + ".log")).open("w"))
            process = subprocess.Popen(command, env=env, stdout=log, stderr=subprocess.STDOUT)
            processes.append(process)
            return process

        try:
            java_port, cdn_port, php_port = free_port(), free_port(), free_port()
            api = f"http://127.0.0.1:{java_port}/Sante"
            cdn = f"http://127.0.0.1:{cdn_port}"
            php = f"http://127.0.0.1:{php_port}"
            token, password = uuid.uuid4().hex + uuid.uuid4().hex, uuid.uuid4().hex
            base = work / "tomcat"
            for name in ("logs", "temp", "webapps", "work", "data", "bin"):
                (base / name).mkdir(parents=True)
            (base / "bin/setenv.sh").write_text("# Test isolé\n")
            shutil.copytree(tomcat / "conf", base / "conf")
            (base / "conf/server.xml").write_text(f'<Server port="-1"><Service name="Catalina"><Connector address="127.0.0.1" port="{java_port}" protocol="HTTP/1.1"/><Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false"/></Engine></Service></Server>')
            shutil.copy(ROOT / "Sante/target/Sante.war", base / "webapps/Sante.war")
            qr_root = work / "qr"
            qr_root.mkdir()
            session_path = work / "php-sessions"
            session_path.mkdir()
            env = dict(os.environ, CATALINA_HOME=str(tomcat), CATALINA_BASE=str(base),
                       SANTE_DB_URL="jdbc:h2:file:" + str(base / "data/sante"), SANTE_DB_USER="sa", SANTE_DB_PASSWORD="",
                       SANTE_ADMIN_EMAIL="doctor@example.test", SANTE_ADMIN_PASSWORD=password,
                       SANTE_API_TOKEN=token, SANTE_API_BASE_URL=api, SANTE_CDN_BASE_URL=cdn,
                       SANTE_PHP_SESSION_PATH=str(session_path),
                       # Le parcours historique teste le rattrapage sans dépendre du broker.
                       SANTE_RABBITMQ_HOST="127.0.0.1", SANTE_RABBITMQ_PORT=str(free_port()),
                       SANTE_QR_ROOT=str(qr_root), SANTE_PHP_ROOT=str(ROOT / "PatientPortal/public"))
            server = start([str(tomcat / "bin/catalina.sh"), "run"], env, "tomcat")
            wait_until(lambda: request(api + "/login"), "Tomcat")

            template = (ROOT / "deploy/apache/sante-vhosts.conf.example").read_text()
            for old, new in (("Listen 8081", f"Listen 127.0.0.1:{cdn_port}"), ("Listen 7777", f"Listen 127.0.0.1:{php_port}"), ("*:8081", f"*:{cdn_port}"), ("*:7777", f"*:{php_port}")):
                template = template.replace(old, new)
            modules = ("unixd", "authz_core", "mime", "dir", "rewrite", "headers", "env")
            config = f'ServerRoot "{xampp}"\nServerName localhost\nPidFile "{work}/httpd.pid"\nErrorLog "{work}/apache-error.log"\n'
            config += "\n".join(f'LoadModule {name}_module "{xampp}/modules/mod_{name}.so"' for name in modules)
            config += f'\nLoadModule php_module "{xampp}/modules/libphp.so"\nPHPIniDir "{xampp}/etc"\nAddType application/x-httpd-php .php\nTypesConfig "{xampp}/etc/mime.types"\nUser #{os.getuid()}\nGroup #{os.getgid()}\n' + template
            apache_config = work / "httpd.conf"
            apache_config.write_text(config)
            subprocess.run([str(xampp / "bin/httpd"), "-t", "-f", str(apache_config)], env=env, check=True)
            start([str(xampp / "bin/httpd"), "-X", "-f", str(apache_config)], env, "apache")
            wait_until(lambda: request(php + "/patient/999999"), "Apache PHP")

            spec = importlib.util.spec_from_file_location("sprint1_http", ROOT / "Sante/tests/http_smoke.py")
            ui = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(ui)
            ui.BASE = api
            doctor = ui.browser()
            assert "Gérer les patients" in ui.login(doctor, "doctor@example.test", password)
            grant = api_login(api, token, "doctor@example.test", password)
            request(api + "/api/patients/getAll", 401)
            request(api + "/api/patients/getAll", 401, "wrong-token")
            data, headers = request(api + "/api/patients/getAll", token=token)
            assert json.loads(data) == [] and "application/json" in headers["Content-Type"]
            assert not headers.get("Set-Cookie")
            for bad in ("", "0", "-1", "abc", "9223372036854775808"):
                request(api + "/api/patients/findById?id=" + bad, 400, token, grant)
            request(api + "/api/patients/findById?id=999999", 404, token, grant)

            def create_patient(name):
                email = "smoke-" + uuid.uuid4().hex + "@example.test"
                form = ui.call(doctor, "/patients/create")
                ui.call(doctor, "/patients/save", {"nom": name, "email": email, "password": password, "csrf": ui.csrf(form)})
                records = json.loads(request(api + "/api/patients/getAll", token=token)[0])
                patient = next(p for p in records if p["email"] == email)
                assert set(patient) == {"id", "nom", "email"}
                return patient

            first = create_patient("Aina <script>test</script>")
            ident = first["id"]
            assert json.loads(request(api + f"/api/patients/findById?id={ident}", token=token, grant=grant)[0]) == dict(first, consultations=[])
            command = [java, "-jar", str(ROOT / "standalone/synchro/target/patient-qr-sync.jar"), "--api-url", api, "--directory", str(qr_root), "--php-url", php]
            subprocess.run(command + ["--once"], env=env, check=True)
            image_path = qr_root / f"patient/{ident}/qrcode/{ident}-qrcode.jpeg"
            image = image_path.read_bytes()
            assert image[:2] == b"\xff\xd8"
            before = image_path.stat().st_mtime_ns
            subprocess.run(command + ["--once"], env=env, check=True)
            assert image_path.stat().st_mtime_ns == before
            image_url = cdn + f"/patient/{ident}/qrcode/{ident}-qrcode.jpeg"
            body, headers = request(image_url)
            assert body == image and headers["Content-Type"].startswith("image/jpeg")
            # Le VirtualHost ne publie pas les fichiers temporaires ou arbitraires.
            (qr_root / "private.txt").write_text("private")
            request(cdn + "/private.txt", 403)
            request(cdn + "/patient/", 403)
            detail = ui.call(doctor, f"/patients/detail?id={ident}")
            assert image_url in detail
            portal_client = ui.browser()
            login_page = portal_request(portal_client, php + f"/patient/{ident}")[0].decode()
            body, headers = portal_request(portal_client, php + f"/patient/{ident}",
                {"action": "login", "email": "doctor@example.test", "password": password, "csrf": ui.csrf(login_page)})
            assert first["email"] in body.decode() and "&lt;script&gt;" in body.decode()
            assert "<script>test</script>" not in body.decode() and token not in body.decode()
            request(php + "/patient/not-an-id", 404)
            worker = start(command + ["--interval-seconds", "1"], env, "worker")
            second = create_patient("Patient du cycle suivant")
            wait_until(lambda: (qr_root / f'patient/{second["id"]}/qrcode/{second["id"]}-qrcode.jpeg').exists(), "refetch périodique")
            stop(worker)
            for patient in (first, second):
                listing = ui.call(doctor, "/patients")
                ui.call(doctor, "/patients/delete", {"id": patient["id"], "csrf": ui.csrf(listing)})
                portal_request(portal_client, php + f'/patient/{patient["id"]}', expected=404)
            stop(server)
            portal_request(portal_client, php + f"/patient/{ident}", expected=502)
            print("OK : API JSON et erreurs, QR JPEG, fichiers conservés, refetch périodique, Apache CDN, PHP et fiche Java")
        finally:
            for process in reversed(processes):
                stop(process)
            print("Journaux de test :", work)


if __name__ == "__main__":
    main()
