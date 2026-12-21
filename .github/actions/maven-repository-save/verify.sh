#!/usr/bin/env bash
# Holds what to-save.sh, beside this, decides, which is whether a job's Maven repository is saved and
# what of it may be, to what it has to decide, with no cache service:
#
#   verify.sh <resolver>
#
# <resolver> is what a job resolves with, whose repository it caches: `maven`, the Maven on this
# machine as the workflows run it, or `clojure`, the Clojure CLI. Each job holds the resolver it
# runs; which one that is, is the job's to say, so there is no default.
#
# Of a repository made here, with the record of the restore older than all that came after it, and
# whatever the resolver, each case the least that tells its answer apart:
#
#   - no record, as of a job that stopped before its restore was done, saves nothing and passes;
#     and nor does a record whose repository is not there;
#   - a new jar, or a new pom, with no record written is no download, and is warned of, and a jar the
#     restore brought is not;
#   - a repository recorded from the home directory, as the workflows write ~/.m2/repository/cached,
#     is the one under it, and is saved under the path as written;
#   - failures recorded (`.lastUpdated` beside an artifact, `resolver-status.properties` beside
#     metadata) and a download cut short (`<file>.<digits>.tmp`, nested as the resolver nests it),
#     with a download completed and without: the repository is saved where one completed and not
#     for what else is new, and what is kept is every file that was there but the failures and
#     what was cut short, each as it was, a file named near them included;
#   - a list of records longer than a pipe holds, as a cold cache leaves, is read whole and the
#     repository is saved.
#
# Then of repositories the resolver writes, resolving from a repository made here
# (repository-that-fails.py, beside this) and from nothing else, at once, one for each record of a
# failure a resolver may keep: a jar not there (404), whose record is kept beside the artifact, and
# metadata not there, whose record is kept beside the metadata; and one killed, as a step's timeout
# kills it, in the middle of the download of a jar whose pom was restored. In each, a download of
# `a` completes first: the repository holds each failure until a file of `a` is recorded, and the
# kill waits for it, so that what a run saves is the case's to choose and not the order the resolver
# asks in. Each run's record of the restore is written just before it starts, as the restore writes
# it, and not set in the past. Each is first seen to have failed as the repository failed it, so
# that what follows is about that failure. Then to-save.sh decides of each that the repository is
# saved, under the key and the path the restore recorded, for `a`; and of the run killed, that what
# was cut short is not kept and the pom it found where the record says is not recorded again.
#
# What a cache is for is then asked of each. The cache must not carry, from a run that failed or was
# cut short, anything that makes a later resolution fail that would not fail without it. The next
# job starts from what the cache service would give it: what this run saved where to-save.sh, run
# once on the repository as a job runs it, said to save it, and what this run was restored from
# where it did not, in a repository of that alone. Before anything resolves into it, it holds `a`,
# which this run downloaded and saved, and every file it carries, wherever in it, is the file the
# repository serves that it stands for, or the resolver's record that an artifact came from a
# repository, and nothing else. The repository heals, at the same address, and
# the resolver resolves again from that and does; and every file it then keeps is a file the
# repository serves, as served, or a record of the resolver's own. A cache that hindered a
# resolution fails here whatever the file that did it is called.
set -euo pipefail

if [ "$#" -ne 1 ] || { [ "$1" != maven ] && [ "$1" != clojure ]; }; then
    echo "usage: verify.sh maven|clojure" >&2
    exit 2
fi
resolver="$1"

here="$(cd "$(dirname "$0")" && pwd)"
to_save="$here/to-save.sh"
record_sh="$here/record.sh"

# The repository made here, and every resolver still running, are stopped however this ends.
server=""
running=()
stop() {
    local each
    for each in ${running[@]+"${running[@]}"}; do
        kill -9 "$each" 2>/dev/null || true
    done
    if [ -n "$server" ]; then
        kill "$server" 2>/dev/null || true
        wait "$server" 2>/dev/null || true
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

# The restore's record of <repository>, in <record>, written now by record.sh, as the restore writes
# it just before the build, and moved there with its time: what the resolver writes after is newer by as little as the machine makes it,
# and the file system's times have to tell that apart.
recorded_now() {
    local record="${2:-$scratch/record}"
    RUNNER_TEMP="$scratch/runner" "$record_sh" verify maven-v1-test-build:1-1 "$1"
    mv "$(RUNNER_TEMP="$scratch/runner" "$record_sh" verify)" "$record"
}

# <record>: to-save.sh of the record, run once, as a job's save runs it. What it printed is kept
# as `<record>.decided`, which is what the job's save acts on, and so nothing where it ended badly,
# whose step fails and saves nothing; what it said is kept as `<record>.said`, and that it ended
# badly as `<record>.failed`. What follows from its answer is read from those, and it is not run again.
saves() {
    local record="$1"
    rm -f "$record.failed"
    if ! "$to_save" "$record" > "$record.decided" 2> "$record.said"; then
        : > "$record.decided"
        : > "$record.failed"
    fi
}

# <name> <what it prints, exactly> [<record>]: to-save.sh of the record, run once by saves, ends
# well and prints that.
decides() {
    local name="$1" expected="$2" record="${3:-$scratch/record}" printed
    saves "$record"
    printed="$(cat "$record.decided")"
    if [ -e "$record.failed" ]; then
        fail "$name: ended badly: $(cat "$record.said")"
    elif [ "$printed" != "$expected" ]; then
        fail "$name: printed \`$printed\`, not \`$expected\`"
    fi
}

# What to-save.sh prints of a repository it saves, at <path>.
saved() {
    printf 'key=maven-v1-test-build:1-1\npath=%s\nany=true' "$1"
}

repo="$scratch/repo"

decides "no record" ""

recorded "$scratch/absent"
decides "no repository" ""

recorded "$repo"
mkdir -p "$repo/t/a/1"
: > "$repo/t/a/1/a-1.jar"
decides "a jar with no record" ""
if ! grep -q 'no _remote.repositories written' "$scratch/record.said"; then
    fail "a jar with no record: not warned of: $(cat "$scratch/record.said")"
fi
recorded "$scratch/poms" "$scratch/poms.record"
mkdir -p "$scratch/poms/t/a/1"
: > "$scratch/poms/t/a/1/a-1.pom"
decides "a pom with no record" "" "$scratch/poms.record"
if ! grep -q 'no _remote.repositories written' "$scratch/poms.record.said"; then
    fail "a pom with no record: not warned of: $(cat "$scratch/poms.record.said")"
fi

# The path is the workflow's text, which the cache action reads with `~` as the home directory.
# shellcheck disable=SC2088
home_path='~/m2'
mkdir -p "$scratch/home/m2/t/a/1"
recorded "$home_path" "$scratch/home.record"
: > "$scratch/home/m2/t/a/1/_remote.repositories"
HOME="$scratch/home" decides "a repository recorded from the home directory" "$(saved "$home_path")" "$scratch/home.record"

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

# Whether to save and what to drop are two questions, of what a job may leave: a download
# completed, which is saved; failures recorded, of an artifact and of metadata, and a download cut
# short, nested as the resolver nests it, which are new and are dropped. Both are asked with all of
# those there and with the download alone left out: it saves where a download completed and not for
# what else is new, and what it keeps is every file that was there but those, each as it was. That
# is said of each file by its name here and not by a pattern of what to-save.sh drops, and every
# repository holds what is to be kept beside them: what the restore brought, with its record and a
# checksum, metadata, and files named near what is dropped.
each_of() {
    local downloaded="$1"
    local name="downloaded $downloaded, with failures recorded and a download cut short"
    local repository="$scratch/case-$downloaded" record="$scratch/case-$downloaded.record"
    local dropped expected="" kept
    recorded "$repository" "$record"
    mkdir -p "$repository/t/c/1" "$repository/t/a/1" "$repository/t/r/1" "$repository/t/d/1"
    printf 'c' > "$repository/t/c/1/c-1.jar"
    printf 'c-1.jar>here=\n' > "$repository/t/c/1/_remote.repositories"
    touch -t 200001010000 "$repository/t/c/1/c-1.jar" "$repository/t/c/1/_remote.repositories"
    printf 's' > "$repository/t/c/1/c-1.jar.sha1"
    printf 'm' > "$repository/t/c/maven-metadata-here.xml"
    printf 'n' > "$repository/t/c/resolver-status.properties.txt"
    printf 'n' > "$repository/t/d/1/notes.tmp"
    printf 'n' > "$repository/t/d/1/d-1.jar.1notes.tmp"
    if [ "$downloaded" = true ]; then
        printf 'a' > "$repository/t/a/1/a-1.jar"
        printf 'a-1.jar>here=\n' > "$repository/t/a/1/_remote.repositories"
        expected="$(saved "$repository")"
    fi
    printf 'e' > "$repository/t/r/1/r-1.pom.lastUpdated"
    printf 'e' > "$repository/t/r/resolver-status.properties"
    printf 'p' > "$repository/t/d/1/d-1.jar.6664302665837099650.tmp"
    printf 'p' > "$repository/t/d/1/d-1.pom.6664302665837099650.tmp.15057215182500849479.tmp"
    dropped=(t/r/1/r-1.pom.lastUpdated t/r/resolver-status.properties
        t/d/1/d-1.jar.6664302665837099650.tmp t/d/1/d-1.pom.6664302665837099650.tmp.15057215182500849479.tmp)
    kept="$(listing "$repository" "${dropped[@]}")"
    decides "$name" "$expected" "$record"
    if grep -q 'no _remote.repositories written' "$record.said"; then
        fail "$name: warned of the jars and poms the restore brought: $(cat "$record.said")"
    fi
    if [ "$(listing "$repository")" != "$kept" ]; then
        fail "$name: kept not what was there but what is dropped: $(cd "$repository" && find . -type f | LC_ALL=C sort)"
    fi
}
each_of false
each_of true

# A list of records longer than a pipe holds (64 KiB on Linux), as a cold cache leaves: it is
# written whole wherever it goes, and what to save is still said. What a pipe holds is bytes, so
# 300 records of about 900 bytes each, under one long directory, are as long as 5000 of the
# repository's and cost a twentieth of the files.
recorded "$scratch/many"
long="$(printf 'x%.0s' {1..200})"
deep="$scratch/many/$long/$long/$long/$long"
mkdir -p "$deep/"{1..300}
touch "$deep/"{1..300}/_remote.repositories
decides "a list of records longer than a pipe holds" "$(saved "$scratch/many")"

# The repository made here.
mkdir "$scratch/served"
python3 -I -B "$here/repository-that-fails.py" "$scratch/served" &
server=$!
# Each wait lasts as long as what it waits for takes, which a runner's first Python or JVM can take
# seconds to, and no longer than that is running: what ends it is a process that stopped, never a
# count of tries.
while [ ! -f "$scratch/served/port" ] && kill -0 "$server" 2>/dev/null; do
    sleep 0.02
done
if [ ! -f "$scratch/served/port" ]; then
    echo "the repository made here stopped before it listened" >&2
    exit 1
fi
url="http://127.0.0.1:$(cat "$scratch/served/port")/"

# What a resolution is of: the artifacts of group `t` named after <case>, each `<artifact>:<version>`,
# in the order written.
project() {
    local case="$1" coordinates artifact version extensions="" deps=""
    shift
    mkdir -p "$case/project"
    for coordinates in "$@"; do
        artifact="${coordinates%%:*}"
        version="${coordinates#*:}"
        extensions="$extensions<extension><groupId>t</groupId><artifactId>$artifact</artifactId><version>$version</version></extension>"
        deps="$deps t/$artifact {:mvn/version \"$version\"}"
    done
    case "$resolver" in
        maven)
            # Build extensions, which Maven resolves one after another, in the order written, before
            # any plugin, so that it asks the repository for them and for nothing else.
            printf '<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>p</artifactId><version>1</version><packaging>pom</packaging><build><extensions>%s</extensions></build></project>\n' \
                "$extensions" > "$case/project/pom.xml"
            ;;
        clojure)
            # Clojure itself is taken from a directory of nothing, so that the repository made here is
            # asked for these alone.
            printf '{:paths [] :deps {org.clojure/clojure {:local/root "%s"}%s} :mvn/local-repo "%s" :mvn/repos {"central" {:url "%s" :snapshots {:enabled true}} "clojars" nil}}\n' \
                "$scratch/no-clojure" "$deps" "$case/local" "$url" > "$case/project/deps.edn"
            ;;
    esac
}
mkdir -p "$scratch/no-clojure" "$scratch/clojure-config" "$scratch/home"
printf '{:paths []}\n' > "$scratch/no-clojure/deps.edn"
# Central replaced by the repository made here, for plugins too, as Maven asks it for an extension;
# with snapshots, as a repository a job resolves a snapshot from has them.
printf '<settings><profiles><profile><id>here</id><repositories><repository><id>central</id><url>%s</url><snapshots><enabled>true</enabled></snapshots></repository></repositories><pluginRepositories><pluginRepository><id>central</id><url>%s</url><snapshots><enabled>true</enabled></snapshots></pluginRepository></pluginRepositories></profile></profiles><activeProfiles><activeProfile>here</activeProfile></activeProfiles></settings>\n' \
    "$url" "$url" > "$scratch/settings.xml"

# Where the resolver of <case> keeps what it downloads: Maven, as the workflows run it, in a split
# repository's `cached`; the Clojure CLI in the whole of it.
cached() {
    case "$resolver" in
        maven) printf '%s/local/cached' "$1" ;;
        clojure) printf '%s/local' "$1" ;;
    esac
}

# What is on the command line of the JVM that resolves for <case>, and on no other's.
marker() {
    case "$resolver" in
        maven) printf -- '-Dmaven.repo.local=%s/local' "$1" ;;
        clojure) printf -- '-Dverify.case=%s' "$1" ;;
    esac
}

# The resolver, as the workflows run it, resolving <case>, saying what it did in <log>; on a JVM
# that compiles little and starts sooner, which what the resolver writes does not depend on. Neither
# retries a refusal, which it would only repeat, later: the setting is named one way by the resolver
# of Maven 3.9 and another by that of 3.10, which each may have, and each ignores the other's. The
# Clojure CLI reads no configuration of this machine's: not the user's deps, nor
# Maven's settings, which it would otherwise read from the home directory; and is let resolve from a
# repository it reaches over http, which it refuses unless told, as the one made here is. Run in the background
# only: the shell that runs it there becomes the resolver's launcher, so that $! is that.
no_retry="-Daether.connector.http.retryHandler.count=0 -Daether.transport.http.retryHandler.count=0"
resolve() {
    local case="$1" log="$2"
    case "$resolver" in
        maven)
            MAVEN_OPTS="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC" exec mvn -B -s "$scratch/settings.xml" \
                -f "$case/project/pom.xml" "$(marker "$case")" -Daether.enhancedLocalRepository.split=true \
                -Daether.remoteRepositoryFilter.prefixes=false $no_retry validate > "$log" 2>&1
            ;;
        clojure)
            cd "$case/project"
            CLJ_CONFIG="$scratch/clojure-config" CLOJURE_CLI_ALLOW_HTTP_REPO=true \
                CLJ_JVM_OPTS="-XX:TieredStopAtLevel=1 -Duser.home=$scratch/home $no_retry $(marker "$case")" \
                exec clojure -Srepro -Sforce -Spath > "$log" 2>&1
            ;;
    esac
}

# Each record of a failure a resolver may keep, by <case>: the artifacts it resolves, `a` first and
# the failing one last; and the failure the repository answers it with, as the repository writes
# it. Whether the resolver also remembers the failure is its own: it records one of an artifact only
# where the session's error policy caches it, which Maven's does of an artifact not there and the
# Clojure CLI's does not, and one of metadata whatever the policy (DefaultArtifactResolver,
# DefaultMetadataResolver). A refusal (429) is kept in the same file as an absence where it is kept
# at all, so it asks nothing of to-save.sh that these do not. The artifact missing is a jar whose
# pom is there, so that the failure comes where the resolver downloads jars, as both do `a`'s.
failing=(missing unlisted)
artifacts_of() {
    case "$1" in
        missing) echo "a:1 n:1" ;;
        unlisted) echo "a:1 s:1-SNAPSHOT" ;;
        killed) echo "a:1 d:1" ;;
    esac
}
failure_of() {
    case "$1" in
        missing) echo '404 t/n/1/n-1.jar' ;;
        unlisted) echo '404 t/s/1-SNAPSHOT/maven-metadata.xml' ;;
    esac
}
held_of() {
    case "$1" in
        missing) echo n ;;
        unlisted) echo s ;;
    esac
}

# Whether the resolver of <case> has a download of `a` completed: a file of it recorded as
# downloaded, its pom where the resolver reads poms first, as the Clojure CLI does, its jar too where
# it resolves one artifact after another, as Maven does; and every file of it recorded is there.
has_a() {
    local directory file recorded
    directory="$(cached "$1")/t/a/1"
    recorded="$(sed -n 's/^\(a-1\.[^>]*\)>.*/\1/p' "$directory/_remote.repositories" 2>/dev/null)" || return 1
    [ -n "$recorded" ] || return 1
    while IFS= read -r file; do
        [ -f "$directory/$file" ] || return 1
    done <<< "$recorded"
}

# The file the repository serves that <file>, a path under a local repository, stands for, or "":
# the file of the same path; or, of a snapshot, the one build there is, which the resolver keeps
# under the name the version is written by as well (`s-1-SNAPSHOT.jar` for
# `s-1-20260101.000000-1.jar`); or, of metadata, the repository's metadata, which the resolver keeps
# under the id of the repository it came from (`maven-metadata-central.xml`).
served_as() {
    local file="$1" directory name builds
    directory="${1%/*}"
    name="${1##*/}"
    if [ -f "$scratch/served/served/$file" ]; then
        echo "$file"
    elif [[ "$name" =~ ^maven-metadata-[A-Za-z0-9._-]+(\.xml(\.sha1)?)$ ]]; then
        if [ -f "$scratch/served/served/$directory/maven-metadata${BASH_REMATCH[1]}" ]; then
            echo "$directory/maven-metadata${BASH_REMATCH[1]}"
        fi
    elif [[ "$name" == *-SNAPSHOT.* ]]; then
        builds="$(cd "$scratch/served/served/$directory" 2>/dev/null \
            && find . -maxdepth 1 -type f -name "${name%%SNAPSHOT.*}*.${name#*-SNAPSHOT.}" ! -name '*-SNAPSHOT.*')" || builds=""
        if [ -n "$builds" ] && [ "$(printf '%s\n' "$builds" | wc -l)" -eq 1 ]; then
            echo "$directory/${builds#./}"
        fi
    fi
}

# Whether <file>, a name the resolver writes, is one of its own records, which stand for no file the
# repository serves, <when>: `carried`, in what a cache carries to the next job, where the one record
# kept is that an artifact came from a repository; `resolved`, in what a resolution left, where the
# resolver writes its records of asking besides.
own_record() {
    case "${1##*/}" in
        _remote.repositories) return 0 ;;
        resolver-status.properties | *.lastUpdated) [ "$2" = resolved ] ;;
        *) return 1 ;;
    esac
}

# Whether each file of <repository>, of <name>, <when> (as own_record reads it), wherever in it, is
# the file the repository serves that it stands for, as served_as says, or a record of the
# resolver's own. A repository that is not there holds nothing to ask, and is a failure.
stands_for_what_is_served() {
    local name="$1" repository="$2" when="$3" file served
    if [ ! -d "$repository" ]; then
        fail "$name: $when no repository: $repository is not there"
        return
    fi
    (cd "$repository" && find . -type f) > "$scratch/kept-$name-$when"
    while IFS= read -r file; do
        file="${file#./}"
        if own_record "$file" "$when"; then
            continue
        fi
        served="$(served_as "$file")"
        if [ -z "$served" ]; then
            fail "$name: $when $file, which stands for no file the repository serves"
        elif ! cmp -s "$scratch/served/served/$served" "$repository/$file"; then
            fail "$name: $when $file, which is not $served as the repository serves it"
        fi
    done < "$scratch/kept-$name-$when"
}

# Whether <repository>, the one <name> resolved again into, holds what the repository serves, and
# the jar of each artifact <name> resolves.
holds_what_is_served() {
    local name="$1" repository="$2" served coordinates
    stands_for_what_is_served "$name" "$repository" resolved
    for coordinates in $(artifacts_of "$name"); do
        for served in $(cd "$scratch/served/served" && find "t/${coordinates%%:*}/${coordinates#*:}" -type f -name '*.jar'); do
            if [ ! -f "$repository/$served" ]; then
                fail "$name: resolved again, and $served is not kept"
            fi
        done
    done
}

# What <case> starts from, kept apart, as a restore leaves it: what the next job starts from where
# this one saves nothing.
restored() {
    mkdir -p "$(cached "$1")"
    cp -R "$(cached "$1")" "$1/restored"
}

for name in "${failing[@]}"; do
    case="$scratch/$name"
    # shellcheck disable=SC2046
    project "$case" $(artifacts_of "$name")
    restored "$case"
    recorded_now "$(cached "$case")" "$case/record"
    resolve "$case" "$case/first.log" &
    running+=("$!")
    echo "$!" > "$case/pid"
done

# Into a repository restored with d's pom alone: d's pom as a restore leaves it, with the time it was
# saved at and the resolver's record that it came from the repository it is resolved from
# (`central`); then the restore's record. `a` is downloaded whole, and d's jar is begun and never
# ended, so that what a step's timeout leaves is a download completed beside one cut short.
killed="$scratch/killed"
# shellcheck disable=SC2046
project "$killed" $(artifacts_of killed)
mkdir -p "$(cached "$killed")/t/d/1"
cp "$scratch/served/served/t/d/1/d-1.pom" "$(cached "$killed")/t/d/1/d-1.pom"
printf 'd-1.pom>central=\n' > "$(cached "$killed")/t/d/1/_remote.repositories"
touch -t 200001010000 "$(cached "$killed")/t/d/1/d-1.pom" "$(cached "$killed")/t/d/1/_remote.repositories"
restored "$killed"
recorded_now "$(cached "$killed")" "$killed/record"
resolve "$killed" "$killed/first.log" &
echo "$!" > "$killed/pid"
running+=("$(cat "$killed/pid")")

# Each failure answered once a download of `a` is completed, so that each run fails after one did
# and its repository is saved with what the failure left.
for name in "${failing[@]}"; do
    case="$scratch/$name"
    while ! has_a "$case" && kill -0 "$(cat "$case/pid")" 2>/dev/null; do
        sleep 0.02
    done
    touch "$scratch/served/go-$(held_of "$name")"
done

# Until `a` is in and part of d's jar is in the file the download writes, which is the middle of
# the download.
begun=""
while { [ -z "$begun" ] || ! has_a "$killed"; } && kill -0 "$(cat "$killed/pid")" 2>/dev/null; do
    sleep 0.02
    begun="$(find "$(cached "$killed")" -type f -name 'd-1.jar.*.tmp' -size +0c 2>/dev/null)" || begun=""
done
pkill -9 -f -- "$(marker "$killed")( |$)" 2>/dev/null || true
wait "$(cat "$killed/pid")" 2>/dev/null || true
if pgrep -f -- "$(marker "$killed")( |$)" > /dev/null; then
    fail "$resolver outlived its kill, so what it leaves is not what a killed download leaves"
elif [ -z "$begun" ] || ! has_a "$killed"; then
    fail "$resolver ended before it had a and began d's jar: $(tail -n 20 "$killed/first.log")"
else
    decides "killed" "$(saved "$(cached "$killed")")" "$killed/record"
    if [ -n "$(find "$(cached "$killed")" -name '*.tmp')" ] || [ -e "$(cached "$killed")/t/d/1/d-1.jar" ]; then
        fail "killed: what was cut short is kept: $(ls -R "$(cached "$killed")/t")"
    fi
    if [ -n "$(find "$(cached "$killed")/t/d" -name '_remote.repositories' -newer "$killed/record")" ]; then
        fail "killed: d's pom, restored, is recorded again, so a job that downloaded nothing would save"
    fi
fi

for name in "${failing[@]}"; do
    case="$scratch/$name"
    if wait "$(cat "$case/pid")"; then
        fail "$name: $resolver passed where it failed to resolve: $(tail -n 20 "$case/first.log")"
    elif ! grep -qxF "$(failure_of "$name")" "$scratch/served/failed" 2>/dev/null; then
        fail "$name: the repository did not fail $resolver as the case has it: $(cat "$scratch/served/failed" 2>/dev/null) $(tail -n 20 "$case/first.log")"
    elif ! has_a "$case"; then
        fail "$name: $resolver failed before a download of a completed: $(tail -n 20 "$case/first.log")"
    else
        decides "$name" "$(saved "$(cached "$case")")" "$case/record"
    fi
done
running=()

# What the next job starts from, as a cache service gives it: what this one saved, where to-save.sh
# said to save it when it ran once above, and otherwise what this one restored; in a repository of
# that alone. What it carries is asked before anything resolves into it, so that no resolution after
# can put right what was carried.
for name in "${failing[@]}" killed; do
    case="$scratch/$name"
    decided=""
    if [ -f "$case/record.decided" ]; then
        decided="$(cat "$case/record.decided")"
    fi
    if grep -qx 'any=true' <<< "$decided"; then
        mv "$(cached "$case")" "$case/next"
    else
        mv "$case/restored" "$case/next"
    fi
    rm -rf "$case/local"
    mkdir -p "$(dirname "$(cached "$case")")"
    mv "$case/next" "$(cached "$case")"
    stands_for_what_is_served "$name" "$(cached "$case")" carried
    if ! has_a "$case"; then
        fail "$name: the next job starts without a, which this one downloaded and saved"
    fi
done

# The repository is put right, at the same address, and each resolves again from that.
touch "$scratch/served/healed"
for name in "${failing[@]}" killed; do
    case="$scratch/$name"
    resolve "$case" "$case/again.log" &
    running+=("$!")
    echo "$!" > "$case/pid"
done
for name in "${failing[@]}" killed; do
    case="$scratch/$name"
    if ! wait "$(cat "$case/pid")"; then
        fail "$name: what was carried hindered resolving again from a repository put right: $(tail -n 20 "$case/again.log")"
        continue
    fi
    holds_what_is_served "$name" "$(cached "$case")"
done
running=()

if [ "$failures" -ne 0 ]; then
    echo "$failures of what to-save.sh decides did not answer as it has to" >&2
    exit 1
fi
echo "a Maven repository is saved for what $resolver downloaded, and keeps nothing that hinders resolving again"
