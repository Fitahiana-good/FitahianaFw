"""Test réel Tomcat -> RabbitMQ -> consumer QR, puis rattrapage API/CDN.

Prérequis : mvn verify, TOMCAT_HOME, broker avec plugin management actif.
Le test utilise sa propre base, ses répertoires et une file unique supprimée à la fin.
"""
import base64
import contextlib
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import urllib.parse
import urllib.request
import uuid

from sprint2_smoke import ROOT, free_port, request, stop, wait_until


def main():
    tomcat = Path(os.environ["TOMCAT_HOME"]).resolve()
    management = os.environ.get("SANTE_RABBITMQ_MANAGEMENT_URL", "http://127.0.0.1:15672")
    host = os.environ.get("SANTE_RABBITMQ_HOST", "127.0.0.1")
    port = os.environ.get("SANTE_RABBITMQ_PORT", "5672")
    user = os.environ.get("SANTE_RABBITMQ_USER", "guest")
    password = os.environ.get("SANTE_RABBITMQ_PASSWORD", "guest")
    vhost = os.environ.get("SANTE_RABBITMQ_VHOST", "/")
    queue = "sante-smoke-" + uuid.uuid4().hex
    queue_url = "/api/queues/" + urllib.parse.quote(vhost, safe="") + "/" + queue
    auth = "Basic " + base64.b64encode((user + ":" + password).encode()).decode()

    def broker(path, method="GET", body=None):
        data = None if body is None else json.dumps(body).encode()
        req = urllib.request.Request(management + path, data=data, method=method,
                                     headers={"Authorization": auth, "Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=10) as response:
            data = response.read()
            return json.loads(data) if data else None

    def publish(body):
        path = "/api/exchanges/" + urllib.parse.quote(vhost, safe="") + "/amq.default/publish"
        assert broker(path, "POST", {"properties": {"delivery_mode": 2}, "routing_key": queue,
                                     "payload": body, "payload_encoding": "string"})["routed"]

    overview = broker("/api/overview")
    print("Broker réel : RabbitMQ", overview["rabbitmq_version"], flush=True)
    work = Path(tempfile.mkdtemp(prefix="sante-sprint3-"))
    processes = []
    with contextlib.ExitStack() as stack:
        def start(command, env, name):
            log = stack.enter_context((work / (name + ".log")).open("w"))
            process = subprocess.Popen(command, env=env, stdout=log, stderr=subprocess.STDOUT)
            processes.append(process)
            return process

        try:
            base = work / "tomcat"
            for name in ("logs", "temp", "webapps", "work", "data", "bin"):
                (base / name).mkdir(parents=True)
            (base / "bin/setenv.sh").write_text("# Test isolé\n")
            shutil.copytree(tomcat / "conf", base / "conf")
            java_port = free_port()
            api = f"http://127.0.0.1:{java_port}/Sante"
            (base / "conf/server.xml").write_text(
                f'<Server port="-1"><Service name="Catalina"><Connector address="127.0.0.1" port="{java_port}" protocol="HTTP/1.1"/>'
                '<Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false"/></Engine></Service></Server>')
            shutil.copy(ROOT / "Sante/target/Sante.war", base / "webapps/Sante.war")
            token, doctor_password = uuid.uuid4().hex + uuid.uuid4().hex, uuid.uuid4().hex
            qr = work / "qr"
            qr.mkdir()
            env = dict(os.environ, CATALINA_HOME=str(tomcat), CATALINA_BASE=str(base),
                       SANTE_DB_URL="jdbc:h2:file:" + str(base / "data/sante"),
                       SANTE_DB_USER="sa", SANTE_DB_PASSWORD="",
                       SANTE_ADMIN_EMAIL="doctor@example.test", SANTE_ADMIN_PASSWORD=doctor_password,
                       SANTE_API_TOKEN=token, SANTE_RABBITMQ_QUEUE=queue,
                       SANTE_RABBITMQ_HOST=host, SANTE_RABBITMQ_PORT=port,
                       SANTE_RABBITMQ_USER=user, SANTE_RABBITMQ_PASSWORD=password,
                       SANTE_RABBITMQ_VHOST=vhost,
                       SANTE_RABBITMQ_URL=os.environ.get("SANTE_RABBITMQ_URL",
                           "amqp://" + urllib.parse.quote(user, safe="") + ":" + urllib.parse.quote(password, safe="")
                           + "@" + host + ":" + port + "/" + urllib.parse.quote(vhost, safe="")))
            tomcat_command = [str(tomcat / "bin/catalina.sh"), "run"]
            server = start(tomcat_command, env, "tomcat")
            wait_until(lambda: request(api + "/login"), "Tomcat")
            spec = importlib.util.spec_from_file_location("sprint1_http", ROOT / "Sante/tests/http_smoke.py")
            ui = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(ui)
            ui.BASE = api
            doctor = ui.browser()
            ui.login(doctor, "doctor@example.test", doctor_password)

            def patients():
                return json.loads(request(api + "/api/patients/getAll", token=token)[0])

            def create(name):
                email = uuid.uuid4().hex + "@example.test"
                form = ui.call(doctor, "/patients/create")
                page = ui.call(doctor, "/patients/save", {"nom": name, "email": email,
                    "password": doctor_password, "csrf": ui.csrf(form)})
                patient = next(p for p in patients() if p["email"] == email)
                return patient["id"], page

            def image(ident):
                return qr / f"patient/{ident}/qrcode/{ident}-qrcode.jpeg"

            first, _ = create("Avant consumer")
            info = broker(queue_url)
            assert info["durable"] and not info["auto_delete"]
            sample = broker(queue_url + "/get", "POST", {"count": 1, "ackmode": "ack_requeue_true", "encoding": "auto"})
            assert sample[0]["payload"] == str(first)
            assert sample[0]["properties"]["delivery_mode"] == 2
            assert not image(first).exists()
            print("OK : producer du controller, file durable, message persistant visible via management", flush=True)

            java = os.environ.get("JAVA", "java")
            command = [java, "-jar", str(ROOT / "PatientQrWorker/target/patient-qr-worker.jar"),
                       "--directory", str(qr), "--php-url", "http://localhost:7777"]
            consumer = start(command, env, "consumer")
            wait_until(lambda: image(first).exists(), "QR du message en attente")
            assert image(first).read_bytes()[:2] == b"\xff\xd8"
            original = image(first).stat().st_mtime_ns
            publish("not-a-patient-id")
            publish("9223372036854775808")
            publish(str(first))
            second, _ = create("Consumer actif")
            wait_until(lambda: image(second).exists(), "QR en temps réel")
            wait_until(lambda: broker(queue_url).get("messages", -1) == 0, "ack des messages")
            assert image(first).stat().st_mtime_ns == original
            stop(consumer)
            assert consumer.returncode in (0, 143, -15), consumer.returncode
            wait_until(lambda: broker(queue_url).get("consumers", -1) == 0,
                       "annulation du consumer après SIGTERM")
            print("OK : consumer, QR JPEG, invalides acquittés, doublon conservé, arrêt SIGTERM", flush=True)

            # Une mise à jour ne publie pas d'événement de création.
            form = ui.call(doctor, f"/patients/edit?id={second}")
            patient = next(p for p in patients() if p["id"] == second)
            ui.call(doctor, "/patients/save", {"id": second, "nom": "Modifié", "email": patient["email"],
                "password": "", "csrf": ui.csrf(form)})
            assert broker(queue_url + "/get", "POST", {"count": 10, "ackmode": "ack_requeue_true", "encoding": "auto"}) == []

            # Redémarrer uniquement notre Tomcat vers un port AMQP indisponible.
            stop(server)
            env["SANTE_RABBITMQ_PORT"] = str(free_port())
            server = start(tomcat_command, env, "tomcat-broker-unavailable")
            wait_until(lambda: request(api + "/login"), "Tomcat sans broker")
            doctor = ui.browser()
            ui.login(doctor, "doctor@example.test", doctor_password)
            third, page = create("Broker indisponible")
            assert "Patient enregistré. La génération du QR est différée" in page
            assert len(patients()) == 3
            assert "génération du QR est différée" not in ui.call(doctor, "/patients")
            assert not image(third).exists()

            sync = [java, "-jar", str(ROOT / "standalone/synchro/target/patient-qr-sync.jar"),
                    "--api-url", api, "--directory", str(qr), "--php-url", "http://localhost:7777", "--once"]
            subprocess.run(sync, env=env, check=True)
            assert image(third).exists()
            listing = ui.call(doctor, "/patients")
            ui.call(doctor, "/patients/delete", {"id": first, "csrf": ui.csrf(listing)})
            subprocess.run(sync, env=env, check=True)
            assert not image(first).parent.parent.exists()
            for ident in (second, third):
                listing = ui.call(doctor, "/patients")
                ui.call(doctor, "/patients/delete", {"id": ident, "csrf": ui.csrf(listing)})
            subprocess.run(sync, env=env, check=True)
            assert image(second).exists() and image(third).exists()  # liste vide protégée
            stop(server)
            assert subprocess.run(sync, env=env, capture_output=True).returncode != 0
            assert image(second).exists() and image(third).exists()
            print("OK : panne broker sans doublon, rattrapage, suppression orphelins, protections API vide/indisponible", flush=True)
        finally:
            for process in reversed(processes):
                stop(process)
            broker(queue_url, "DELETE")
            print("Journaux de test :", work, flush=True)


if __name__ == "__main__":
    main()
