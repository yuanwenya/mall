"""Read-only Linux host checks. Never installs packages or changes sysctl/firewalls."""
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import sys


def main():
    if platform.system() != "Linux":
        raise SystemExit("Run this preflight on the intended Linux host; it is not a Windows deployment result")
    if sys.version_info < (3, 10):
        raise SystemExit("Python 3.10+ is required")
    for tool in ("docker", "python3"):
        if shutil.which(tool) is None:
            raise SystemExit("Install the missing host prerequisite: " + tool)
    count=int(Path('/proc/sys/vm/max_map_count').read_text())
    if count < 1048576:
        raise SystemExit("Review Elasticsearch host settings and set vm.max_map_count to at least 1048576; no setting changed")
    docker=subprocess.run(['docker','info','--format','{{json .}}'],capture_output=True,check=True,timeout=15)
    info=json.loads(docker.stdout)
    if info.get('OSType')!='linux':raise SystemExit('Linux container engine required')
    if int(info.get('MemTotal',0)) < 12*1024**3:
        raise SystemExit('This full learning topology budgets at least 12GiB engine RAM; review sizing explicitly')
    if shutil.disk_usage(Path.cwd()).free < 15*1024**3:
        raise SystemExit('At least 15GiB free disk is required for this learning release and diagnostic/backup headroom')
    subprocess.run(['docker','compose','version'],check=True,timeout=15)
    print(json.dumps({'scope':'Linux host prerequisites only; no application started',
                      'engine_os':info['OSType'],'architecture':info.get('Architecture'),
                      'engine_memory_bytes':info.get('MemTotal'),'vm_max_map_count':count},indent=2))


if __name__=='__main__':main()
