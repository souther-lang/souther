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
#   - a new jar with no record written is no download, and is warned of;
#   - a download completed, failures recorded (`.lastUpdated` beside an artifact,
#     `resolver-status.properties` beside metadata) and a download cut short (`<file>.<digits>.tmp`,
#     nested as the resolver nests it), each there or not, in all eight ways: the repository is
#     saved where a download completed, and what is kept is every file that was there but the
#     failures and what was cut short, each as it was, a file named near them included;
#   - a list of records longer than a pipe holds, as a cold cache leaves, is read whole and the
#     repository is saved.
#
# Then of repositories the resolver writes, resolving from a repository made here
# (repository-that-fails.py, beside this) and from nothing else, at once, one for each way a
# resolution fails: an artifact not there (404), one refused with 429, as Central refuses, metadata
# not there and metadata refused, each after one artifact is downloaded whole; and one killed, as a
# step's timeout kills it, in the middle of the download of a jar whose pom was restored. Each run's
# record of the restore is written just before it starts, as the restore writes it, and not set in
# the past. Each is first seen to have failed as the repository failed it, so that what follows is
# about that failure. Then to-save.sh decides of each, and of each run
# killed nothing is saved, of what it wrote nothing is kept, and the pom it found where the record
# says is not recorded again; and of Maven, which resolves one artifact after another, each run
# that downloaded one whole before it failed saves it, under the key and the path the restore
# recorded.
#
# What a cache is for is then asked of each, which is what the names above stand in for: the
# repository heals, at the same address, and the resolver, given what to-save.sh left, resolves
# again and does, and every file it keeps of an artifact is the file the repository serves. A cache
# that hindered a resolution, against the one there would be without it, fails here whatever the
# file that did it is called.
set -euo pipefail

if [ "$#" -ne 1 ] || { [ "$1" != maven ] && [ "$1" != clojure ]; }; then
    echo "usage: verify.sh maven|clojure" >&2
    exit 2
fi
resolver="$1"

here="$(cd "$(dirname "$0")" && pwd)"
to_save="$here/to-save.sh"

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

# The restore's record of <repository>, in <record>, written now, as the restore writes it just
# before the build: what the resolver writes after is newer by as little as the machine makes it,
# and the file system's times have to tell that apart.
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
# or not whatever the others are: a download completed, which is saved; failures recorded, of an
# artifact and of metadata, and a download cut short, nested as the resolver nests it, which are
# dropped. Each of the eight answers both: it saves where a download completed and only there, and
# what it keeps is every file that was there but those, each as it was. That is said of each file by
# its name here and not by a pattern of what to-save.sh drops, and every repository holds what is to
# be kept beside them: what the restore brought, with its record and a checksum, metadata, and
# files named near what is dropped.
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
    printf 'n' > "$repository/t/c/resolver-status.properties.txt"
    printf 'n' > "$repository/t/d/1/notes.tmp"
    printf 'n' > "$repository/t/d/1/d-1.jar.1notes.tmp"
    if [ "$downloaded" = true ]; then
        printf 'a' > "$repository/t/a/1/a-1.jar"
        printf 'a-1.jar>here=\n' > "$repository/t/a/1/_remote.repositories"
        expected="$(saved "$repository")"
    fi
    if [ "$refused" = true ]; then
        printf 'e' > "$repository/t/r/1/r-1.pom.lastUpdated"
        printf 'e' > "$repository/t/r/resolver-status.properties"
        dropped+=(t/r/1/r-1.pom.lastUpdated t/r/resolver-status.properties)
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

# Each way a resolution fails, by <case>: the artifacts it resolves, the failing one last; and the
# failure the repository answers it with, as the repository writes it. Whether the resolver also
# remembers the failure is its own: it records one of an artifact only where the session's error
# policy caches it, which Maven's does of an artifact not there and the Clojure CLI's does not, and
# one of metadata whatever the policy (DefaultArtifactResolver, DefaultMetadataResolver).
failing=(missing refused unlisted unanswered)
artifacts_of() {
    case "$1" in
        missing) echo "a:1 n:1" ;;
        refused) echo "a:1 r:1" ;;
        unlisted) echo "a:1 s:1-SNAPSHOT" ;;
        unanswered) echo "a:1 m:1-SNAPSHOT" ;;
    esac
}
failure_of() {
    case "$1" in
        missing) echo '404 t/n/1/n-1.pom' ;;
        refused) echo '429 t/r/1/r-1.pom' ;;
        unlisted) echo '404 t/s/1-SNAPSHOT/maven-metadata.xml' ;;
        unanswered) echo '429 t/m/1-SNAPSHOT/maven-metadata.xml' ;;
    esac
}

for name in "${failing[@]}"; do
    case="$scratch/$name"
    # shellcheck disable=SC2046
    project "$case" $(artifacts_of "$name")
    recorded_now "$(cached "$case")" "$case/record"
    resolve "$case" "$case/first.log" &
    running+=("$!")
    echo "$!" > "$case/pid"
done

# Into a repository restored with d's pom alone: d's pom as a restore leaves it, with the time it was
# saved at and the resolver's record that it came from the repository it is resolved from
# (`central`); then the restore's record.
killed="$scratch/killed"
project "$killed" d:1
mkdir -p "$(cached "$killed")/t/d/1"
cp "$scratch/served/served/t/d/1/d-1.pom" "$(cached "$killed")/t/d/1/d-1.pom"
printf 'd-1.pom>central=\n' > "$(cached "$killed")/t/d/1/_remote.repositories"
touch -t 200001010000 "$(cached "$killed")/t/d/1/d-1.pom" "$(cached "$killed")/t/d/1/_remote.repositories"
recorded_now "$(cached "$killed")" "$killed/record"
resolve "$killed" "$killed/first.log" &
resolving=$!
running+=("$resolving")
# Until part of d's jar is in the file the download writes, which is the middle of the download.
begun=""
while [ -z "$begun" ] && kill -0 "$resolving" 2>/dev/null; do
    sleep 0.02
    begun="$(find "$(cached "$killed")" -type f -name 'd-1.jar.*.tmp' -size +0c 2>/dev/null)" || begun=""
done
pkill -9 -f -- "$(marker "$killed")( |$)" 2>/dev/null || true
wait "$resolving" 2>/dev/null || true
if pgrep -f -- "$(marker "$killed")( |$)" > /dev/null; then
    fail "$resolver outlived its kill, so what it leaves is not what a killed download leaves"
elif [ -z "$begun" ]; then
    fail "$resolver ended before it began d's jar: $(tail -n 20 "$killed/first.log")"
else
    decides "a download killed, of a jar whose pom was restored" "" "$killed/record"
    if [ -n "$(find "$(cached "$killed")" -name '*.tmp')" ] || [ -e "$(cached "$killed")/t/d/1/d-1.jar" ]; then
        fail "a download killed: what it wrote is kept: $(ls -R "$(cached "$killed")/t")"
    fi
    if [ -n "$(find "$(cached "$killed")/t/d" -name '_remote.repositories' -newer "$killed/record")" ]; then
        fail "a pom restored, then its jar killed: recorded again, so a job that resolved nothing would save"
    fi
fi

for name in "${failing[@]}"; do
    case="$scratch/$name"
    if wait "$(cat "$case/pid")"; then
        fail "$name: $resolver passed where it failed to resolve: $(tail -n 20 "$case/first.log")"
        continue
    fi
    if ! grep -qxF "$(failure_of "$name")" "$scratch/served/failed" 2>/dev/null; then
        fail "$name: the repository did not fail $resolver as the case has it: $(cat "$scratch/served/failed" 2>/dev/null) $(tail -n 20 "$case/first.log")"
    elif [ "$resolver" = maven ]; then
        decides "$name, after a download completed" "$(saved "$(cached "$case")")" "$case/record"
    elif ! "$to_save" "$case/record" > /dev/null 2> "$scratch/said"; then
        fail "$name: to-save.sh ended badly: $(cat "$scratch/said")"
    fi
done
running=()

# The repository is put right, at the same address, and each resolves again from what is left.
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
        fail "$name: what was kept hindered resolving again from a repository put right: $(tail -n 20 "$case/again.log")"
        continue
    fi
    # Every file the repository serves that the resolver kept is what it serves, and each artifact
    # resolved has a jar kept.
    (cd "$scratch/served/served" && find . -type f) | while IFS= read -r file; do
        if [ -f "$(cached "$case")/$file" ] && ! cmp -s "$scratch/served/served/$file" "$(cached "$case")/$file"; then
            echo "FAIL: $name: $file is not what the repository serves" >&2
            echo changed >> "$scratch/changed"
        fi
    done
    for coordinates in $(if [ "$name" = killed ]; then echo d:1; else artifacts_of "$name"; fi); do
        if [ -z "$(find "$(cached "$case")/t/${coordinates%%:*}" -name '*.jar' 2>/dev/null)" ]; then
            fail "$name: resolved again, and no jar of ${coordinates%%:*} is kept"
        fi
    done
done
running=()
if [ -f "$scratch/changed" ]; then
    failures=$((failures + $(wc -l < "$scratch/changed")))
fi

if [ "$failures" -ne 0 ]; then
    echo "$failures of what to-save.sh decides did not answer as it has to" >&2
    exit 1
fi
echo "a Maven repository is saved for what $resolver downloaded, and keeps nothing that hinders resolving again"
