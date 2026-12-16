#!/usr/bin/env bash
# Says whether Maven downloaded an artifact into <repository> since <marker> was written:
#
#   downloaded.sh <repository> <marker>
#
# Prints the record of each directory an artifact was downloaded into, one per line, and nothing
# where none was.
#
# What counts is the resolver's own word that a download completed: it writes `_remote.repositories`
# in an artifact's directory once the artifact is in place, and for nothing else it writes there.
# A download cut short (`.part`), a lock, a checksum, metadata and a failure (`.lastUpdated`) leave
# that file as it was. The file's contents are the resolver's and not read here; only that it was
# written is.
#
# Should a resolver stop writing it, a new jar or pom would be found with no record changed. That is
# said as a warning, so caching stopping is seen rather than inferred from slow builds.
set -euo pipefail

repository="$1"
marker="$2"

records="$(find "$repository" -type f -name '_remote.repositories' -newer "$marker")"
if [ -n "$records" ]; then
  printf '%s\n' "$records"
  exit 0
fi

artifacts="$(find "$repository" -type f \( -name '*.jar' -o -name '*.pom' \) -newer "$marker")"
if [ -n "$artifacts" ]; then
  echo "::warning title=Maven cache not saved::$(printf '%s\n' "$artifacts" | wc -l) new jars or poms and no _remote.repositories written; the resolver may no longer record downloads there" >&2
fi
