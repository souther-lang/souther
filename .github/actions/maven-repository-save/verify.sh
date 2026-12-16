#!/usr/bin/env bash
# Holds what to-save.sh, beside this, decides, which is whether a job's Maven
# repository is saved, to what it has to decide, with no cache service.
#
# Of a repository made here, with the record of the restore older than all that came after it:
#
#   - no record, as of a job that stopped before its restore was done, saves nothing and passes;
#     and nor does a record whose repository is not there;
#   - a download a failure ended (`.lastUpdated`), metadata, checksums, and a download cut short
#     (`<file>.<digits>.tmp`, nested as the resolver nests it) are not downloads, and the first and
#     the last are dropped; a file only named `.tmp` is kept;
#   - an artifact whose download completed (`_remote.repositories` written after the record) is,
#     and what is printed is the key and the path the restore recorded;
#   - a new jar with no record written is not, and is warned of.
#
# Then of a repository the Maven on this machine writes, resolving from a repository that fails as
# Central does (repository-that-fails.py, beside this), and from nothing else: an artifact that
# downloads and one Central refuses with HTTP 429, in one run that fails, is saved, without the
# failure; and a Maven killed in the middle of a download, as a step's timeout kills it, leaves
# what it was downloading, which is dropped and does not count.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
to_save="$here/to-save.sh"

# The repository that fails, and a Maven killed in the middle of a download, are stopped however
# this ends.
server=""
maven=""
stop() {
    if [ -n "$maven" ]; then
        kill -9 "$maven" 2>/dev/null || true
    fi
    if [ -n "$server" ]; then
        kill "$server" 2>/dev/null || true
    fi
}
scratch="$(mktemp -d "${TMPDIR:-/tmp}/souther-verify-maven-cache.XXXXXX")"
trap 'stop; rm -rf "$scratch"' EXIT

failures=0
fail() {
    echo "FAIL: $*" >&2
    failures=$((failures + 1))
}

# A repository directory, and the restore's record of it, older than anything written after.
restored() {
    rm -rf "$scratch/repo" "$scratch/record"
    mkdir -p "$scratch/repo/org/example/old/1"
    printf 'old\n' > "$scratch/repo/org/example/old/1/old-1.jar"
    printf 'central=\n' > "$scratch/repo/org/example/old/1/_remote.repositories"
    touch -t 200001010000 "$scratch/repo/org/example/old/1/old-1.jar" "$scratch/repo/org/example/old/1/_remote.repositories"
    printf 'key=maven-v1-test-build:1-1\npath=%s\n' "$scratch/repo" > "$scratch/record"
    touch -t 200101010000 "$scratch/record"
}

# <name> <what it prints, exactly>: to-save.sh of the record ends well and prints that.
decides() {
    local name="$1" expected="$2" printed
    if ! printed="$("$to_save" "$scratch/record" 2> "$scratch/said")"; then
        fail "$name: ended badly: $(cat "$scratch/said")"
    elif [ "$printed" != "$expected" ]; then
        fail "$name: printed \`$printed\`, not \`$expected\`"
    fi
}

saved="$(printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$scratch/repo")"

restored
rm "$scratch/record"
decides "no record" ""

restored
rm -rf "$scratch/repo"
decides "no repository" ""

restored
decides "nothing new" ""

restored
mkdir -p "$scratch/repo/org/example/failed/1"
printf '' > "$scratch/repo/org/example/failed/1/failed-1.jar.lastUpdated"
decides "a failed download" ""
if [ -e "$scratch/repo/org/example/failed/1/failed-1.jar.lastUpdated" ]; then
    fail "a failed download: its .lastUpdated is kept"
fi

restored
printf '<metadata/>\n' > "$scratch/repo/org/example/old/maven-metadata-central.xml"
printf 'sum\n' > "$scratch/repo/org/example/old/1/old-1.jar.sha1"
printf 'status\n' > "$scratch/repo/org/example/old/resolver-status.properties"
decides "metadata and checksums" ""

restored
mkdir -p "$scratch/repo/org/example/cut/1"
printf 'half\n' > "$scratch/repo/org/example/cut/1/cut-1.jar.6664302665837099650.tmp.15057215182500849479.tmp"
printf 'kept\n' > "$scratch/repo/org/example/cut/1/notes.tmp"
decides "a download cut short" ""
if [ -e "$scratch/repo/org/example/cut/1/cut-1.jar.6664302665837099650.tmp.15057215182500849479.tmp" ]; then
    fail "a download cut short: what it wrote is kept"
fi
if [ ! -e "$scratch/repo/org/example/cut/1/notes.tmp" ]; then
    fail "a file only named .tmp is dropped"
fi

restored
mkdir -p "$scratch/repo/org/example/new/1"
printf 'new\n' > "$scratch/repo/org/example/new/1/new-1.jar"
printf 'central=\n' > "$scratch/repo/org/example/new/1/_remote.repositories"
decides "an artifact downloaded" "$saved"

restored
mkdir -p "$scratch/repo/org/example/unrecorded/1"
printf 'new\n' > "$scratch/repo/org/example/unrecorded/1/unrecorded-1.jar"
decides "a jar with no record" ""
if ! grep -q 'no _remote.repositories written' "$scratch/said"; then
    fail "a jar with no record: not warned of: $(cat "$scratch/said")"
fi

# The repository that fails, and a project whose build extensions are resolved from it, before any
# plugin is, so that Maven asks it for them and for nothing else.
python3 -I -B "$here/repository-that-fails.py" "$scratch/port" &
server=$!
for _ in $(seq 1 100); do
    [ -s "$scratch/port" ] && break
    sleep 0.1
done
if [ ! -s "$scratch/port" ]; then
    echo "the repository that fails did not start" >&2
    exit 1
fi
printf '<settings><mirrors><mirror><id>failing</id><mirrorOf>*</mirrorOf><url>http://127.0.0.1:%s/</url></mirror></mirrors></settings>\n' \
    "$(cat "$scratch/port")" > "$scratch/settings.xml"

# <directory> <artifact...>: a project there whose build extensions are those of the group `t`.
project() {
    local directory="$1" artifact extensions=""
    shift
    for artifact in "$@"; do
        extensions="$extensions<extension><groupId>t</groupId><artifactId>$artifact</artifactId><version>1</version></extension>"
    done
    mkdir -p "$directory"
    printf '<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>p</artifactId><version>1</version><packaging>pom</packaging><build><extensions>%s</extensions></build></project>\n' \
        "$extensions" > "$directory/pom.xml"
}

# The Maven of this machine, as the workflows run it, on <project>, into the repository restored;
# but for asking again what was refused, which ends with the same files left and takes seconds.
maven_args() {
    printf '%s\n' -B -s "$scratch/settings.xml" -f "$1/pom.xml" -Dmaven.repo.local="$scratch/local" \
        -Daether.enhancedLocalRepository.split=true -Daether.remoteRepositoryFilter.prefixes=false \
        -Daether.connector.http.retryHandler.count=0 validate
}

restored
rm -rf "$scratch/repo"
printf 'key=maven-v1-test-build:1-1\npath=%s\n' "$scratch/local/cached" > "$scratch/record"
touch -t 200101010000 "$scratch/record"
project "$scratch/refused" a b
if mvn $(maven_args "$scratch/refused") > "$scratch/maven.log" 2>&1; then
    fail "Maven resolved an artifact the repository refuses"
fi
if [ ! -e "$scratch/local/cached/t/b/1/b-1.jar.lastUpdated" ]; then
    fail "Maven refused with 429 left no .lastUpdated: $(ls -R "$scratch/local" 2>&1)"
fi
decides "an artifact downloaded and one refused" \
    "$(printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$scratch/local/cached")"
if [ ! -f "$scratch/local/cached/t/a/1/a-1.jar" ] || [ -e "$scratch/local/cached/t/b/1/b-1.jar.lastUpdated" ]; then
    fail "an artifact downloaded and one refused: not the downloaded one alone: $(ls -R "$scratch/local/cached/t")"
fi

rm -rf "$scratch/local"
project "$scratch/killed" d
mvn $(maven_args "$scratch/killed") > "$scratch/maven.log" 2>&1 &
maven=$!
begun=""
for _ in $(seq 1 600); do
    begun="$(find "$scratch/local" -name 'd-1.jar.*.tmp' 2>/dev/null)" || begun=""
    [ -n "$begun" ] && break
    sleep 0.1
done
pkill -9 -P "$maven" 2>/dev/null || true
kill -9 "$maven" 2>/dev/null || true
wait "$maven" 2>/dev/null || true
maven=""
if [ -z "$begun" ]; then
    fail "Maven did not begin d's jar: $(tail -n 20 "$scratch/maven.log")"
else
    "$to_save" "$scratch/record" > /dev/null 2>&1 || fail "a download killed: to-save.sh ended badly"
    if [ -n "$(find "$scratch/local" -name '*.tmp')" ] || [ -e "$scratch/local/cached/t/d/1/d-1.jar" ]; then
        fail "a download killed: what it wrote is kept: $(ls -R "$scratch/local/cached/t")"
    fi
fi

if [ "$failures" -ne 0 ]; then
    echo "$failures of what to-save.sh decides did not answer as it has to" >&2
    exit 1
fi
echo "a Maven repository is saved for what was downloaded, and keeps no failure and no half a file"
