"""Parcours Sprint 4 sur une base, un Tomcat et un portail PHP isolés."""
import contextlib
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import uuid
from sprint2_smoke import ROOT, free_port, stop, wait_until


def call(client, url, data=None, expected=200, headers=None):
    payload = urllib.parse.urlencode(data, doseq=True).encode() if data is not None else None
    req = urllib.request.Request(url, data=payload, headers=headers or {})
    try:
        response = client.open(req, timeout=25)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        body = response.read().decode()
        assert response.status == expected, (url, response.status, body[:500])
        return body, response.geturl(), response.headers


def main():
    tomcat = Path(os.environ['TOMCAT_HOME']).resolve()
    php_binary = os.environ.get('PHP', '/Applications/XAMPP/xamppfiles/bin/php')
    work = Path(tempfile.mkdtemp(prefix='sante-sprint4-'))
    processes = []
    spec = importlib.util.spec_from_file_location('ui', ROOT / 'Sante/tests/http_smoke.py')
    ui = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ui)
    with contextlib.ExitStack() as stack:
        def start(command, env, name):
            log = stack.enter_context((work / (name + '.log')).open('w'))
            process = subprocess.Popen(command, env=env, stdout=log, stderr=subprocess.STDOUT)
            processes.append(process)
            return process
        try:
            java_port, php_port = free_port(), free_port()
            api = f'http://127.0.0.1:{java_port}/Sante'
            portal = f'http://127.0.0.1:{php_port}'
            base = work / 'tomcat'
            for name in ('logs','temp','webapps','work','data','bin'):
                (base / name).mkdir(parents=True)
            (work / 'sessions').mkdir()
            (base / 'bin/setenv.sh').write_text('# Isolé\n')
            shutil.copytree(tomcat / 'conf', base / 'conf')
            (base / 'conf/server.xml').write_text(f'<Server port="-1"><Service name="Catalina"><Connector address="127.0.0.1" port="{java_port}" protocol="HTTP/1.1"/><Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false"/></Engine></Service></Server>')
            shutil.copy(ROOT / 'Sante/target/Sante.war', base / 'webapps/Sante.war')
            token, password = uuid.uuid4().hex + uuid.uuid4().hex, uuid.uuid4().hex
            env = dict(os.environ, CATALINA_HOME=str(tomcat), CATALINA_BASE=str(base),
                SANTE_DB_URL='jdbc:h2:file:' + str(base / 'data/sante'), SANTE_DB_USER='sa', SANTE_DB_PASSWORD='',
                SANTE_ADMIN_EMAIL='doctor@example.test', SANTE_ADMIN_PASSWORD=password,
                SANTE_API_TOKEN=token, SANTE_API_BASE_URL=api, SANTE_PHP_SESSION_PATH=str(work / 'sessions'),
                SANTE_RABBITMQ_HOST='127.0.0.1', SANTE_RABBITMQ_PORT=str(free_port()))
            tomcat_command = [str(tomcat / 'bin/catalina.sh'),'run']
            server = start(tomcat_command, env, 'tomcat')
            wait_until(lambda: call(ui.browser(),api + '/login'), 'Tomcat')
            start([php_binary,'-S',f'127.0.0.1:{php_port}','-t',str(ROOT / 'PatientPortal/public'),str(ROOT / 'PatientPortal/public/router.php')],env,'php')
            wait_until(lambda: call(ui.browser(),portal + '/patient/2'), 'PHP')
            ui.BASE = api
            doctor = ui.browser()
            ui.login(doctor,'doctor@example.test',password)
            raw = ui.browser()
            def api_call(path, grant=None, data=None, expected=200):
                headers = {'Authorization': 'Bearer ' + token}
                if grant: headers['X-Sante-Session'] = grant
                return json.loads(call(raw,api + path,data,expected,headers)[0])
            def login_api(email):
                return api_call('/api/auth/login',data={'email':email,'password':password})['token']
            doctor_grant = login_api('doctor@example.test')
            api_call('/api/auth/login',data={'email':'doctor@example.test','password':'bad'},expected=401)
            api_call('/api/patients/findById?id=2',expected=401)
            def create_patient(name):
                email = uuid.uuid4().hex + '@example.test'
                form = ui.call(doctor,'/patients/create')
                ui.call(doctor,'/patients/save',{'nom':name,'email':email,'password':password,'csrf':ui.csrf(form)})
                return next(p for p in api_call('/api/patients/getAll') if p['email']==email)
            patient = create_patient('Patient <script>test</script>')
            other = create_patient('Autre patient')
            form = ui.call(doctor,'/etablissements/create')
            ui.call(doctor,'/etablissements/save',{'nom':'Clinique <test>','adresse':'Adresse test','csrf':ui.csrf(form)})
            def medicine(label):
                form = ui.call(doctor,'/medicaments/create')
                page,url,_ = call(doctor,api + '/medicaments/save',{'libelle':label,'csrf':ui.csrf(form)})
                return int(urllib.parse.parse_qs(urllib.parse.urlparse(url).query)['id'][0])
            med1, med2 = medicine('Médicament <b>un</b>'), medicine('Médicament deux')
            unused = medicine('À modifier')
            form = ui.call(doctor,f'/medicaments/edit?id={unused}')
            assert 'Nouveau libellé' in ui.call(doctor,'/medicaments/save',{'id':unused,'libelle':'Nouveau libellé','csrf':ui.csrf(form)})
            form = ui.call(doctor,f'/medicaments/detail?id={unused}')
            ui.call(doctor,'/medicaments/delete',{'id':unused,'csrf':ui.csrf(form)})
            assert 'Nouveau libellé' not in ui.call(doctor,'/medicaments')
            form = ui.call(doctor,'/consultations/create')
            selection = re.search(r'<select name="patientId".*?</select>',form,re.S).group()
            internal_id = re.search(r'<option value="(\d+)"[^>]*>[^<]*' + re.escape(patient['email']),selection).group(1)
            assert int(internal_id) != patient['id']
            establishment = re.search(r'<select name="etablissementId".*?<option value="(\d+)"',form,re.S).group(1)
            params = re.findall(r'name="parametreId" value="(\d+)"',form)
            assert len(params)==4
            payload = {'patientId':internal_id,'etablissementId':establishment,'dateHeure':'2026-12-16T10:30',
                'parametreId':params,'valeur':['72','36.8','120/80','65'],'medicamentId':[str(med1),str(med2)],
                'posologie':['Texte <script>prescription</script>','Autre posologie'],'nombreJours':['5','2'],
                'csrf':ui.csrf(form),'medecinId':'99999'}
            bad = dict(payload,nombreJours=['0','2'])
            invalid,_,_ = call(doctor,api + '/consultations/save',bad)
            assert 'invalide' in invalid
            invalid,_,_ = call(doctor,api + '/consultations/save',dict(payload,valeur=['72']))
            assert 'Lignes de consultation invalides' in invalid
            assert api_call('/api/patients/findById?id=' + str(patient['id']),doctor_grant)['consultations']==[]
            call(doctor,api + '/consultations/save',dict(payload,csrf='bad'),403)
            result,_,_ = call(doctor,api + '/consultations/save',payload)
            assert 'Ordonnance' in result and '&lt;script&gt;prescription' in result
            profile = api_call('/api/patients/findById?id=' + str(patient['id']),doctor_grant)
            assert len(profile['consultations'])==1
            consult_id = profile['consultations'][0]['id']
            details_path = f'/api/consultations/getConsultationDetails?id={consult_id}&patientId={patient["id"]}'
            detail = api_call(details_path,doctor_grant)
            assert len(detail['parametres'])==4 and len(detail['ordonnance']['lignes'])==2
            assert detail['medecin']['utilisateurId']==1
            assert 'password' not in json.dumps(detail)
            assert len(api_call('/api/patients/consultations?id=' + str(patient['id']),doctor_grant))==1
            api_call(f'/api/consultations/getConsultationDetails?id={consult_id}&patientId={other["id"]}',doctor_grant,expected=404)
            api_call('/api/consultations/getConsultationDetails?id=bad&patientId=2',doctor_grant,expected=400)
            patient_grant = login_api(patient['email'])
            api_call('/api/patients/findById?id=' + str(patient['id']),patient_grant)
            api_call('/api/patients/findById?id=' + str(other['id']),patient_grant,expected=403)
            api_call(f'/api/consultations/getConsultationDetails?id={consult_id}&patientId={other["id"]}',patient_grant,expected=403)
            logged_patient = ui.browser()
            home = ui.login(logged_patient,patient['email'],password)
            for path in ('/consultations/create','/medicaments','/etablissements'):
                ui.call(logged_patient,path,expected=403)
            call(logged_patient,api + '/consultations/save',dict(payload,csrf=ui.csrf(home)),403)
            assert 'assets/consultation.js' in form
            assert 'addEventListener' in call(doctor,api + '/assets/consultation.js')[0]
            print('OK : catalogues, formulaire multilignes, médecin connecté, validation, transaction et API protégée',flush=True)
            def portal_login(client, email, ident):
                url = portal + '/patient/' + str(ident)
                page,_,_ = call(client,url)
                return call(client,url,{'action':'login','email':email,'password':password,'csrf':ui.csrf(page)})[0]
            client = ui.browser()
            url = portal + '/patient/' + str(patient['id'])
            anonymous,_,headers = call(client,url)
            assert 'Connexion à la fiche' in anonymous and patient['email'] not in anonymous
            assert 'no-store' in headers['Cache-Control']
            call(client,url,{'action':'login','email':patient['email'],'password':password},403)
            page = portal_login(client,patient['email'],patient['id'])
            assert patient['email'] in page and 'Clinique &lt;test&gt;' in page
            detail_url = url + '/consultation/' + str(consult_id)
            page,_,_ = call(client,detail_url)
            assert '&lt;script&gt;prescription&lt;/script&gt;' in page and '<script>prescription</script>' not in page
            assert 'Médicament &lt;b&gt;un&lt;/b&gt;' in page and '120/80' in page
            assert token not in page and patient_grant not in page
            call(client,portal + '/patient/' + str(other['id']),expected=403)
            call(client,url,{'action':'logout','csrf':ui.csrf(page)})
            assert 'Connexion à la fiche' in call(client,url)[0]
            doc_portal = ui.browser()
            doctor_page = portal_login(doc_portal,'doctor@example.test',patient['id'])
            assert 'Consultations' in doctor_page
            call(doc_portal,url + '/consultation/99999',expected=404)
            # Les éléments utilisés restent protégés contre la suppression.
            page = ui.call(doctor,'/patients')
            assert 'ne peut pas être supprimé' in ui.call(doctor,'/patients/delete',{'id':patient['id'],'csrf':ui.csrf(page)})
            page = ui.call(doctor,f'/medicaments/detail?id={med1}')
            assert 'déjà utilisé' in ui.call(doctor,'/medicaments/delete',{'id':med1,'csrf':ui.csrf(page)})
            api_call('/api/auth/logout',patient_grant,data={})
            api_call('/api/patients/findById?id=' + str(patient['id']),patient_grant,expected=401)
            stop(server)
            call(doc_portal,url,expected=502)
            assert 'Connexion à la fiche' in call(doc_portal,url,{'action':'logout','csrf':ui.csrf(doctor_page)})[0]
            server = start(tomcat_command,env,'tomcat-restart')
            wait_until(lambda: call(ui.browser(),api + '/login'),'redémarrage Tomcat')
            api_call('/api/patients/findById?id=' + str(patient['id']),doctor_grant,expected=401)
            renewed_grant = login_api('doctor@example.test')
            assert len(api_call('/api/patients/findById?id=' + str(patient['id']),renewed_grant)['consultations'])==1
            assert 'Consultations' in portal_login(doc_portal,'doctor@example.test',patient['id'])
            print('OK : portail PHP réel, connexion, historique, détails, CSRF, isolation patient, déconnexion, panne API et données conservées après redémarrage',flush=True)
        finally:
            for process in reversed(processes): stop(process)
            print('Journaux de test :',work,flush=True)

if __name__=='__main__': main()
