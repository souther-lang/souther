#!/usr/bin/env bash
# The record maven-repository-restore leaves for maven-repository-save of one job's cache: where it
# is, which both actions ask here, and how it is written, which to-save.sh reads.
#
#   record.sh <cache>                  prints where the record of <cache> is
#   record.sh <cache> <key> <path>     writes it: the key to save under and the directory cached,
#                                      as the workflow wrote it, which to-save.sh reads
#
# It is under $RUNNER_TEMP, which the steps of a job share and no other job sees.
set -euo pipefail

if [ "$#" -ne 1 ] && [ "$#" -ne 3 ]; then
  echo "usage: record.sh <cache> [<key> <path>]" >&2
  exit 2
fi

record="$RUNNER_TEMP/maven-repository-restored/$1"
if [ "$#" -eq 1 ]; then
  printf '%s\n' "$record"
  exit 0
fi

mkdir -p "$(dirname "$record")"
printf 'key=%s\npath=%s\n' "$2" "$3" > "$record"
