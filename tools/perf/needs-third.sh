#!/usr/bin/env bash
# needs-third.sh DIR: prints the measures whose two same-machine pairs in DIR (round1, round2,
# base-round1, base-round2) disagree, so the benchmark job runs a third pair. RELEASE=true when the
# base is the last release (its fixed limit decides what counts as over).
set -euo pipefail
dir=$1
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
for r in round1 round2 base-round1 base-round2; do
  python3 -I tools/perf/compare_perf.py collect "$dir/$r" --out "$tmp/$r.json" >/dev/null
done
flag=()
[ "${RELEASE:-false}" = true ] && flag=(--release)
python3 -I tools/perf/compare_perf.py needs-third "$tmp/round1.json" "$tmp/round2.json" \
  "$tmp/base-round1.json" "$tmp/base-round2.json" "${flag[@]}" | tr '\n' ' ' | sed 's/ *$//'
