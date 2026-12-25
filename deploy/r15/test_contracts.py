"""Offline deployment/backup contracts; Docker is always mocked here."""
import contextlib
import io
import json
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch
import ops
import yaml


class Contracts(unittest.TestCase):
    def setUp(self):
        root=ops.ROOT/'mall-admin/target/verification/r15-tests'
        root.mkdir(parents=True,exist_ok=True)
        self.temp=tempfile.TemporaryDirectory(dir=root)
        self.directory=Path(self.temp.name)
        self.env=self.directory/'fixture.env'
        with contextlib.redirect_stdout(io.StringIO()):ops.prepare(self.env)
        self.values=ops.read_env(self.env)
    def tearDown(self): self.temp.cleanup()
    def test_prepare_never_overwrites_existing_secrets(self):
        before=self.env.read_bytes()
        with self.assertRaises(ValueError):ops.prepare(self.env)
        self.assertEqual(before,self.env.read_bytes())
    def test_prepare_generates_distinct_keys_and_no_old_project(self):
        self.assertTrue(self.values['COMPOSE_PROJECT_NAME'].startswith('mall-r15-'))
        self.assertNotEqual(self.values['MYSQL_PASSWORD'],self.values['REDIS_PASSWORD'])
        ops.validate_env(self.values)
    def test_public_base_images_are_all_digest_pinned(self):
        lock=json.loads((ops.HERE/'images.public-lock.json').read_text())
        for key in ops.IMAGES:
            self.assertEqual('VERIFIED_METADATA',lock['images'][key]['status'])
            self.assertIn('@sha256:',self.values[key])
    def test_rejects_old_project_and_database(self):
        for key,value in [('COMPOSE_PROJECT_NAME','mall-rebuild'),('MYSQL_DATABASE','mall')]:
            bad=dict(self.values);bad[key]=value
            with self.assertRaises(ValueError):ops.validate_env(bad)
    def test_rejects_volume_outside_project(self):
        bad=dict(self.values);bad['EXPORT_VOLUME_NAME']='old_project_data'
        with self.assertRaises(ValueError):ops.validate_env(bad)
    def test_rejects_proxy_and_subnet_mismatch(self):
        bad=dict(self.values);bad['R15_PROXY_IP']='172.31.240.11'
        with self.assertRaises(ValueError):ops.validate_env(bad)
    def test_no_default_business_ports_and_only_loopback_web(self):
        doc=yaml.safe_load((ops.HERE/'compose.yml').read_text(encoding='utf-8'))
        for name,service in doc['services'].items():
            if name!='nginx':self.assertNotIn('ports',service)
        self.assertTrue(doc['services']['nginx']['ports'][0].startswith('127.0.0.1:'))
        self.assertTrue(doc['networks']['backend']['internal'])
        self.assertTrue(doc['networks']['telemetry']['internal'])
        self.assertTrue(all('container_name' not in s for s in doc['services'].values()))
    def test_portal_entrypoints_and_sandbox_profile_are_explicit(self):
        services=yaml.safe_load((ops.HERE/'compose.yml').read_text(encoding='utf-8'))['services']
        self.assertEqual(services['member']['image'],services['cart']['image'])
        self.assertTrue(services['member']['environment']['LOADER_MAIN'].endswith('MemberApiApplication'))
        self.assertTrue(services['cart']['environment']['LOADER_MAIN'].endswith('CartWriteApiApplication'))
        self.assertIn('sandbox',services['cart']['environment']['SPRING_PROFILES_ACTIVE'].split(','))
    def test_secret_files_are_excluded_from_context_and_version_control(self):
        ignore=(ops.ROOT/'.dockerignore').read_text()
        gitignore=(ops.ROOT/'.gitignore').read_text()
        self.assertIn('**/.env.*',ignore)
        self.assertIn('!**/target/app.jar',ignore)
        self.assertIn('/deploy/r15/.env.r15',gitignore)
    def test_quiesce_guard_detects_any_writer(self):
        stack=ops.Stack(self.env)
        with patch.object(stack,'dc',return_value=b'mysql\ncart\n'):
            with self.assertRaises(ValueError):stack.assert_quiesced()
        with patch.object(stack,'dc',return_value=b'mysql\nredis\n'):stack.assert_quiesced()
    def test_host_environment_cannot_override_selected_env_file(self):
        stack=ops.Stack(self.env)
        with patch.dict(ops.os.environ,{'MYSQL_PASSWORD':'host-value','MALL_BOOTSTRAP_PASSWORD':'child-only'}),patch.object(ops,'run',return_value=b'') as execute:
            stack.dc('config','--quiet')
            self.assertNotIn('MYSQL_PASSWORD',execute.call_args.kwargs['env'])
            self.assertEqual('child-only',execute.call_args.kwargs['env']['MALL_BOOTSTRAP_PASSWORD'])
    def archive(self,name,kind=tarfile.REGTYPE):
        path=self.directory/'exports.tar'
        with tarfile.open(path,'w') as archive:
            item=tarfile.TarInfo(name);item.type=kind
            if kind==tarfile.REGTYPE:item.size=3;archive.addfile(item,io.BytesIO(b'csv'))
            else:item.linkname='/etc/passwd';archive.addfile(item)
        return path
    def test_archive_rejects_path_traversal(self):
        with self.assertRaises(ValueError):ops.safe_export_archive(self.archive('../escape'))
    def test_archive_rejects_symlink(self):
        with self.assertRaises(ValueError):ops.safe_export_archive(self.archive('link',tarfile.SYMTYPE))
    def test_archive_verifies_streamed_file_hash(self):
        path=self.archive('./result.csv')
        files=ops.safe_export_archive(path)
        self.assertEqual(files['result.csv'][0],3)
        self.assertEqual(files['result.csv'][1],__import__('hashlib').sha256(b'csv').hexdigest())
    def test_backup_manifest_detects_tampering(self):
        p=self.directory/'mysql.sql';p.write_text('safe')
        (self.directory/'backup.json').write_text(json.dumps({'sha256':{'mysql.sql':ops.sha(p)}}))
        p.write_text('changed')
        with self.assertRaises(ValueError):ops.checked_backup(self.directory)
    def test_migration_guard_blocks_old_release(self):
        stack=ops.Stack(self.env)
        with patch.object(stack,'mysql',side_effect=['1\n','V001.sql\nV002.sql\n']):
            with self.assertRaises(ValueError):ops.preflight_schema(stack,{'migration_sha256':{'V001.sql':'x'}})
    def test_migration_guard_accepts_fresh_database(self):
        stack=ops.Stack(self.env)
        with patch.object(stack,'mysql',return_value='0\n'):ops.preflight_schema(stack,{'migration_sha256':{}})
    def test_release_uses_saved_alias_tags_instead_of_assuming_repo_digests_survive_load(self):
        stack=ops.Stack(self.env)
        nacos=self.directory/'nacos.zip';nacos.write_bytes(b'fixture')
        rabbit=self.directory/'rabbit.json';rabbit.write_text('{}')
        release=self.directory/'release'
        info={'id':'sha256:'+'1'*64,'digests':[],'os':'linux','architecture':'amd64'}
        with patch.object(stack,'config',return_value={'services':{'admin':{'image':'mall-rebuild/admin:test'}}}),patch.object(stack,'image_info',return_value=info),patch.object(ops,'run',return_value=b''),contextlib.redirect_stdout(io.StringIO()):
            ops.freeze(stack,release,nacos,rabbit)
            manifest=ops.verify_release(stack,release)
        self.assertIn(release.resolve()/'runtime-images.env',stack.compose)
        self.assertNotIn('@sha256:',(release/'runtime-images.env').read_text())
        self.assertTrue(any('/frozen-' in ref for ref in manifest['images']))
    def test_isolated_restore_never_targets_current_database(self):
        (self.directory/'mysql.sql').write_text('CREATE TABLE example(id INT);\n',encoding='utf-8')
        (self.directory/'flyway.tsv').write_text('001\tV001.sql\t123\t1\n',encoding='utf-8')
        self.archive('./unused.csv')
        counts={name:1 for name in ops.MIGRATION_TABLES}
        manifest={'counts':counts,'sha256':{p.name:ops.sha(p) for p in self.directory.iterdir() if p.name!='fixture.env'}}
        (self.directory/'backup.json').write_text(json.dumps(manifest),encoding='utf-8')
        stack=ops.Stack(self.env);calls=[]
        def mysql(sql,database=None):
            calls.append((sql,database))
            if 'information_schema.schemata' in sql:return '0\n'
            if 'SELECT version' in sql:return '001\tV001.sql\t123\t1\n'
            if 'SELECT file_name' in sql:return ''
            return '0\n'
        with patch.object(stack,'mysql',side_effect=mysql),patch.object(stack,'counts',return_value=counts),patch.object(stack,'dc',return_value=b'') as dc,patch.object(ops,'run',return_value=b''),contextlib.redirect_stdout(io.StringIO()):
            ops.restore(stack,self.directory)
        creates=[sql for sql,db in calls if sql.startswith('CREATE DATABASE')]
        self.assertEqual(len(creates),1)
        self.assertIn('mall_restore_',creates[0])
        self.assertNotIn('`'+self.values['MYSQL_DATABASE']+'`',creates[0])
        self.assertTrue(dc.call_args.args[-1].startswith('mall_restore_'))
    def test_restored_environment_requires_unused_session_db_and_preserves_original(self):
        stack=ops.Stack(self.env);before=self.env.read_bytes()
        report=self.directory/'restored.json'
        report.write_text(json.dumps({'database':'mall_restore_20261213000000_aabbccdd',
          'export_volume':self.values['COMPOSE_PROJECT_NAME']+'_restore_exports_aabbccddeeff',
          'counts_match':True,'flyway_match':True,'export_metadata_matches_archive':True,'stock_and_order_invariants':'PASS'}))
        output=self.directory/'restored.env'
        def dc(*args,**kwargs):return b'[]' if 'list_vhosts' in args else b'0\n'
        with patch.object(stack,'assert_quiesced'),patch.object(stack,'dc',side_effect=dc),patch.object(stack,'mysql') as mysql,contextlib.redirect_stdout(io.StringIO()):
            ops.prepare_restored_config(stack,report,output,3)
        self.assertEqual(self.env.read_bytes(),before)
        self.assertEqual(ops.read_env(output)['REDIS_AUTH_DATABASE'],'3')
        self.assertIn('-restore-',ops.read_env(output)['RABBITMQ_VHOST'])
        self.assertIn('_restore_es_',ops.read_env(output)['ES_VOLUME_NAME'])
        self.assertIn('GRANT ALL PRIVILEGES ON `mall_restore_',mysql.call_args.args[0])
    def test_metrics_code_is_identical_across_modules_except_package(self):
        bodies=[]
        for module,package in [('mall-admin','com/yuan/malladmin'),('mall-portal','com/yuan/mallportal'),('mall-search','com/yuan/mallsearch')]:
            p=ops.ROOT/module/'src/main/java'/package/'deployment/DeploymentMetricsConfiguration.java'
            bodies.append(p.read_text(encoding='utf-8').split('\n',1)[1])
        self.assertEqual(bodies[0],bodies[1]);self.assertEqual(bodies[1],bodies[2])
    def test_dashboard_and_prometheus_targets_match_actual_processes(self):
        dashboard=json.loads((ops.HERE/'monitoring/mall.json').read_text())
        self.assertEqual(len(dashboard['panels']),16)
        prometheus=yaml.safe_load((ops.HERE/'monitoring/prometheus.yml').read_text())
        targets=prometheus['scrape_configs'][0]['static_configs'][0]['targets']
        self.assertEqual(set(targets),{n+':8081' for n in ('admin','member','cart','auth','search','gateway')})
    def test_no_destructive_volume_or_current_db_cleanup_commands(self):
        import inspect
        source=inspect.getsource(ops.main)
        self.assertNotIn('"down"',source)
        self.assertNotIn('"prune"',source)
        self.assertNotIn('DROP DATABASE',source)


if __name__=='__main__':unittest.main(verbosity=2)
