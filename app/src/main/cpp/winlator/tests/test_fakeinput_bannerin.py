#!/usr/bin/env python3
"""Host checks for the BANNERIN controller transport and the evdev layer that uses it.

1. The BANNERIN crate's own unit and multi-process scenario tests (cargo test).
2. libfakeinput.so built on the host against the host build of libbannerin_guest.a, with the same
   flags the Android build uses: it must link with no undefined symbols, export only the libc entry
   points it interposes, and export nothing of the BANNERIN library.
"""
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile

EXPECTED_EXPORTS = {
    'access', 'close', 'faccessat', 'fstat', 'inotify_add_watch', 'ioctl', 'open', 'openat',
    'poll', 'ppoll', 'read', 'scandir', 'select', 'stat', 'write', 'writev',
}


def run(cpp_root):
    cpp_root = pathlib.Path(cpp_root)
    bannerin = cpp_root / 'bannerin'
    subprocess.run(['cargo', 'test', '--locked', '--workspace', '--no-fail-fast', '--', '--test-threads=1'],
                   cwd=bannerin, check=True)
    subprocess.run(['cargo', 'build', '--locked', '--release', '-p', 'bannerin-guest'], cwd=bannerin, check=True)

    cxx = shutil.which('clang++') or shutil.which('g++')
    ar = shutil.which('llvm-ar') or shutil.which('ar')
    nm = shutil.which('llvm-nm') or shutil.which('nm')
    with tempfile.TemporaryDirectory(prefix='fakeinput-bannerin-') as directory:
        temp = pathlib.Path(directory)
        archive = temp / 'libbannerin_guest.a'
        shutil.copy(bannerin / 'target' / 'release' / 'libbannerin_guest.a', archive)
        subprocess.run(['cmake', f'-DAR={ar}', f'-DARCHIVE={archive}', '-P',
                        str(bannerin / 'strip_builtins.cmake')], check=True)
        lib = temp / 'libfakeinput.so'
        subprocess.run([cxx, '-std=c++17', '-O2', '-Wall', '-Wextra', '-shared', '-fPIC',
                        '-fvisibility=hidden', '-pthread', str(cpp_root / 'winlator' / 'fakeinput.cpp'),
                        str(archive), '-ldl', '-Wl,--no-undefined',
                        '-Wl,--exclude-libs,libbannerin_guest.a', '-o', str(lib)], check=True)
        out = subprocess.run([nm, '-D', '--defined-only', str(lib)], check=True,
                             capture_output=True, text=True).stdout
        exports = {line.split()[-1] for line in out.splitlines() if line.strip()}
        exports = {e for e in exports if not e.startswith('_')}
        unexpected = exports - EXPECTED_EXPORTS
        missing = EXPECTED_EXPORTS - exports
        if unexpected or missing:
            print(f'unexpected exports: {sorted(unexpected)}; missing: {sorted(missing)}', file=sys.stderr)
            return 1
    print('BANNERIN host checks passed')
    return 0


if __name__ == '__main__':
    sys.exit(run(pathlib.Path(__file__).resolve().parents[2]))
