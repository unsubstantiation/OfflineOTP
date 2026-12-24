#!/usr/bin/env python3
"""Small deterministic framing/dispatch corpus, no crypto dependency or real credentials."""
import json
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GOLDEN = ROOT / 'corpus/golden'
MAX = 16 * 1024 * 1024
salt = bytes(range(16))

def vault(memory=32, iterations=1, lanes=1):
    return b'OTPVLT\r\n' + bytes([1, 1, 1, 0]) + struct.pack('>iii', memory, iterations, lanes) + salt

def backup(memory=32, iterations=1, lanes=1):
    return b'OOTP\x01' + struct.pack('>iiB', memory, iterations, lanes) + salt

headers = []
def row(name, family, prefix, size, error=None, **expected):
    headers.append(dict(name=name, family=family, prefixHex=prefix.hex(), totalBytes=size, error=error, **expected))

def good(name, family, prefix, size, argon=True, memory=32, iterations=1, lanes=1):
    row(name, family, prefix, size, kdf='ARGON2ID' if argon else 'PBKDF2_SHA1', memory=memory,
        iterations=iterations, lanes=lanes, saltHex=(salt if family == 'vault' or argon else salt[:12]).hex(),
        offset=40 if family == 'vault' else 30 if argon else 16, keyBytes=32)

good('vault-argon', 'vault', vault(), 70)
good('backup-argon', 'backup', backup(), 60)
good('backup-pbkdf2', 'backup', struct.pack('>i', 1) + salt[:12], 46, False, 0, 1, 0)
for family, base, minimum in [('vault', vault(), 69), ('backup', backup(), 58)]:
    for size in [0, minimum - 1, MAX + 1]: row(f'{family}-size-{size}', family, base, size, 'SIZE')
    row(f'{family}-prefix-truncated', family, base[:15], minimum, 'SIZE')
    version = bytearray(base); version[8 if family == 'vault' else 4] = 2
    row(f'{family}-version', family, version, minimum, 'VERSION')
    for memory, rounds, lanes in [(0,1,1),(7,1,1),(262145,1,1),(32,0,1),(32,65,1),(32,1,0),(256,1,17),(262144,5,1),(-1,1,1),(32,-1,1),(2147483647,2147483647,16)]:
        row(f'{family}-bounds-{memory}-{rounds}-{lanes}', family,
            vault(memory=memory, iterations=rounds, lanes=lanes) if family == 'vault' else backup(memory, rounds, lanes), minimum, 'PARAMETERS')
    for memory, rounds, lanes in [(8,1,1),(128,64,16),(262144,4,1)]:
        good(f'{family}-edge-{memory}-{rounds}-{lanes}', family,
             vault(memory=memory, iterations=rounds, lanes=lanes) if family == 'vault' else backup(memory,rounds,lanes), minimum,
             memory=memory, iterations=rounds, lanes=lanes)
for index in [9,11]:
    value=bytearray(vault()); value[index]=1 if index==11 else 2
    row(f'vault-reserved-{index}', 'vault', value, 70, 'VERSION')
for kdf in [0,2]:
    value=bytearray(vault()); value[10]=kdf
    row(f'vault-unknown-kdf-{kdf}', 'vault', value, 70, 'PARAMETERS')
for iterations in [0,-1,1000001,20000000,2147483647]:
    row(f'backup-pbkdf2-{iterations}', 'backup', struct.pack('>i',iterations)+salt[:12],44,'PARAMETERS')
good('backup-pbkdf2-ceiling','backup',struct.pack('>i',1000000)+salt[:12],44,False,0,1000000,0)
routes=[]
def route(name, prefix, size, fmt, expected=None):
    routes.append(dict(name=name,prefixHex=prefix.hex(),totalBytes=size,format=fmt,route=expected))
# The framing carries the KDF, not the author: Argon2id can only be this app's own export, PBKDF2 only an
# andOTP 0.6.3+ backup. There is no encoding to choose beyond `andotp`, and unencrypted and pre-0.6.3
# files have no route at all.
for family,prefix,size,auto in [('vault',vault(),70,'VAULT_COPY'),('argon',backup(),60,'PORTABLE'),('pbkdf2',struct.pack('>i',1)+salt[:12],46,'ANDOTP_PBKDF2'),('sshboss',b'sshboss-26-11-20-00',70,'SSHBOSS'),('plain',b'[]',2,None)]:
    route(f'{family}-auto',prefix,size,'auto',expected=auto)
    for fmt,want in [('vault-copy','VAULT_COPY' if family=='vault' else 'PORTABLE' if family=='argon' else None),('offlineotp',None),('andotp','ANDOTP_PBKDF2' if family=='pbkdf2' else None),('bad',None)]:
        route(f'{family}-{fmt}',prefix,size,fmt,want)
# Headerless bytes carry no magic, so they are not a backup of any kind and auto refuses them too.
route('headerless-auto',b'nonce-is-not-a-magic',70,'auto')
route('headerless-andotp',b'nonce-is-not-a-magic',70,'andotp')
for size in [0,MAX+1]: route('size-'+str(size),b'[]',size,'andotp')
text=json.dumps(dict(description='Synthetic protocol metadata only; no derivation is performed at upper bounds.',headers=headers,routes=routes),indent=2)+'\n'
path=GOLDEN/'portable-vault-protocol.json'
if '--check' in sys.argv:
    if not path.exists() or path.read_text()!=text: raise SystemExit('Protocol corpus is stale; regenerate it')
else: path.write_text(text)
