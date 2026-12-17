#!/usr/bin/env bash
# Says whether the Maven repository of one job is to be saved, and under which key:
#
#   to-save.sh <record>
#
# <record> is what maven-repository-restore wrote for the job's cache: the key to save under and the
# directory cached, as `key=` and `path=` lines. Its time is the time the restore ended, from which
# what the resolver records counts. Prints `key=`, `path=` and `any=true` for $GITHUB_OUTPUT where
# the resolver recorded an artifact as resolved, and nothing where it did not, or where there is no
# record: a job that stopped before its restore was done has nothing of its own to save, and its
# failure is the one to read.
#
# What counts is the resolver's own record that it resolved an artifact from a repository: it
# writes `_remote.repositories` in the artifact's directory once a download of it is in place, and
# once a file already there is found available from a repository the record did not yet name (Maven
# Resolver 1.9, DefaultArtifactResolver and EnhancedLocalRepositoryManager). Both are worth keeping:
# the first is a file the cache lacked, the second spares the next run asking the repository. A
# checksum, metadata, a failure and a download cut short leave that file as it was, and an artifact
# restored and found where the record says is not recorded again. Its contents are the resolver's
# and not read here; only that it was written is.
#
# Before that, what is not to be kept is dropped, whether or not the repository is then saved:
#   - `<file>.lastUpdated`, which a failed download leaves, so that no failure is kept;
#   - `<file>.<digits>.tmp`, possibly nested, where the resolver (Maven Resolver 1.9) writes a
#     download before it moves it into place. A download that failed deletes it; one whose process
#     was killed, by a step's timeout, which still runs this, leaves it. The resolver does not
#     resume a download from it, so it is dropped.
#
# Should a resolver stop writing `_remote.repositories`, a new jar or pom would be found with no
# record written. That is said as a warning, so caching stopping is seen rather than inferred from
# slow builds.
set -euo pipefail

record="$1"

if [ ! -f "$record" ]; then
  echo "The Maven repository was not restored in this job, so nothing of it is saved." >&2
  exit 0
fi

key="$(sed -n 's/^key=//p' "$record")"
path="$(sed -n 's/^path=//p' "$record")"
if [ -z "$key" ] || [ -z "$path" ]; then
  echo "::error::$record holds no key or no path" >&2
  exit 1
fi
repository="${path/#\~/$HOME}"
if [ ! -d "$repository" ]; then
  echo "Nothing was downloaded into $repository, which is not there." >&2
  exit 0
fi

# The digits are said by a regular expression, which GNU's find and the BSD one read alike: a name's
# pattern has no way to say one digit or more, and `*.[0-9]*.tmp` is a digit and then anything.
find "$repository" -type f \( -name '*.lastUpdated' -o -regex '.*\.[0-9][0-9]*\.tmp' \) -delete

records="$(find "$repository" -type f -name '_remote.repositories' -newer "$record")"
if [ -z "$records" ]; then
  artifacts="$(find "$repository" -type f \( -name '*.jar' -o -name '*.pom' \) -newer "$record")"
  if [ -n "$artifacts" ]; then
    echo "::warning title=Maven cache not saved::$(printf '%s\n' "$artifacts" | wc -l | tr -d ' ') new jars or poms and no _remote.repositories written; the resolver may no longer record downloads there" >&2
  fi
  echo "Nothing resolved since the restore." >&2
  exit 0
fi

# head is given the list whole: from a pipe, it would stop reading after 20 and the printf writing
# the rest be killed, which under pipefail ends this before it says what to save.
count="$(printf '%s\n' "$records" | wc -l | tr -d ' ')"
echo "Resolved since the restore, in $count directories, the first of them:" >&2
head -n 20 <<< "$records" >&2
printf 'key=%s\npath=%s\nany=true\n' "$key" "$path"
