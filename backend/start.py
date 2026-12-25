"""Prepare the mounted ratings volume, then run the service without root privileges."""
import os
from pathlib import Path
import pwd
import sys

storage = Path(os.environ.get('SHORTS_RATINGS_DIR', '/data'))
storage.mkdir(parents=True, exist_ok=True)
if os.geteuid() == 0:
    user = pwd.getpwnam('nobody')
    os.chown(storage, user.pw_uid, user.pw_gid)
    os.setgroups([])
    os.setgid(user.pw_gid)
    os.setuid(user.pw_uid)
os.execv(sys.executable, [sys.executable, str(Path(__file__).with_name('server.py'))])
