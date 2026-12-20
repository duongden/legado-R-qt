#!/usr/bin/env python3
"""Stage an unsigned GitHub-built APK. Signing material stays on the maintainer's machine."""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import xml.etree.ElementTree as ET
from verify_rqt_apk import verify

ROOT = Path(__file__).resolve().parents[1]


def main():
    gradle = (ROOT / 'app/build.gradle').read_text()
    version = re.search(r'\? project.property\("VERSION_NAME"\).toString\(\)\s*:\s*"([^"]+)"', gradle).group(1)
    code = int(re.search(r'\? project.property\("VERSION_CODE"\).toString\(\).toInteger\(\)\s*:\s*(\d+)', gradle).group(1))
    if not re.fullmatch(r'3\.\d{2}\.\d{4}\.\d+', version):
        raise ValueError('Unexpected release version')
    suites = [ET.parse(path).getroot() for path in (ROOT / 'app/build/test-results/testAppReleaseUnitTest').glob('TEST-*.xml')]
    totals = {key: sum(int(suite.get(key, 0)) for suite in suites) for key in ('tests', 'failures', 'errors', 'skipped')}
    if totals['tests'] < 61 or any(totals[key] for key in ('failures', 'errors', 'skipped')):
        raise ValueError('Release regression tests did not pass completely: ' + json.dumps(totals))
    apks = list((ROOT / 'app/build/outputs/apk/app/release').glob('*.apk'))
    if len(apks) != 1:
        raise ValueError('Expected exactly one release APK')
    target = ROOT / 'release/ci'
    target.mkdir(parents=True, exist_ok=True)
    apk = target / f'legado-R-qt_app_{version}_{code}-unsigned.apk'
    shutil.copy2(apks[0], apk)
    report = verify(apk, version, code, Path(os.environ['ANDROID_HOME']))
    report['sourceCommit'] = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    report['sourceTree'] = subprocess.check_output(['git', 'rev-parse', 'HEAD^{tree}'], cwd=ROOT, text=True).strip()
    report['tests'] = totals
    report['signed'] = False
    (target / 'build-verification.json').write_text(json.dumps(report, indent=2) + '\n')
    shutil.copy2(ROOT / f'docs/releases/{version}.md', target / f'CHANGELOG-{version}.md')
    print('Staged unsigned release APK:', version, code)


if __name__ == '__main__':
    main()
