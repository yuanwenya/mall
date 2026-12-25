"""Read-only Jar contracts: no main method, Spring context or service is started."""
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

ROOT=Path(__file__).resolve().parents[2]
MAINS={
 'mall-admin':'com.yuan.malladmin.MallAdminApplication',
 'mall-auth':'com.yuan.mallauth.MallAuthApplication',
 'mall-gateway':'com.yuan.mallgateway.MallGatewayApplication',
 'mall-portal':'com.yuan.mallportal.MallPortalApplication',
 'mall-search':'com.yuan.mallsearch.MallSearchApplication',
}


def validate():
    result={}
    for module,main in MAINS.items():
        path=ROOT/module/'target/app.jar'
        with ZipFile(path) as jar:
            text=jar.read('META-INF/MANIFEST.MF').decode().replace('\r\n ','').replace('\n ','')
            manifest=dict(line.split(': ',1) for line in text.splitlines() if ': ' in line)
            if manifest.get('Start-Class')!=main:raise ValueError('Unexpected Start-Class: '+module)
            launcher='PropertiesLauncher' if module=='mall-portal' else 'JarLauncher'
            if not manifest.get('Main-Class','').endswith(launcher):raise ValueError('Unexpected launcher: '+module)
            entry='BOOT-INF/classes/'+main.replace('.','/')+'.class'
            if int.from_bytes(jar.read(entry)[6:8],'big')!=61:raise ValueError('Application bytecode is not Java17')
            if module=='mall-portal':
                for name in ['com.yuan.mallmemberapi.MemberApiApplication','com.yuan.mallcartwriteapi.CartWriteApiApplication','com.yuan.mallmaintenance.OrderRecoveryApplication']:
                    if 'BOOT-INF/classes/'+name.replace('.','/')+'.class' not in jar.namelist():raise ValueError('Missing alternate portal entry point')
            if module=='mall-admin':
                migrations=list((ROOT/'database/migration').glob('*.sql'))
                for migration in migrations:
                    if jar.read('BOOT-INF/classes/db/migration/'+migration.name)!=migration.read_bytes():raise ValueError('Packaged migration differs: '+migration.name)
                result['migration_files']=len(migrations)
            result[module]={'sha256':hashlib.sha256(path.read_bytes()).hexdigest(),'bytes':path.stat().st_size,'main':main,'launcher':launcher}
    result['scope']='Jar structure and source migration bytes only; no container or application launched'
    return result


if __name__=='__main__':print(json.dumps(validate(),indent=2))
