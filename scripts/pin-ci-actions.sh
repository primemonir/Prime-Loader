#!/bin/sh
# Authoritative GitHub Actions Commit-SHA Resolver & Safe Workflow Pinner
# Usage:
#   ./scripts/pin-ci-actions.sh           # Verify & preview resolved SHAs (dry-run)
#   ./scripts/pin-ci-actions.sh --apply   # Verify, atomically pin workflow(s) & confirm 0 unpinned
set -eu

APPLY=0
if [ "${1:-}" = "--apply" ]; then
  APPLY=1
elif [ -n "${1:-}" ]; then
  echo "Usage: $0 [--apply]" >&2
  exit 1
fi

if ! command -v python3 >/dev/null 2>&1; then
  echo "ERROR: Required tool 'python3' is missing." >&2
  exit 1
fi

python3 - "$APPLY" <<'PY'
import glob, json, os, re, sys, tempfile, urllib.request

apply_mode = (sys.argv[1] == "1")
workflow_paths = sorted(glob.glob(".github/workflows/*.yml") + glob.glob(".github/workflows/*.yaml"))
if not workflow_paths:
    sys.exit("ERROR: No workflow files found under .github/workflows/")

ALLOWED_REPOS = {
    "actions/checkout",
    "actions/setup-java",
    "gradle/actions",
    "actions/upload-artifact",
    "actions/download-artifact",
    "softprops/action-gh-release",
}

USES_RE = re.compile(r'^(\s*(?:-\s*)?uses:\s*)([^\s#@]+)@([^\s#]+)(.*)$')
SHA40_RE = re.compile(r'^[0-9a-f]{40}$')

def gh_api_json(url):
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": "PrimeLoader-CI-Pinner/1.0.2",
    }
    token = os.environ.get("GITHUB_TOKEN", "").strip()
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(req, timeout=15) as resp:
        if resp.status != 200:
            raise RuntimeError(f"HTTP {resp.status} for {url}")
        return json.loads(resp.read().decode("utf-8"))

resolved_cache = {}

def resolve_and_verify_commit(action_path, ref):
    parts = action_path.split("/")
    if len(parts) < 2:
        raise RuntimeError(f"Invalid action path: {action_path}")
    owner, repo = parts[0], parts[1]
    repo_key = f"{owner}/{repo}"
    if repo_key not in ALLOWED_REPOS:
        raise RuntimeError(f"Unapproved third-party action repository blocked: {repo_key}")

    cache_key = f"{repo_key}@{ref}"
    if cache_key in resolved_cache:
        return resolved_cache[cache_key]

    if SHA40_RE.match(ref):
        sha = ref
    else:
        tag_data = gh_api_json(f"https://api.github.com/repos/{owner}/{repo}/git/ref/tags/{ref}")
        obj = tag_data.get("object", {})
        obj_type = obj.get("type", "")
        sha = obj.get("sha", "")
        hops = 0
        while obj_type == "tag" and hops < 3:
            tag_obj = gh_api_json(f"https://api.github.com/repos/{owner}/{repo}/git/tags/{sha}")
            inner = tag_obj.get("object", {})
            obj_type = inner.get("type", "")
            sha = inner.get("sha", "")
            hops += 1
        if obj_type != "commit":
            raise RuntimeError(f"Tag {cache_key} did not resolve to a commit object (got {obj_type}).")

    if not SHA40_RE.match(sha):
        raise RuntimeError(f"Resolved SHA for {cache_key} is malformed: '{sha}'")

    commit_obj = gh_api_json(f"https://api.github.com/repos/{owner}/{repo}/git/commits/{sha}")
    if commit_obj.get("sha", "").lower() != sha:
        raise RuntimeError(f"Commit verification mismatch for {repo_key}@{sha}")

    resolved_cache[cache_key] = sha
    return sha

for wf in workflow_paths:
    lines = open(wf, "r", encoding="utf-8").read().splitlines(keepends=True)
    new_lines = []
    changes = 0
    for idx, line in enumerate(lines, 1):
        m = USES_RE.match(line.rstrip("\r\n"))
        if not m:
            new_lines.append(line)
            continue
        prefix, action_path, ref, trailing = m.group(1), m.group(2), m.group(3), m.group(4)
        if action_path.startswith("./"):
            new_lines.append(line)
            continue
        sha = resolve_and_verify_commit(action_path, ref)
        if SHA40_RE.match(ref):
            new_lines.append(line)
            print(f"  [VERIFIED] {wf}:{idx} -> {action_path}@{sha}")
        else:
            comment = f" # {ref}" if "#" not in trailing else trailing
            eol = "\n" if line.endswith("\n") else ""
            new_lines.append(f"{prefix}{action_path}@{sha}{comment}{eol}")
            changes += 1
            print(f"  [PINNED]   {wf}:{idx} -> {action_path}@{sha} # {ref}")

    if apply_mode and changes > 0:
        fd, tmp_path = tempfile.mkstemp(dir=os.path.dirname(wf), prefix=".pin_", suffix=".yml")
        try:
            with os.fdopen(fd, "w", encoding="utf-8", newline="\n") as tf:
                tf.writelines(new_lines)
            os.replace(tmp_path, wf)
        except Exception:
            if os.path.exists(tmp_path):
                os.unlink(tmp_path)
            raise

    if apply_mode:
        final_lines = open(wf, "r", encoding="utf-8").read().splitlines()
        unpinned = []
        for idx, line in enumerate(final_lines, 1):
            m = USES_RE.match(line)
            if m and not m.group(2).startswith("./") and not SHA40_RE.match(m.group(3)):
                unpinned.append((idx, line.strip()))
        if unpinned:
            sys.exit(f"ERROR: Unpinned actions still remain in {wf}: {unpinned}")

if not apply_mode:
    print("Dry-run complete. Re-run with '--apply' to write verified 40-char SHAs atomically.")
else:
    print("SUCCESS: All external GitHub Actions verified and pinned to 40-char commit SHAs.")
PY
