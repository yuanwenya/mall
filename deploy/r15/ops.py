"""R15 deployment tools. Mutating commands run only when the learner invokes them.

No shell-built host commands, no old project reuse, no current-database restore,
no automatic down -v, no password output. Python 3.10+ and Docker Compose v2.
"""
import argparse
import base64
from datetime import datetime, timezone
import getpass
import hashlib
import ipaddress
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import tarfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
APPS = ("nginx", "gateway", "auth", "member", "cart", "search", "admin")
MIGRATION_TABLES = ("flyway_schema_history", "ums_admin", "ums_admin_role_relation", "ums_member_account",
                    "sms_coupon_template", "sms_member_coupon", "oms_order_integration_hold",
                    "pms_product", "pms_sku_stock", "oms_order", "oms_order_item", "outbox_event",
                    "inbox_event", "inbox_failure", "payment_notification", "payment_refund_task",
                    "search_write_gate", "search_projection_task", "search_inbox", "export_job")
IMAGES = {"JAVA_BUILD_IMAGE", "JAVA_RUN_IMAGE", "NGINX_IMAGE", "MYSQL_IMAGE", "REDIS_IMAGE", "RABBIT_IMAGE", "NACOS_IMAGE", "ES_BASE_IMAGE", "PROMETHEUS_IMAGE", "GRAFANA_IMAGE", "TOOLBOX_IMAGE"}


def sha(path):
    digest = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def run(args, *, input=None, stdin=None, stdout=None, env=None, timeout=120):
    result = subprocess.run([str(x) for x in args], input=input, stdin=stdin,
                            stdout=stdout or subprocess.PIPE, stderr=subprocess.PIPE,
                            env=env, timeout=timeout, check=False)
    if result.returncode:
        # Child stderr can contain request/env data. Learner may inspect service logs separately.
        raise RuntimeError(f"Command failed (exit {result.returncode}); no secret-bearing stderr echoed")
    return result.stdout or b""


def read_env(path):
    values = {}
    for line in Path(path).read_text(encoding="utf-8-sig").splitlines():
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        key, value = line.split("=", 1)
        if not re.fullmatch(r"[A-Z][A-Z0-9_]*", key):
            raise ValueError("Invalid environment key")
        if key in values:
            raise ValueError("Duplicate environment key")
        values[key] = value
    return values


def validate_env(values):
    if not re.fullmatch(r"mall-r15-[a-z0-9][a-z0-9-]{0,40}", values["COMPOSE_PROJECT_NAME"]):
        raise ValueError("An isolated mall-r15-* Compose project is required")
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,63}", values["APP_VERSION"]):
        raise ValueError("Invalid immutable application version")
    if not re.fullmatch(r"mall_r15[a-z0-9_]*|mall_restore_[0-9]{14}_[0-9a-f]{8}", values["MYSQL_DATABASE"]):
        raise ValueError("Use a separate mall_r15* or tool-generated isolated restore database")
    if not values.get('REDIS_AUTH_DATABASE','1').isdigit() or int(values.get('REDIS_AUTH_DATABASE','1')) not in set(range(16))-{2}:
        raise ValueError('Use a bounded session database distinct from the rate-limit database 2')
    for prefix in ("BACKEND_PREFIX", "ENTRY_PREFIX"):
        network = ipaddress.ip_network(values[prefix] + ".0/24")
        if not network.is_private:
            raise ValueError("Private /24 networks are required")
    if values["BACKEND_PREFIX"] == values["ENTRY_PREFIX"]:
        raise ValueError("Entry and backend networks must differ")
    if values["R15_PROXY_IP"] != values["ENTRY_PREFIX"] + ".10":
        raise ValueError("Proxy IP must match the pinned Nginx entry-network address")
    if not values["EXPORT_VOLUME_NAME"].startswith(values["COMPOSE_PROJECT_NAME"] + "_"):
        raise ValueError("Export volume must belong to this isolated project")
    if not values['ES_VOLUME_NAME'].startswith(values['COMPOSE_PROJECT_NAME']+'_'):
        raise ValueError('ES volume must belong to this isolated project')
    for key in ("MYSQL_ROOT_PASSWORD", "MYSQL_PASSWORD", "REDIS_PASSWORD", "MALL_INTERNAL_CREDENTIAL",
                "MALL_SANDBOX_PAYMENT_SECRET", "RABBITMQ_PASSWORD", "GRAFANA_ADMIN_PASSWORD"):
        if not re.fullmatch(r"[A-Za-z0-9_-]{32,256}", values[key]):
            raise ValueError(f"Generate a fresh bounded secret for {key}")
    if len(base64.b64decode(values["NACOS_AUTH_TOKEN"], validate=True)) < 32:
        raise ValueError("Nacos token signing key must contain at least 32 decoded bytes")


def prepare(path):
    if path.exists():
        raise ValueError("Private env already exists; refusing to overwrite")
    values = read_env(HERE / ".env.r15.example")
    for key in ("MYSQL_ROOT_PASSWORD", "MYSQL_PASSWORD", "REDIS_PASSWORD", "MALL_INTERNAL_CREDENTIAL",
                "MALL_SANDBOX_PAYMENT_SECRET", "RABBITMQ_PASSWORD", "GRAFANA_ADMIN_PASSWORD", "NACOS_PASSWORD",
                "NACOS_AUTH_IDENTITY_KEY", "NACOS_AUTH_IDENTITY_VALUE"):
        values[key] = secrets.token_urlsafe(36)
    values["NACOS_AUTH_TOKEN"] = base64.b64encode(secrets.token_bytes(48)).decode("ascii")
    validate_env(values)
    path.parent.mkdir(parents=True, exist_ok=True)
    descriptor = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    with os.fdopen(descriptor, "w", encoding="utf-8", newline="\n") as stream:
        stream.write("# Private R15-only secrets. Use NACOS_PASSWORD when initializing the NEW console; generation alone does not initialize users.\n")
        stream.write("\n".join(key + "=" + value for key, value in values.items()) + "\n")
    print("Prepared a new private environment; no secrets printed. Use its NACOS_PASSWORD when initializing the NEW Nacos console.")


class Stack:
    def __init__(self, path):
        self.path = Path(path).resolve()
        self.values = read_env(self.path)
        validate_env(self.values)
        self.docker = os.environ.get("R15_DOCKER", "docker")
        self.compose = [self.docker, "compose", "--env-file", self.path, "-p", self.values["COMPOSE_PROJECT_NAME"],
                        "-f", HERE / "compose.yml", "-f", HERE / "compose.monitoring.yml", "--profile", "monitor"]

    def dc(self, *args, **kwargs):
        child=dict(kwargs.pop('env',None) or os.environ)
        # Explicit env files own interpolation; unrelated host variables must not override frozen values.
        for key in self.values:child.pop(key,None)
        return run(self.compose + list(args), env=child, **kwargs)

    def use_release_images(self, directory):
        path=directory.resolve()/"runtime-images.env"
        if path not in self.compose:
            self.compose[4:4]=["--env-file",path]

    def mysql(self, sql, database=None):
        command = ['sh', '-c', 'export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"; exec mysql -uroot --batch --skip-column-names "$@"', 'r15-mysql']
        if database:
            if not re.fullmatch(r"[a-zA-Z0-9_]{1,64}", database):
                raise ValueError("Invalid database identifier")
            command.append(database)
        return self.dc("exec", "-T", "mysql", *command, input=sql.encode("utf-8"), timeout=120).decode("utf-8")

    def config(self):
        return json.loads(self.dc("config", "--format", "json"))

    def assert_quiesced(self):
        running = set(self.dc("ps", "--status", "running", "--services").decode().split())
        if running.intersection(APPS):
            raise ValueError("Quiesce all application writers and Nginx first")

    def counts(self, database):
        return {name: int(self.mysql(f"SELECT COUNT(*) FROM `{name}`;", database).strip()) for name in MIGRATION_TABLES}

    def image_info(self, reference):
        template = '{"id":{{json .Id}},"digests":{{json .RepoDigests}},"os":{{json .Os}},"architecture":{{json .Architecture}}}'
        return json.loads(run([self.docker, "image", "inspect", "--format", template, reference]))


def deployment_files():
    paths = [p for p in HERE.rglob("*") if p.is_file() and not any(part in {"private", "releases", "backups", "__pycache__"} for part in p.parts)
             and p.name != ".env.r15"]
    return sorted(paths)


def freeze(stack, directory, nacos_export, rabbit_definitions):
    if directory.exists():
        raise ValueError("Release directory already exists; versions are immutable")
    if not nacos_export.is_file() or not rabbit_definitions.is_file():
        raise ValueError("Export reviewed Nacos config and Rabbit definitions before freezing")
    json.loads(rabbit_definitions.read_text(encoding="utf-8"))
    refs = {service["image"] for service in stack.config()["services"].values()}
    images={};runtime={}
    for key in sorted(IMAGES):
        source=stack.values[key];info=stack.image_info(source)
        alias=stack.values['COMPOSE_PROJECT_NAME']+'/frozen-'+key.lower().replace('_','-')+':'+info['id'].split(':',1)[1]
        run([stack.docker,'image','tag',source,alias])
        images[alias]={**info,'source_reference':source};runtime[key]=alias
    source_refs={stack.values[key] for key in IMAGES}
    images.update({ref:stack.image_info(ref) for ref in sorted(refs-source_refs)})
    if any(v["os"] != "linux" for v in images.values()):
        raise ValueError("Linux images are required")
    if len({v["architecture"] for v in images.values()}) != 1:
        raise ValueError("Image platform architectures differ")
    directory.mkdir(parents=True, mode=0o700)
    (directory/'runtime-images.env').write_text('\n'.join(k+'='+v for k,v in runtime.items())+'\n',encoding='utf-8')
    shutil.copyfile(nacos_export,directory/'nacos-configs.zip')
    shutil.copyfile(rabbit_definitions,directory/'rabbit-definitions.json')
    for private in directory.iterdir():private.chmod(0o600)
    manifest = {"version": stack.values["APP_VERSION"], "created_utc": datetime.now(timezone.utc).isoformat(),
                "images": images, "runtime_images_sha256":sha(directory/'runtime-images.env'),
                "config_export_sha256":{n:sha(directory/n) for n in ('nacos-configs.zip','rabbit-definitions.json')},
                "deployment_sha256": {p.relative_to(ROOT).as_posix(): sha(p) for p in deployment_files()},
                "migration_sha256": {p.name: sha(p) for p in sorted((ROOT / "database/migration").glob("*.sql"))},
                "jar_sha256": {module: sha(ROOT / module / "target/app.jar") for module in ("mall-admin", "mall-auth", "mall-gateway", "mall-portal", "mall-search")},
                "git_commit": None, "note": "Local image IDs are verified; RepoDigests are recorded when available. No registry digest is invented."}
    try:
        manifest["git_commit"] = run(["git", "-C", ROOT, "rev-parse", "HEAD"]).decode().strip()
    except (RuntimeError, FileNotFoundError):
        pass
    (directory / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print("Release manifest recorded; no environment secrets included.")


def verify_release(stack, directory):
    manifest = json.loads((directory / "manifest.json").read_text(encoding="utf-8"))
    if manifest["version"] != stack.values["APP_VERSION"]:
        raise ValueError("APP_VERSION must match the chosen release")
    if sha(directory/'runtime-images.env')!=manifest['runtime_images_sha256']:
        raise ValueError('Frozen runtime image references changed')
    for name,digest in manifest['config_export_sha256'].items():
        if sha(directory/name)!=digest:raise ValueError('Frozen config export changed')
    stack.use_release_images(directory)
    for name, digest in manifest["deployment_sha256"].items():
        path = (ROOT / name).resolve()
        if ROOT not in path.parents or sha(path) != digest:
            raise ValueError("Deployment files differ from frozen release")
    for ref, expected in manifest["images"].items():
        actual = stack.image_info(ref)
        if any(actual[key] != expected[key] for key in ("id", "os", "architecture")):
            raise ValueError("Image ID/platform differs from frozen release")
    stack.values.update(read_env(directory/'runtime-images.env'))
    return manifest


def backup(stack, directory, nacos_export, rabbit_definitions):
    stack.assert_quiesced()
    if directory.exists():
        raise ValueError("Backup directory already exists")
    if not nacos_export.is_file() or not rabbit_definitions.is_file():
        raise ValueError("Provide the independently exported Nacos ZIP and Rabbit definitions JSON")
    json.loads(rabbit_definitions.read_text(encoding="utf-8"))
    directory.mkdir(parents=True, mode=0o700)
    dump = ['sh', '-c', 'export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"; exec mysqldump -uroot --single-transaction --quick --routines --events --triggers --hex-blob --set-gtid-purged=OFF --no-tablespaces "$MYSQL_DATABASE"']
    with (directory / "mysql.sql").open("wb") as stream:
        stack.dc("exec", "-T", "mysql", *dump, stdout=stream, timeout=300)
    counts = stack.counts(stack.values["MYSQL_DATABASE"])
    migration = stack.mysql("SELECT version,script,checksum,success FROM flyway_schema_history ORDER BY installed_rank;", stack.values["MYSQL_DATABASE"])
    (directory / "flyway.tsv").write_text(migration, encoding="utf-8")
    db_user=stack.values['MYSQL_USER']
    if not re.fullmatch(r'[A-Za-z0-9_]{1,32}',db_user):raise ValueError('Invalid application database user')
    grants=stack.mysql(f"SHOW GRANTS FOR '{db_user}'@'%';")
    (directory/'mysql-app-grants.txt').write_text(grants,encoding='utf-8')
    shutil.copyfile(nacos_export, directory / "nacos-configs.zip")
    shutil.copyfile(rabbit_definitions, directory / "rabbit-definitions.json")
    with (directory / "exports.tar").open("wb") as stream:
        run([stack.docker, "run", "--rm", "--network", "none", "--mount",
             "type=volume,source=" + stack.values["EXPORT_VOLUME_NAME"] + ",target=/data,readonly",
             stack.values["TOOLBOX_IMAGE"], "tar", "-C", "/data", "-cf", "-", "."], stdout=stream, timeout=300)
    for path in directory.iterdir():
        path.chmod(0o600)
    manifest = {"created_utc": datetime.now(timezone.utc).isoformat(), "database": stack.values["MYSQL_DATABASE"],
                "project": stack.values["COMPOSE_PROJECT_NAME"], "counts": counts,
                "sha256": {p.name: sha(p) for p in directory.iterdir() if p.is_file()},
                "semantics": {"redis_sessions": "not restored; login again", "rabbit_messages": "definitions only; review committed outbox and inbox before any replay", "es": "rebuild projection from restored MySQL", "exports": "quiesced DB + export archive"}}
    (directory / "backup.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    (directory / "backup.json").chmod(0o600)
    print("Quiesced backup captured. It is not marked valid until isolated restore checks pass.")


def checked_backup(directory):
    manifest = json.loads((directory / "backup.json").read_text(encoding="utf-8"))
    for name, digest in manifest["sha256"].items():
        if Path(name).name != name or sha(directory / name) != digest:
            raise ValueError("Backup archive checksum mismatch")
    return manifest


def safe_export_archive(path):
    files = {}
    with tarfile.open(path) as archive:
        for item in archive:
            parts = Path(item.name.replace("\\", "/")).parts
            if item.name.startswith("/") or ".." in parts or not (item.isfile() or item.isdir()):
                raise ValueError("Unsafe export archive member")
            if item.isfile():
                normalized = item.name.removeprefix("./")
                if normalized in files:
                    raise ValueError("Duplicate archive file")
                digest = hashlib.sha256()
                with archive.extractfile(item) as stream:
                    for block in iter(lambda: stream.read(1024 * 1024), b""):
                        digest.update(block)
                files[normalized] = (item.size, digest.hexdigest())
    return files


def restore(stack, directory):
    # Never changes the application's configured database or starts consumers on restored data.
    manifest = checked_backup(directory)
    database = "mall_restore_" + datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S") + "_" + secrets.token_hex(4)
    if stack.mysql(f"SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='{database}';").strip() != "0":
        raise ValueError("Restore target exists; refusing to overwrite")
    # The generated dump has no --databases/USE switching. Reject a dump that can select a target DB.
    with (directory / "mysql.sql").open("rb") as stream:
        for line in stream:
            if re.match(rb"(?i)^\s*(USE\s|CREATE\s+DATABASE\s)", line):
                raise ValueError("Dump may switch databases; refusing isolated restore")
    stack.mysql(f"CREATE DATABASE `{database}` CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;")
    command = ['sh', '-c', 'export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"; exec mysql -uroot "$1"', 'r15-restore', database]
    with (directory / "mysql.sql").open("rb") as stream:
        stack.dc("exec", "-T", "mysql", *command, stdin=stream, timeout=300)
    counts = stack.counts(database)
    if counts != manifest["counts"]:
        raise ValueError("Restored table counts differ; partial target retained for investigation")
    migration = stack.mysql("SELECT version,script,checksum,success FROM flyway_schema_history ORDER BY installed_rank;", database)
    if migration != (directory / "flyway.tsv").read_text(encoding="utf-8"):
        raise ValueError("Restored migration history differs")
    invariant_sql = """SELECT
      (SELECT COUNT(*) FROM pms_sku_stock WHERE stock<0 OR lock_stock<0 OR lock_stock>stock)
      +(SELECT COUNT(*) FROM oms_order WHERE total_amount-promotion_amount-coupon_amount-integration_amount+freight_amount<>pay_amount)
      +(SELECT COUNT(*) FROM ums_member_account WHERE integration_points<0 OR frozen_points<0 OR frozen_points>integration_points)
      +(SELECT COUNT(*) FROM ums_member_account m LEFT JOIN
          (SELECT member_id,SUM(points) points FROM oms_order_integration_hold WHERE state='HELD' GROUP BY member_id) h
          ON h.member_id=m.id WHERE m.frozen_points<>COALESCE(h.points,0))
      +(SELECT COUNT(*) FROM sms_member_coupon c LEFT JOIN oms_order o ON o.id=c.held_order_id
          WHERE c.state='HELD' AND (o.id IS NULL OR o.status<>0 OR o.member_id<>c.member_id))
      +(SELECT COUNT(*) FROM pms_sku_stock s LEFT JOIN
          (SELECT i.sku_id,SUM(i.quantity) quantity FROM oms_order_item i JOIN oms_order o ON o.id=i.order_id
           WHERE o.status=0 GROUP BY i.sku_id) h ON h.sku_id=s.id WHERE s.lock_stock<>COALESCE(h.quantity,0));"""
    invalid = stack.mysql(invariant_sql, database).strip()
    if invalid != "0":
        raise ValueError("Restored stock/order/benefit invariants failed; isolated target retained")
    archived = safe_export_archive(directory / "exports.tar")
    successful = stack.mysql("SELECT file_name,file_size,sha256 FROM export_job WHERE state='SUCCESS' AND expires_at>UTC_TIMESTAMP(3);", database)
    for line in successful.splitlines():
        name, size, digest = line.split("\t")
        if archived.get(name) != (int(size), digest):
            raise ValueError("An unexpired SUCCESS export does not match the archived file")
    volume = stack.values["COMPOSE_PROJECT_NAME"] + "_restore_exports_" + secrets.token_hex(6)
    run([stack.docker, "volume", "create", volume])
    with (directory / "exports.tar").open("rb") as stream:
        run([stack.docker, "run", "--rm", "-i", "--network", "none", "--mount", "type=volume,source=" + volume + ",target=/data",
             stack.values["TOOLBOX_IMAGE"], "tar", "-C", "/data", "-xf", "-"], stdin=stream, timeout=300)
    report = {"scope": "isolated DB and separate export-volume restore; no application cutover or message replay",
              "database": database, "export_volume": volume, "counts_match": True, "flyway_match": True,
              "stock_and_order_invariants": "PASS", "benefit_invariants": "PASS", "export_metadata_matches_archive": True,
              "application_acceptance": "PENDING"}
    (directory / (database + ".json")).write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


def preflight_schema(stack, manifest, allow_extra=False):
    database = stack.values["MYSQL_DATABASE"]
    count = stack.mysql("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='" + database + "' AND table_name='flyway_schema_history';").strip()
    if count == "0":
        return
    scripts = stack.mysql("SELECT script FROM flyway_schema_history WHERE success=1;", database).splitlines()
    extra = set(scripts) - set(manifest["migration_sha256"])
    if extra and not allow_extra:
        raise ValueError("Database has migrations absent from this release; an explicit rollback compatibility review is required")


def prepare_restored_config(stack, report_path, output, session_database):
    stack.assert_quiesced()
    if output.exists():raise ValueError('Restored environment already exists; refusing overwrite')
    report=json.loads(report_path.read_text(encoding='utf-8'))
    database=report.get('database','');volume=report.get('export_volume','')
    if not re.fullmatch(r'mall_restore_[0-9]{14}_[0-9a-f]{8}',database) or not volume.startswith(stack.values['COMPOSE_PROJECT_NAME']+'_restore_exports_'):
        raise ValueError('Only this project\'s isolated restore targets may be selected')
    if not all(report.get(k) is True for k in ('counts_match','flyway_match','export_metadata_matches_archive')) or report.get('stock_and_order_invariants')!='PASS':
        raise ValueError('Restore checks have not passed')
    current=int(stack.values.get('REDIS_AUTH_DATABASE','1'))
    if session_database not in set(range(16))-{2,current}:raise ValueError('Select a separate unused bounded Redis session database')
    redis_size=stack.dc('exec','-T','redis','sh','-c','export REDISCLI_AUTH="$REDIS_PASSWORD"; exec redis-cli -n "$1" DBSIZE','r15-redis',str(session_database)).decode().strip()
    if redis_size!='0':raise ValueError('Selected session database is not empty; no data was cleared')
    suffix=database.rsplit('_',1)[1]
    restore_vhost='/'+stack.values['COMPOSE_PROJECT_NAME']+'-restore-'+suffix
    vhosts=json.loads(stack.dc('exec','-T','rabbitmq','rabbitmqctl','list_vhosts','--formatter=json'))
    if any(v.get('name')==restore_vhost for v in vhosts):raise ValueError('Restored vhost already exists; no messages were cleared')
    rabbit_user=stack.values['RABBITMQ_USER']
    if not re.fullmatch(r'[A-Za-z][A-Za-z0-9_-]{0,40}',rabbit_user):raise ValueError('Invalid Rabbit application user')
    stack.dc('exec','-T','rabbitmq','rabbitmqctl','add_vhost',restore_vhost)
    stack.dc('exec','-T','rabbitmq','rabbitmqctl','set_permissions','-p',restore_vhost,rabbit_user,'.*','.*','.*')
    username=stack.values['MYSQL_USER']
    if not re.fullmatch(r'[A-Za-z0-9_]{1,32}',username):raise ValueError('Invalid application database user')
    stack.mysql(f"GRANT ALL PRIVILEGES ON `{database}`.* TO '{username}'@'%';")
    values=dict(stack.values);values.update(MYSQL_DATABASE=database,EXPORT_VOLUME_NAME=volume,REDIS_AUTH_DATABASE=str(session_database),
        RABBITMQ_VHOST=restore_vhost,ES_VOLUME_NAME=stack.values['COMPOSE_PROJECT_NAME']+'_restore_es_'+suffix)
    validate_env(values)
    output.parent.mkdir(parents=True,exist_ok=True)
    descriptor=os.open(output,os.O_CREAT|os.O_EXCL|os.O_WRONLY,0o600)
    with os.fdopen(descriptor,'w',encoding='utf-8',newline='\n') as stream:stream.write('\n'.join(k+'='+v for k,v in values.items())+'\n')
    print('Prepared separate restored-app configuration and DB grant. Original env unchanged; no app started. Log in again.')


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--env-file", type=Path, default=HERE / ".env.r15")
    sub = parser.add_subparsers(dest="action", required=True)
    for name in ("prepare", "validate", "pull", "infra", "up", "rollback", "status", "quiesce", "build", "freeze", "save-images", "load-images", "backup", "restore", "bootstrap-admin", "bootstrap-search", "recover-order-event", "prepare-restored-config"):
        command = sub.add_parser(name)
        if name in {"up", "rollback", "freeze", "save-images", "load-images"}: command.add_argument("--release", type=Path, required=True)
        if name in {"infra", "backup", "restore", "bootstrap-admin", "bootstrap-search", "recover-order-event"}: command.add_argument("--release",type=Path)
        if name == "rollback": command.add_argument("--compatibility", type=Path, required=True)
        if name == "bootstrap-search": command.add_argument("--target", required=True)
        if name == "recover-order-event":
            command.add_argument("--outbox-id",type=int,required=True)
            command.add_argument("--broker-loss-confirmed",action="store_true",required=True)
        if name == 'prepare-restored-config':
            command.add_argument('--restore-report',type=Path,required=True)
            command.add_argument('--output-env',type=Path,required=True)
            command.add_argument('--session-database',type=int,required=True)
        if name in {"backup", "restore"}: command.add_argument("--directory", type=Path, required=True)
        if name == "backup":
            command.add_argument("--nacos-export", type=Path, required=True)
            command.add_argument("--rabbit-definitions", type=Path, required=True)
        if name == "freeze":
            command.add_argument("--nacos-export",type=Path,required=True)
            command.add_argument("--rabbit-definitions",type=Path,required=True)
    args = parser.parse_args(argv)
    if args.action == "prepare": return prepare(args.env_file)
    stack = Stack(args.env_file)
    if args.action in {"infra", "backup", "restore", "bootstrap-admin", "bootstrap-search", "recover-order-event"} and args.release:
        verify_release(stack,args.release)
    if args.action == "validate": stack.dc("config", "--quiet"); print("Compose interpolation/schema valid; runtime not checked")
    elif args.action == "pull":
        for key in sorted(IMAGES): run([stack.docker,"pull",stack.values[key]],timeout=900)
        print("Versioned base/tool images pulled; freeze records actual IDs and available registry digests")
    elif args.action == "infra": stack.dc("up", "-d", "--no-build", "--pull", "never", "mysql", "redis", "rabbitmq", "nacos", "elasticsearch", timeout=900)
    elif args.action == "status": print(stack.dc("ps").decode())
    elif args.action == "quiesce": stack.dc("stop", *APPS, timeout=300); stack.assert_quiesced(); print("Application writers stopped; infrastructure retained")
    elif args.action == "build":
        for module in ("mall-admin", "mall-auth", "mall-gateway", "mall-portal", "mall-search"):
            if not (ROOT / module / "target/app.jar").is_file(): raise ValueError("Run Maven verify/package before image build")
        stack.dc("build", "admin", "auth", "gateway", "member", "search", "nginx", "elasticsearch", timeout=1800)
        print("Images built; freeze their IDs before deployment")
    elif args.action == "freeze": freeze(stack, args.release,args.nacos_export,args.rabbit_definitions)
    elif args.action == "up":
        if not stack.values.get("NACOS_PASSWORD"): raise ValueError("Initialize new Nacos account/namespace and fill NACOS_PASSWORD first")
        manifest=verify_release(stack, args.release)
        preflight_schema(stack,manifest)
        stack.dc("up", "-d", "--no-build", "--pull", "never", timeout=900)
        print("Startup requested; run health and functional acceptance separately")
    elif args.action == "rollback":
        stack.assert_quiesced()
        manifest=verify_release(stack,args.release)
        review=json.loads(args.compatibility.read_text(encoding="utf-8"))
        history=stack.mysql("SELECT version,script,checksum,success FROM flyway_schema_history ORDER BY installed_rank;",stack.values["MYSQL_DATABASE"])
        if review.get("target_version")!=manifest["version"] or review.get("database_compatibility_verified") is not True \
                or review.get("current_flyway_sha256")!=hashlib.sha256(history.encode()).hexdigest() \
                or not review.get("backup_reference") or not review.get("review_notes"):
            raise ValueError("Rollback compatibility review does not match current database history")
        preflight_schema(stack,manifest,allow_extra=True)
        stack.dc("up","-d","--no-build","--pull","never",timeout=900)
        print("Reviewed application rollback requested; no database DDL was reversed")
    elif args.action == "save-images":
        manifest=verify_release(stack,args.release)
        if (args.release/"images.tar").exists(): raise ValueError("Image archive already exists; refusing overwrite")
        run([stack.docker,"image","save","--output",args.release/"images.tar",*manifest["images"].keys()],timeout=900)
        (args.release/"images.sha256").write_text(sha(args.release/"images.tar"),encoding="ascii")
    elif args.action == "load-images":
        if sha(args.release/"images.tar")!=(args.release/"images.sha256").read_text(encoding="ascii").strip(): raise ValueError("Image archive checksum mismatch")
        run([stack.docker,"image","load","--input",args.release/"images.tar"],timeout=900)
        verify_release(stack,args.release); print("Imported image IDs match release")
    elif args.action == "backup": backup(stack,args.directory,args.nacos_export,args.rabbit_definitions)
    elif args.action == "restore": restore(stack,args.directory)
    elif args.action == 'prepare-restored-config':prepare_restored_config(stack,args.restore_report,args.output_env,args.session_database)
    elif args.action == "bootstrap-admin":
        stack.assert_quiesced()
        child=dict(os.environ)
        child["MALL_BOOTSTRAP_USERNAME"]=input("New learning admin username: ").strip()
        child["MALL_BOOTSTRAP_PASSWORD"]=getpass.getpass("New learning admin password: ")
        stack.dc("run","--rm","--no-deps","-e","MALL_BOOTSTRAP_USERNAME","-e","MALL_BOOTSTRAP_PASSWORD","admin",
                 "--mall.bootstrap.enabled=true","--mall.export.enabled=false","--spring.main.web-application-type=none",
                 "--spring.profiles.active=docker,bootstrap", "--spring.config.import=",
                 "--spring.cloud.nacos.config.enabled=false",
                 "--spring.cloud.nacos.discovery.enabled=false",env=child,timeout=120)
        print("Bootstrap command finished; existing-account refusal is preserved")
    elif args.action == "bootstrap-search":
        stack.assert_quiesced()
        if not re.fullmatch(r"mall-products-v[0-9]{8,20}",args.target):raise ValueError("Use a new valid physical index name")
        stack.dc("run","--rm","--no-deps","search","--spring.main.web-application-type=none",
                 "--mall.search.enabled=false","--mall.search.rebuild-target="+args.target,timeout=900)
        print("Search rebuild command finished; review alias/count/sample evidence before starting workers")
    elif args.action == "recover-order-event":
        stack.assert_quiesced()
        if not args.broker_loss_confirmed or args.outbox_id<=0:raise ValueError("Explicit reviewed broker-loss replay required")
        stack.dc("run","--rm","--no-deps","-e","LOADER_MAIN=com.yuan.mallmaintenance.OrderRecoveryApplication","cart",
                 "--spring.main.web-application-type=none","--spring.datasource.hikari.read-only=false",
                 "--outbox.id="+str(args.outbox_id),"--broker-loss-confirmed=true",timeout=120)
        print("Exactly one eligible SENT order event reset for replay; original event identity preserved")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, RuntimeError, KeyError, OSError, subprocess.TimeoutExpired) as failure:
        print("R15 operation stopped: " + str(failure), file=sys.stderr)
        sys.exit(1)
