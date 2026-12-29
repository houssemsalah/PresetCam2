#!/usr/bin/env bash
# Prints the --branch arguments for compare_perf.py fetch: this branch, the pull request's target
# (if any), then tools/perf/baseline-branches.txt, in that order (docs/design/ci-benchmarks.md).
set -eu
cd "$(git rev-parse --show-toplevel)"
args="--branch $GITHUB_REF_NAME"
[ -n "${GITHUB_BASE_REF:-}" ] && args="$args --branch $GITHUB_BASE_REF"
while read -r b; do case "$b" in ''|\#*) ;; *) args="$args --branch $b";; esac; done < tools/perf/baseline-branches.txt
echo "$args"
