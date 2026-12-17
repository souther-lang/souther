#!/usr/bin/env bash
# Holds what to-save.sh, beside this, decides, which is whether a job's Maven
# repository is saved, to what it has to decide, with no cache service; each case is the least that
# tells its answer apart.
#
# Of a repository made here, with the record of the restore older than all that came after it:
#
#   - no record, as of a job that stopped before its restore was done, saves nothing and passes;
#     and nor does a record whose repository is not there;
#   - a new jar with no record written is no download, and is warned of;
#   - a download completed, a failure (`.lastUpdated`) and a download cut short
#     (`<file>.<digits>.tmp`, nested as the resolver nests it), each there or not, in all eight ways:
#     the repository is saved where a download completed, and what is kept is every file that was
#     there but the failure and what was cut short, each as it was, a file named near them included;
#   - a list of records longer than a pipe holds, as a cold cache leaves, is read whole and the
#     repository is saved.
#
# Then of repositories the Maven on this machine writes, in two runs at once, resolving from a
# repository made here (repository-that-fails.py, beside this) and from nothing else. A run that
# downloads one artifact whole and is then refused another with 429, as Central refuses, saves the
# first, under the key and the path the restore recorded, and keeps it: what a job got before it
# failed is kept.
# The refusal leaves the resolver's record of it, which is dropped, and nothing that counts as a
# download. The other run is killed, as a step's timeout kills it, in the middle of the download of
# a jar whose pom was restored: what it was writing is dropped and does not count, the pom is found
# where the resolver's record says and not recorded again, and nothing is saved. Each run's record of
# the restore is written just before it starts, as the restore writes it, and not set in the past.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
to_save="$here/to-save.sh"

# The repository made here, and a Maven killed in the middle of a download, are stopped however
# this ends.
server=""
maven=""
refusing=""
stop() {
    if [ -n "$maven" ]; then
        kill -9 "$maven" 2>/dev/null || true
    fi
    if [ -n "$refusing" ]; then
        kill -9 "$refusing" 2>/dev/null || true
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

# The restore's record of <repository>, in <record> ($scratch/record where none is named), older
# than anything written after.
recorded() {
    local record="${2:-$scratch/record}"
    recorded_now "$@"
    touch -t 200101010000 "$record"
}

# The restore's record of <repository>, in <record>, written now, as the restore writes it just
# before the build: what Maven writes after is newer by as little as the machine makes it, and the
# file system's times have to tell that apart.
recorded_now() {
    local record="${2:-$scratch/record}"
    printf 'key=maven-v1-test-build:1-1\npath=%s\n' "$1" > "$record"
}

# <name> <what it prints, exactly> [<record>]: to-save.sh of the record ends well and prints that.
decides() {
    local name="$1" expected="$2" record="${3:-$scratch/record}" printed
    if ! printed="$("$to_save" "$record" 2> "$scratch/said")"; then
        fail "$name: ended badly: $(cat "$scratch/said")"
    elif [ "$printed" != "$expected" ]; then
        fail "$name: printed \`$printed\`, not \`$expected\`"
    fi
}

repo="$scratch/repo"

decides "no record" ""

recorded "$scratch/absent"
decides "no repository" ""

recorded "$repo"
mkdir -p "$repo/t/a/1"
: > "$repo/t/a/1/a-1.jar"
decides "a jar with no record" ""
if ! grep -q 'no _remote.repositories written' "$scratch/said"; then
    fail "a jar with no record: not warned of: $(cat "$scratch/said")"
fi

# Each file under <directory> but the ones named after it, by its path there, with a checksum of what
# it holds, in an order of their paths.
listing() {
    local directory="$1" file skip kept
    shift
    (cd "$directory" && find . -type f) | LC_ALL=C sort | while IFS= read -r file; do
        kept=true
        for skip in "$@"; do
            if [ "$file" = "./$skip" ]; then
                kept=false
            fi
        done
        if [ "$kept" = true ]; then
            printf '%s %s\n' "$file" "$(cksum < "$directory/$file")"
        fi
    done
}

# Whether to save and what to drop are two questions, of three things a job may leave, each there
# or not whatever the others are: a download completed, which is saved; a failure recorded, and a
# download cut short, nested as the resolver nests it, which are dropped. Each of the eight answers
# both: it saves where a download completed and only there, and what it keeps is every file that was
# there but those, each as it was. That is said of each file by its name here and not by a pattern of
# what to-save.sh drops, and every repository holds what is to be kept beside them: what the restore
# brought, with its record and a checksum, metadata, and two files named near what is dropped.
each_of() {
    local downloaded="$1" refused="$2" partial="$3"
    local name="downloaded $downloaded, refused $refused, cut short $partial"
    local repository="$scratch/case-$downloaded-$refused-$partial" record="$scratch/case-$downloaded-$refused-$partial.record"
    local dropped=() expected="" kept
    recorded "$repository" "$record"
    mkdir -p "$repository/t/c/1" "$repository/t/a/1" "$repository/t/r/1" "$repository/t/d/1"
    printf 'c' > "$repository/t/c/1/c-1.jar"
    printf 'c-1.jar>here=\n' > "$repository/t/c/1/_remote.repositories"
    touch -t 200001010000 "$repository/t/c/1/c-1.jar" "$repository/t/c/1/_remote.repositories"
    printf 's' > "$repository/t/c/1/c-1.jar.sha1"
    printf 'm' > "$repository/t/c/maven-metadata-here.xml"
    printf 'n' > "$repository/t/d/1/notes.tmp"
    printf 'n' > "$repository/t/d/1/d-1.jar.1notes.tmp"
    if [ "$downloaded" = true ]; then
        printf 'a' > "$repository/t/a/1/a-1.jar"
        printf 'a-1.jar>here=\n' > "$repository/t/a/1/_remote.repositories"
        expected="$(printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$repository")"
    fi
    if [ "$refused" = true ]; then
        printf 'e' > "$repository/t/r/1/r-1.pom.lastUpdated"
        dropped+=(t/r/1/r-1.pom.lastUpdated)
    fi
    if [ "$partial" = true ]; then
        printf 'p' > "$repository/t/d/1/d-1.jar.6664302665837099650.tmp"
        printf 'p' > "$repository/t/d/1/d-1.pom.6664302665837099650.tmp.15057215182500849479.tmp"
        dropped+=(t/d/1/d-1.jar.6664302665837099650.tmp t/d/1/d-1.pom.6664302665837099650.tmp.15057215182500849479.tmp)
    fi
    # An empty array is unbound to the bash 3.2 of macOS under set -u, so it is expanded only when set.
    kept="$(listing "$repository" ${dropped[@]+"${dropped[@]}"})"
    decides "$name" "$expected" "$record"
    if [ "$(listing "$repository")" != "$kept" ]; then
        fail "$name: kept not what was there but what is dropped: $(cd "$repository" && find . -type f | LC_ALL=C sort)"
    fi
}
for downloaded in false true; do
    for refused in false true; do
        for partial in false true; do
            each_of "$downloaded" "$refused" "$partial"
        done
    done
done

# A list of records longer than a pipe holds (64 KiB on Linux), as a cold cache leaves: it is
# written whole wherever it goes, and what to save is still said. What a pipe holds is bytes, so
# 300 records of about 900 bytes each, under one long directory, are as long as 5000 of the
# repository's and cost a twentieth of the files.
recorded "$scratch/many"
long="$(printf 'x%.0s' {1..200})"
deep="$scratch/many/$long/$long/$long/$long"
mkdir -p "$deep/"{1..300}
touch "$deep/"{1..300}/_remote.repositories
decides "a list of records longer than a pipe holds" \
    "$(printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$scratch/many")"

# The repository made here, and projects whose build extensions are resolved from it, in the order
# written and before any plugin is, so that Maven asks it for them and for nothing else: `a`, served
# whole, `r`, refused, and `d`, whose jar is begun and never ended.
python3 -I -B "$here/repository-that-fails.py" "$scratch/port" &
server=$!
# Each wait lasts as long as what it waits for takes, which a runner's first Python or JVM can take
# seconds to, and no longer than that is running: what ends it is a process that stopped, never a
# count of tries.
while [ ! -s "$scratch/port" ] && kill -0 "$server" 2>/dev/null; do
    sleep 0.02
done
if [ ! -s "$scratch/port" ]; then
    echo "the repository made here stopped before it listened" >&2
    exit 1
fi
printf '<settings><mirrors><mirror><id>here</id><mirrorOf>*</mirrorOf><url>http://127.0.0.1:%s/</url></mirror></mirrors></settings>\n' \
    "$(cat "$scratch/port")" > "$scratch/settings.xml"
# A project in <directory> whose build extensions are the artifacts named after it.
project() {
    local directory="$1" extensions="" artifact
    shift
    for artifact in "$@"; do
        extensions="$extensions<extension><groupId>t</groupId><artifactId>$artifact</artifactId><version>1</version></extension>"
    done
    mkdir "$directory"
    printf '<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>p</artifactId><version>1</version><packaging>pom</packaging><build><extensions>%s</extensions></build></project>\n' \
        "$extensions" > "$directory/pom.xml"
}

# The Maven of this machine, as the workflows run it, on the project <directory>, into the local
# repository <local>, saying what it did in <log>; on a JVM that compiles little and starts sooner,
# which what the resolver writes does not depend on. It does not retry a refusal, which it would only
# repeat, later: the setting is named one way by the resolver of Maven 3.9 and another by that of
# 3.10, which each runner may have, and each ignores the other's. Run in the background only: the shell that runs it there becomes Maven, so that $!
# is Maven's and a kill of it kills Maven, not a shell Maven would outlive.
run_maven() {
    MAVEN_OPTS="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC" exec mvn -B -s "$scratch/settings.xml" -f "$1/pom.xml" \
        -Dmaven.repo.local="$2" -Daether.enhancedLocalRepository.split=true \
        -Daether.remoteRepositoryFilter.prefixes=false \
        -Daether.connector.http.retryHandler.count=0 -Daether.transport.http.retryHandler.count=0 \
        validate > "$3" 2>&1
}

# a downloaded, then r refused, as Central refuses, at the same time as the run below, in a
# repository of its own.
project "$scratch/refused" a r
recorded_now "$scratch/refused-local/cached" "$scratch/refused-record"
run_maven "$scratch/refused" "$scratch/refused-local" "$scratch/refused.log" &
refusing=$!

# Into a repository restored with d's pom alone.
project "$scratch/project" d
# d's pom as a restore leaves it, with the time it was saved at, with the resolver's record that it
# came from the repository it is resolved from (the mirror, `here`); then the restore's record.
mkdir -p "$scratch/local/cached/t/d/1"
printf '<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>d</artifactId><version>1</version></project>' \
    > "$scratch/local/cached/t/d/1/d-1.pom"
printf 'd-1.pom>here=\n' > "$scratch/local/cached/t/d/1/_remote.repositories"
touch -t 200001010000 "$scratch/local/cached/t/d/1/d-1.pom" "$scratch/local/cached/t/d/1/_remote.repositories"
recorded_now "$scratch/local/cached"
run_maven "$scratch/project" "$scratch/local" "$scratch/maven.log" &
maven=$!
# Until part of d's jar is in the file the download writes, which is the middle of the download.
begun=""
while [ -z "$begun" ] && kill -0 "$maven" 2>/dev/null; do
    sleep 0.02
    begun="$(find "$scratch/local" -type f -name 'd-1.jar.*.tmp' -size +0c 2>/dev/null)" || begun=""
done
kill -9 "$maven" 2>/dev/null || true
wait "$maven" 2>/dev/null || true
maven=""
if pgrep -f -- "-Dmaven.repo.local=$scratch/local( |$)" > /dev/null; then
    fail "Maven outlived its kill, so what it leaves is not what a killed download leaves"
elif [ -z "$begun" ]; then
    fail "Maven ended before it began d's jar: $(tail -n 20 "$scratch/maven.log")"
else
    decides "a download killed, of a jar whose pom was restored" ""
    if [ -n "$(find "$scratch/local" -name '*.tmp')" ] || [ -e "$scratch/local/cached/t/d/1/d-1.jar" ]; then
        fail "a download killed: what it wrote is kept: $(ls -R "$scratch/local/cached/t")"
    fi
    if [ -n "$(find "$scratch/local/cached/t/d" -name '_remote.repositories' -newer "$scratch/record")" ]; then
        fail "a pom restored, then its jar killed: recorded again, so a job that resolved nothing would save"
    fi
fi

if wait "$refusing"; then
    fail "Maven passed where it was refused: $(tail -n 20 "$scratch/refused.log")"
fi
refusing=""
# The resolver's record of the refusal, whose error names the status it was refused with, in words
# each resolver chooses.
refusal="$scratch/refused-local/cached/t/r/1/r-1.pom.lastUpdated"
if ! grep -q '\.error=.*429' "$refusal" 2>/dev/null; then
    fail "Maven left no record of a refusal with 429: $(find "$scratch/refused-local" -type f) $(cat "$refusal" 2>/dev/null) $(tail -n 20 "$scratch/refused.log")"
elif [ ! -f "$scratch/refused-local/cached/t/a/1/a-1.jar" ]; then
    fail "a download completed before a refusal: a's jar is not there: $(ls -R "$scratch/refused-local/cached/t")"
else
    decides "a download completed, then one refused with 429" \
        "$(printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$scratch/refused-local/cached")" \
        "$scratch/refused-record"
    if [ -e "$refusal" ]; then
        fail "a download refused with 429: the refusal is kept"
    fi
    if [ ! -f "$scratch/refused-local/cached/t/a/1/a-1.jar" ] \
        || [ ! -f "$scratch/refused-local/cached/t/a/1/_remote.repositories" ]; then
        fail "a download completed, then one refused with 429: what was downloaded is not kept"
    fi
    if [ -n "$(find "$scratch/refused-local/cached/t/r" -name '_remote.repositories')" ]; then
        fail "a download refused with 429: recorded as downloaded: $(ls -R "$scratch/refused-local/cached/t/r")"
    fi
fi

if [ "$failures" -ne 0 ]; then
    echo "$failures of what to-save.sh decides did not answer as it has to" >&2
    exit 1
fi
echo "a Maven repository is saved for what was downloaded, and keeps no failure and no half a file"
