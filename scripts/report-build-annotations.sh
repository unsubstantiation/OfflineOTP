#!/usr/bin/env bash
#
# Republishes the part of a Gradle log that names a cause as check-run annotations.
#
# The Apple validation workflow keeps its Gradle output in an artifact. A reader of the Checks tab then
# sees only "Process completed with exit code 1" and has to guess, and a tool that cannot download
# artifacts (this repository is often worked on from a sandbox with no action-blob access) sees nothing at
# all. Annotations are the one channel that survives that.
#
# Usage: report-build-annotations.sh LOG MODE
#
#   errors   every Kotlin compiler error ("e: file:line:col: message")
#   cause    the failing tasks and Gradle's "What went wrong" / "Caused by" block
#   tail     the end of the log, for failures that name their cause nowhere else
#
# Each mode prints what it found and then emits at most ten ::error:: annotations, because that is the
# per-step limit. Run it in more than one step to publish more than ten lines.
set -euo pipefail

log="${1:?usage: report-build-annotations.sh LOG MODE}"
mode="${2:?usage: report-build-annotations.sh LOG MODE}"

if [[ ! -f "$log" ]]; then
    echo "::error title=Gradle::the build wrote no log at $log"
    exit 0
fi

found=$(mktemp)
trap 'rm -f "$found"' EXIT

case "$mode" in
    errors)
        grep -E '^e: ' "$log" | head -10 > "$found" || true
        ;;
    cause)
        grep -E '^> Task .*FAILED|^Execution failed for task|^FAILURE: Build failed|^\* What went wrong:|^Caused by: |^   > ' "$log" \
            | head -10 > "$found" || true
        ;;
    tail)
        # A failed Gradle run often ends with a daemon stack trace; those frames are thirty lines of noise
        # between the reader and the sentence that says what went wrong.
        grep -vE '^[[:space:]]+at ' "$log" | tail -n 10 > "$found" || true
        ;;
    *)
        echo "::error title=Gradle::unknown mode $mode"
        exit 2
        ;;
esac

if [[ ! -s "$found" ]]; then
    echo "nothing to report for mode $mode in $log"
    exit 0
fi

echo "----- $mode -----"
cat "$found"
echo "-----------------"

n=0
# `|| [[ -n "$line" ]]` keeps a final line that has no trailing newline — for `tail`, that line is the one
# that names the cause as often as not.
while IFS= read -r line || [[ -n "$line" ]]; do
    if [[ "$n" -ge 10 ]]; then break; fi
    printf '::error title=Gradle (%s)::%s\n' "$mode" "$(printf '%s' "$line" | tr '\n' ' ' | cut -c1-350)"
    n=$((n + 1))
done < "$found"

exit 0
