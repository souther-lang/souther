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
# Two questions are answered, in this order, and apart.
#
# What a cache may hold is what the resolver downloaded and none of what it remembers about asking.
# A cache must not carry, from a run that failed or was cut short, anything that makes a later
# resolution fail that would not fail without it; what the resolver remembers about asking is what
# would. That the repository asked may itself change between runs, and the resolution with it, is
# the resolver's own and not the cache's. So, whether or
# not the repository is then saved, two kinds of file the resolver writes (Maven Resolver 1.9) are
# dropped, by their names and never by what they hold:
#   - its records of when it last asked a repository for a file and what it was told:
#     `<file>.lastUpdated` beside an artifact, which it deletes once the artifact is in place and
#     so is only ever a failure or a file not there; and `resolver-status.properties` beside
#     metadata, which holds the same of metadata, a success's time and a failure alike
#     (DefaultUpdateCheckManager). A failure kept would be told again without asking, until the
#     update policy's interval passed, by the next job, which a 404 of a snapshot not yet published
#     would fail. Without a record, metadata a cache holds is asked for again once per run, and an
#     artifact it holds is not asked for at all;
#   - `<file>.<digits>.tmp`, possibly nested, where it writes a download before it moves it into
#     place. A download that failed deletes it; one whose process was killed, by a step's timeout,
#     which still runs this, leaves it. The resolver does not resume a download from it.
# That nothing carried hinders a resolution after it is held by resolving again from what the next
# job would start from (verify.sh, beside this), and not by the names above alone. The key a cache
# is saved under names the text of this script (maven-repository-restore), so a cache kept under
# another meaning of these questions is not restored.
#
# Whether a cache is worth saving is whether the resolver downloaded anything since the restore. What
# counts is its own record that it resolved an artifact from a repository: it writes
# `_remote.repositories` in the artifact's directory once a download of it is in place, and once a
# file already there is found available from a repository the record did not yet name
# (DefaultArtifactResolver and EnhancedLocalRepositoryManager). Both are worth keeping: the first is
# a file the cache lacked, the second spares the next run asking the repository. A checksum,
# metadata, a failure and a download cut short leave that file as it was, and an artifact restored
# and found where the record says is not recorded again. Its contents are the resolver's and not
# read here; only that it was written is.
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
find "$repository" -type f \( -name '*.lastUpdated' -o -name 'resolver-status.properties' \
    -o -regex '.*\.[0-9][0-9]*\.tmp' \) -delete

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
