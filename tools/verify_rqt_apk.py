#!/usr/bin/env python3
"""Verify APK metadata, public payload, native alignment and optional release certificate."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
TEMPLATES = (
    'builtin.minecraft_live', 'builtin.asuka_sync', 'builtin.lord_of_mysteries',
    'builtin.doraemon_scroll', 'builtin.vertical', 'builtin.hong_dang',
)
PRIVATE_FILES = {'names.dat', 'vietphrase.dat', 'chinesephienamwords.txt', 'rule.txt'}


def sdk_tool(sdk, name):
    candidates = list((sdk / 'build-tools').glob('*/' + name))
    if not candidates:
        raise ValueError('Android build tool unavailable: ' + name)
    return max(candidates, key=lambda p: tuple(map(int, re.findall(r'\d+', p.parent.name))))


def verify(apk, version, code, sdk, certificate=None):
    badging = subprocess.check_output([str(sdk_tool(sdk, 'aapt')), 'dump', 'badging', str(apk)], text=True)
    package = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging)
    if not package or package.groups() != ('io.legado.app.rqt.Archive', str(code), version):
        raise ValueError('Unexpected APK package or version')
    if "sdkVersion:'21'" not in badging or "targetSdkVersion:'36'" not in badging or 'application-debuggable' in badging:
        raise ValueError('Unexpected SDK or debuggable release')
    with zipfile.ZipFile(apk) as archive:
        if archive.testzip() is not None:
            raise ValueError('APK ZIP integrity failed')
        names = archive.namelist()
        if any(Path(name).name.lower() in PRIVATE_FILES or name.lower().endswith(('.jks', '.keystore')) for name in names):
            raise ValueError('Private data in release APK')
        abis = sorted({name.split('/')[1] for name in names if name.startswith('lib/') and name.endswith('.so')})
        if abis != ['arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64']:
            raise ValueError('Release must preserve all four ABIs')
        for template in TEMPLATES:
            name = 'epub/templates/' + template + '.json'
            if archive.read('assets/' + name) != (ROOT / 'app/src/main/assets' / name).read_bytes():
                raise ValueError('Built-in EPUB template missing or changed: ' + template)
    subprocess.run([sys.executable, str(ROOT / 'tools/check_apk_16kb.py'), str(apk)], check=True)
    subprocess.run([str(sdk_tool(sdk, 'zipalign')), '-c', '-P', '16', '4', str(apk)], check=True, capture_output=True)
    observed_certificate = None
    if certificate:
        result = subprocess.check_output([str(sdk_tool(sdk, 'apksigner')), 'verify', '--print-certs', str(apk)], text=True)
        match = re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)', result)
        if not match or match.group(1) != certificate.lower():
            raise ValueError('Release signing certificate differs from the previous release')
        observed_certificate = match.group(1)
    digest = hashlib.sha256()
    with apk.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
    return {
        'package': package.group(1), 'versionName': version, 'versionCode': code,
        'minSdk': 21, 'targetSdk': 36, 'debuggable': False, 'abis': abis,
        'templates': list(TEMPLATES), 'size': apk.stat().st_size,
        'sha256': digest.hexdigest(),
        'certificateSha256': observed_certificate,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk', type=Path)
    parser.add_argument('--version', required=True)
    parser.add_argument('--code', type=int, required=True)
    parser.add_argument('--sdk', type=Path, default=Path(os.environ.get('ANDROID_HOME', '.')))
    parser.add_argument('--certificate')
    parser.add_argument('--report', type=Path, required=True)
    args = parser.parse_args()
    report = verify(args.apk, args.version, args.code, args.sdk, args.certificate)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, indent=2) + '\n')
    print('Verified release APK:', args.version, args.code)


if __name__ == '__main__':
    main()
