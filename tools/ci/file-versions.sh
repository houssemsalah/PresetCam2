#!/usr/bin/env bash
# Writes every earlier version of a file into a folder, one file per commit that changed it, from
# this branch's history and from the branches in tools/perf/baseline-branches.txt.
#
#   tools/ci/file-versions.sh <path in repo> <output folder>
#
# Prints how many versions it wrote. Used by the checks that may only get stricter (budgets.json,
# the lint and detekt baselines): a value that was strict once can then never come back looser,
# not even on the commit after the one that failed. Needs a full clone (fetch-depth: 0).
set -euo pipefail
path="$1"; out="$2"
mkdir -p "$out"
refs="HEAD"
while read -r b; do
  case "$b" in ''|\#*) continue ;; esac
  if git fetch --no-tags --quiet origin "+refs/heads/$b:refs/remotes/origin/$b"; then
    refs="$refs origin/$b"
  else
    echo "::warning title=History::could not fetch $b" >&2
  fi
done < tools/perf/baseline-branches.txt
n=0
ext="${path##*.}"
# shellcheck disable=SC2086 # refs is a list of ref names on purpose
for c in $(git log --format=%H $refs -- "$path" | sort -u); do
  if git show "$c:$path" > "$out/$c.$ext" 2>/dev/null; then n=$((n + 1)); else rm -f "$out/$c.$ext"; fi
done
echo "$n"
