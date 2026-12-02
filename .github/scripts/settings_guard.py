"""Signal Keyboard: make sure an update can't silently lose the user's settings.

Compares the settings keys in the code at the last published release (tag build-<n>) with HEAD.
If a key disappeared (renamed or removed), the value the user saved under it would be ignored after
updating, i.e. their setting would fall back to the default. The release build fails until the
key is restored or listed in .github/settings-guard-allow.txt (one key per line, with a reason).

Also prints any code added since the last release that writes settings at startup-like places,
as a reminder to check it doesn't overwrite what the user chose.
"""
import re, subprocess, sys
from pathlib import Path

KEY_RE = re.compile(r'(?:string|boolean|int|float|long|double|stringSet)PreferencesKey\(\s*"([^"]+)"'
                    r'|\bPREF_[A-Z0-9_]+\s*=\s*"([^"]+)"')


def run(*args):
    return subprocess.run(args, capture_output=True, text=True)


def keys_at(rev):
    r = run("git", "grep", "-h", "-E", r'PreferencesKey\(|PREF_[A-Z0-9_]+ *= *"', rev, "--", "*.kt", "*.java")
    found = set()
    for line in r.stdout.splitlines():
        for m in KEY_RE.finditer(line):
            found.add(m.group(1) or m.group(2))
    return found


tags = [t for t in run("git", "tag", "-l", "build-*", "--sort=-v:refname").stdout.split() if t]
head = run("git", "rev-parse", "HEAD").stdout.strip()
prev = next((t for t in tags if run("git", "rev-parse", f"{t}^{{commit}}").stdout.strip() != head), None)
if not prev:
    print("No earlier release to compare with; skipping.")
    sys.exit(0)

before, now = keys_at(prev), keys_at("HEAD")
allow_file = Path(".github/settings-guard-allow.txt")
allowed = set()
if allow_file.exists():
    allowed = {l.split("#")[0].strip() for l in allow_file.read_text(encoding="utf-8").splitlines()} - {""}

lost = sorted(before - now - allowed)
print(f"Settings keys: {len(before)} at {prev}, {len(now)} now.")

writes = run("git", "diff", f"{prev}..HEAD", "--unified=0", "--", "*.kt", "*.java").stdout
added_writes = [l[1:].strip() for l in writes.splitlines()
                if l.startswith("+") and not l.startswith("+++") and re.search(r"setSetting(Blocking)?\(", l)]
if added_writes:
    print("\nNew code that writes settings since the last release (check it never overwrites a user choice):")
    for l in added_writes:
        print("  " + l)

if lost:
    print("\nERROR: these settings keys existed in the last release but are gone now. Users' saved values "
          "for them would be lost after updating:")
    for k in lost:
        print("  " + k)
    print("Restore the keys, or add them to .github/settings-guard-allow.txt with a reason.")
    sys.exit(1)
print("OK: no settings keys removed.")
