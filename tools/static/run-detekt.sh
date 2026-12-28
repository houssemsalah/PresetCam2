#!/usr/bin/env bash
# detekt in full analysis mode on the app's Kotlin code (docs/design/static-analysis.md).
#
#   tools/static/run-detekt.sh               # check: fails on any finding not in the baseline
#   tools/static/run-detekt.sh --create-baseline   # writes config/detekt/detekt-baseline.xml
#
# Needs build/detekt/classpath.txt from ./gradlew :app:writeDetektClasspath and JAVA_HOME.
# Fails closed: a missing classpath or baseline, a jar whose checksum differs, a detekt crash or an
# invalid config all fail, never pass. Reports go to app/build/reports/detekt/.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

VERSION=2.0.0-alpha.8
SHA256=ccd64e300167dea08270c51b67d5aee0cf1d5f89b1be9f03da8a9dfd4f7dcc4c
# Maven Central, then Google's mirror of it: Central limits downloads from busy CI addresses (429).
# Either way the file must match the pinned checksum.
PATH_IN_REPO="dev/detekt/detekt-cli/$VERSION/detekt-cli-$VERSION-all.jar"
URLS=("https://repo1.maven.org/maven2/$PATH_IN_REPO" "https://maven-central.storage-download.googleapis.com/maven2/$PATH_IN_REPO")
JAR="${DETEKT_CACHE:-$HOME/.cache/detekt}/detekt-cli-$VERSION-all.jar"
BASELINE=config/detekt/detekt-baseline.xml
CLASSPATH_FILE=app/build/detekt/classpath.txt
REPORTS=app/build/reports/detekt

create=false
[ "${1:-}" = "--create-baseline" ] && create=true

[ -s "$CLASSPATH_FILE" ] || { echo "::error title=detekt::$CLASSPATH_FILE missing; run :app:writeDetektClasspath"; exit 1; }
[ -n "${JAVA_HOME:-}" ] || { echo "::error title=detekt::JAVA_HOME not set"; exit 1; }

if [ ! -f "$JAR" ] || ! echo "$SHA256  $JAR" | sha256sum -c --status; then
  mkdir -p "$(dirname "$JAR")"
  got=false
  for url in "${URLS[@]}"; do
    rm -f "$JAR.part"
    curl -fsSL --retry 3 --retry-delay 10 --retry-all-errors -o "$JAR.part" "$url" || { echo "detekt download failed from $url"; continue; }
    if echo "$SHA256  $JAR.part" | sha256sum -c --status; then got=true; break; fi
    echo "::error title=detekt::checksum of detekt $VERSION from $url differs from the pinned one"; exit 1
  done
  $got || { echo "::error title=detekt::could not download detekt $VERSION"; exit 1; }
  mv "$JAR.part" "$JAR"
fi

mkdir -p "$REPORTS"
# detekt cannot run the kotlinx.serialization compiler plugin, so it analyses a copy where
# Type.serializer() reads serializer<Type>() (same serializer, same type, same line). The base path
# is the copy's root, so report and baseline paths read as the real files'.
SHIM=app/build/detekt/shim
python3 -I tools/static/serializer_shim.py app/src/main/java "$SHIM/app/src/main/java" || exit 1
args=(
  --analysis-mode full
  --input "$SHIM/app/src/main/java"
  --config config/detekt/detekt.yml
  --classpath "$(cat "$CLASSPATH_FILE")"
  --jdk-home "$JAVA_HOME"
  --jvm-target 17
  --api-version 2.2
  --language-version 2.2
  --base-path "$PWD/$SHIM"
  --report "md:$REPORTS/detekt.md"
  --report "sarif:$REPORTS/detekt.sarif"
  --report "checkstyle:$REPORTS/detekt.xml"
)
if $create; then
  args+=(--baseline "$BASELINE" --create-baseline)
else
  [ -f "$BASELINE" ] || { echo "::error title=detekt::$BASELINE missing; a missing baseline must not pass"; exit 1; }
  args+=(--baseline "$BASELINE")
fi

log="$REPORTS/console.txt"
set +e
# Findings name the real file (app/src/...), not the copy under the shim folder.
java -Xmx4g -jar "$JAR" "${args[@]}" 2>&1 | sed -u "s#$PWD/$SHIM/##g" | tee "$log"
code=${PIPESTATUS[0]}
set -e

# A wrong classpath does not crash detekt: it reports compiler errors and its type-based rules then
# resolve nothing, so they pass everything. So compiler errors fail the check too.
errors=$(sed -n 's/^There were \([0-9][0-9]*\) compiler errors.*/\1/p' "$log" | tail -1)
errors=${errors:-0}
max_errors=${DETEKT_MAX_COMPILER_ERRORS:-0}
echo "detekt: $errors compiler error(s) during analysis (allowed: $max_errors)"
if [ "$errors" -gt "$max_errors" ] && [ "$code" -ne 1 ] && [ "$code" -ne 3 ]; then
  echo "::error title=detekt::$errors compiler errors during analysis: the classpath is incomplete, so the type-based rules cannot be trusted"
  [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "detekt: tool error, $errors compiler errors: type-based rules unreliable" >> "$GITHUB_STEP_SUMMARY"
  echo "DETEKT-STATUS tool error, $errors compiler errors"
  java -Xmx4g -jar "$JAR" "${args[@]}" --debug 2>&1 | grep -iE "error|unresolved" | sort | uniq -c | sort -rn | head -40 || true
  exit 1
fi
# The job summary says which of three things happened, so a broken tool never reads as findings to
# fix (or the other way round): passed, new findings, or the tool itself failed.
status() { [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "detekt: $1" >> "$GITHUB_STEP_SUMMARY"; echo "DETEKT-STATUS $1"; }
case "$code" in
  0) status "passed, no new findings" ;;
  2) $create || status "failed, new findings (see the list above)" ;;
  1) status "tool error, detekt crashed (exit 1): nothing was checked" ;;
  3) status "tool error, invalid configuration (exit 3): nothing was checked" ;;
  *) status "tool error, exit code $code: nothing was checked" ;;
esac
case "$code" in
  0) echo "detekt: no new findings." ;;
  2) if $create; then echo "detekt: baseline written to $BASELINE"; code=0
     else
       echo "::error title=detekt::new findings, listed above and in $REPORTS/detekt.md"
       # Their baseline ids, for a rule being turned on (the only case in which they may enter the
       # baseline: tools/static/check_baselines.py); any other new finding is fixed in the code.
       fresh="$REPORTS/baseline-with-new.xml"
       if java -Xmx4g -jar "$JAR" "${args[@]/#$BASELINE/$fresh}" --create-baseline >/dev/null 2>&1 && [ -f "$fresh" ]; then
         grep -o '<ID>[^<]*</ID>' "$fresh" | sort > "$REPORTS/ids-new.txt"
         grep -o '<ID>[^<]*</ID>' "$BASELINE" | sort > "$REPORTS/ids-old.txt"
         comm -23 "$REPORTS/ids-new.txt" "$REPORTS/ids-old.txt" | sed 's/^/NEW-BASELINE-ID /'
       fi
     fi ;;
  3) echo "::error title=detekt::config/detekt/detekt.yml is invalid" ;;
  *) echo "::error title=detekt::detekt failed with exit code $code" ;;
esac
exit "$code"
