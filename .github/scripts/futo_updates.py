"""Signal Keyboard: check FUTO's upstream repo for changes we haven't pulled in yet.

Run by .github/workflows/futo-updates.yml. Writes the issue body to the file given as argv[1] and
prints key=value lines for GITHUB_OUTPUT:
  new_commits=<n>  important=<n>  upstream_sha=<sha>  conflicts=<yes|no>
Expects remote "upstream" fetched (master + tags).
"""
import re, subprocess, sys

UPSTREAM_WEB = "https://github.com/futo-org/android-keyboard"


def git(*args, check=True):
    r = subprocess.run(["git", *args], capture_output=True, text=True)
    if check and r.returncode != 0:
        sys.exit(f"git {' '.join(args)} failed: {r.stderr}")
    return r


def lines(*args):
    return [l for l in git(*args).stdout.splitlines() if l.strip()]


IMPORTANT = re.compile(
    r"\b(fix|fixes|fixed|crash|security|vulnerab|bug|regression|anr|leak|"
    r"autocorrect|auto-correct|suggestion|swipe|gesture|transformer|language model|\blm\b|llama|model|"
    r"dictionar|predict|android 1[5-9]|target ?sdk|api 3[5-9])", re.I)
FEATURE = re.compile(r"\b(add|adds|added|new|support|implement|introduce|allow|enable|option|setting)", re.I)
NOISE = re.compile(r"(translated using weblate|translations? update|update translations|merge branch|"
                   r"^merge |bump version|version bump|^\s*wip\b)", re.I)

out_file = sys.argv[1]
upstream_sha = git("rev-parse", "upstream/master").stdout.strip()
base = git("merge-base", "HEAD", "upstream/master").stdout.strip()

commits = []
for l in lines("log", f"{base}..upstream/master", "--no-merges", "--date=short",
               "--format=%H%x09%h%x09%ad%x09%s"):
    full, short, date, subject = l.split("\t", 3)
    commits.append((full, short, date, subject))

new_tags = lines("tag", "--merged", "upstream/master", "--no-merged", "HEAD", "--sort=-creatordate")

important, features, other, noise = [], [], [], []
for c in commits:
    s = c[3]
    if NOISE.search(s):
        noise.append(c)
    elif IMPORTANT.search(s):
        important.append(c)
    elif FEATURE.search(s):
        features.append(c)
    else:
        other.append(c)

# Would FUTO's changes apply cleanly on top of ours? (merge-tree is a good proxy for the rebase.)
mt = git("merge-tree", "--write-tree", "--name-only", "--no-messages", "HEAD", "upstream/master", check=False)
conflict_files = mt.stdout.splitlines()[1:] if mt.returncode == 1 else []
conflict_files = [f for f in conflict_files if f.strip()]

# Upstream changes to files we also changed (worth a careful look even without conflicts)
ours = set(lines("diff", "--name-only", base, "HEAD"))
theirs = set(lines("diff", "--name-only", base, "upstream/master"))
overlap = sorted(ours & theirs)


def fmt(cs, limit=40):
    rows = [f"- [`{short}`]({UPSTREAM_WEB}/commit/{full}) {date} {subject}" for full, short, date, subject in cs[:limit]]
    if len(cs) > limit:
        rows.append(f"- …and {len(cs) - limit} more")
    return "\n".join(rows) if rows else "_none_"


body = [f"<!-- upstream_sha:{upstream_sha} -->",
        f"FUTO has **{len(commits)} new commit(s)** since this fork last synced "
        f"([compare]({UPSTREAM_WEB}/compare/{base[:12]}...{upstream_sha[:12]})).", ""]
if new_tags:
    body += ["### New FUTO versions",
             "\n".join(f"- [{t}]({UPSTREAM_WEB}/releases/tag/{t})" for t in new_tags[:10]), ""]
body += [f"### Likely important ({len(important)})",
         "_Fixes, crashes, autocorrect / suggestions / swipe / language model / dictionary, new Android versions._",
         fmt(important), "",
         f"### New features and options ({len(features)})", fmt(features), "",
         f"### Other ({len(other)})", fmt(other, 25), ""]
if noise:
    body += [f"_Plus {len(noise)} translation / merge / version-bump commits._", ""]
body += ["### Will it apply cleanly?"]
if conflict_files:
    body += ["⚠️ **Conflicts expected** in these files (our changes and FUTO's touch the same lines):",
             "\n".join(f"- `{f}`" for f in conflict_files), ""]
else:
    body += ["✅ No conflicts expected: FUTO's changes should rebase cleanly onto ours.", ""]
if overlap:
    body += ["Files changed by both FUTO and us (check these after updating):",
             "\n".join(f"- `{f}`" for f in overlap), ""]
body += ["### How to update",
         "Ask Claude to \"pull in the FUTO update\", or on the PC in `D:\\keyboard-src\\futo-keyboard`:",
         "```powershell",
         "git fetch upstream",
         "git rebase upstream/master",
         "git push --force-with-lease origin signal-keyboard   # builds a test release on GitHub",
         "```",
         "This issue updates itself every week and closes when the fork is up to date."]

with open(out_file, "w", encoding="utf-8") as f:
    f.write("\n".join(body) + "\n")

print(f"new_commits={len(commits)}")
print(f"important={len(important)}")
print(f"new_tags={len(new_tags)}")
print(f"upstream_sha={upstream_sha}")
print(f"conflicts={'yes' if conflict_files else 'no'}")
