#!/usr/bin/env bash
# Gives Maven Central the bundle a release built: the workflow artifact `central-bundle` of
# release.yml, downloaded with `gh run download <run> -n central-bundle -D <directory>`. Run by hand
# on the owner's machine, never by CI: it signs with the owner's key, and gpg asks for its passphrase
# on the terminal.
#
# The bundle is what the tagged build wrote after its tests passed, so it is published as it was
# built and not rebuilt here: a second build is a second set of jars, and nothing would say they are
# the ones that were tested. What this adds is what Central requires and the workflow cannot hold, a
# signature beside every file, and any checksum the build did not write. A checksum the build did
# write is held to the file it is of, so a download that changed a file is refused before anything
# is signed.
#
# It refuses a bundle that does not hold exactly one version of this repository's artifacts, and a
# snapshot. It refuses one `gh attestation verify` does not find attested as built by release.yml
# on the tag of its version, and one whose digest is not the one the release records beside its
# assets. It refuses one that is not every file the tag's poms publish
# (bin/RequireCentralBundle.java, the check the workflow made before it kept the bundle). It works
# on a copy, so the downloaded bundle is left as it was and can be given to it again.
#
# The upload is to the Central Portal's Publisher API, as the user token of the server `central` in
# ~/.m2/settings.xml, the server the build's publishing plugin names. The token goes to curl on its
# standard input and nowhere else: it is not printed, not written to a file, and not on a command
# line. With `--rehearse` it does everything but the upload and leaves the signed bundle in the
# current directory, for trying the script with a keyring of no consequence (GNUPGHOME). A
# rehearsal may add `--untagged` for a bundle no tag built, which is what the release workflow
# rehearses on a pull request: the attestation and the release's record are not asked, and the
# poms are this checkout's. Nothing is uploaded without both.
#
# By itself it waits until the Portal says the deployment is published or has failed. With
# `--submit` it does not wait: once the Portal has taken the upload it runs the program
# SOUTHER_AFTER_UPLOAD names with the deployment's id, and ends. `--state <deployment>` asks the
# Portal how that deployment is and prints the one word it answers (PENDING, VALIDATING, VALIDATED,
# PUBLISHING, PUBLISHED or FAILED). bin/release-step uses both, so that what it waits for has a
# limit and an upload it was interrupted in can be gone on with.
#
# SOUTHER_BEFORE_UPLOAD names a program to run just before the upload; see where it is run.
#
# usage: bin/publish-to-central.sh [--rehearse [--untagged] | --submit] <central-bundle.zip>
#        bin/publish-to-central.sh --state <deployment>
set -euo pipefail

api="https://central.sonatype.com/api/v1/publisher"
group_path="org/souther-lang"
here="$(cd "$(dirname "$0")" && pwd)"
top="$(cd "$here/.." && pwd)"

usage() {
    echo "usage: $0 [--rehearse [--untagged] | --submit] <central-bundle.zip>" >&2
    echo "       $0 --state <deployment>" >&2
    exit 2
}

# The user token, as the Portal takes it: base64 of username:password, the pair Maven's settings
# hold for the server.
read_token() {
    local settings="$HOME/.m2/settings.xml" username password
    if [ ! -f "$settings" ]; then
        echo "no $settings, which holds the token of the server central" >&2
        exit 1
    fi
    username="$(server_field "$settings" username)"
    password="$(server_field "$settings" password)"
    if [ -z "$username" ] || [ -z "$password" ]; then
        echo "$settings has no username and password for the server central" >&2
        exit 1
    fi
    case "$password" in
        \{*\} | *'${'*)
            echo "the password of the server central in $settings is encrypted or interpolated, and this reads it only as written" >&2
            exit 1
            ;;
    esac
    token="$(printf '%s:%s' "$username" "$password" | base64 | tr -d '\n')"
}
# The text of <field> of the server central in the settings <file>, read as XML, or nothing. A file
# that is not XML is refused.
server_field() {
    python3 -I -c '
import sys
import xml.etree.ElementTree as tree

def local(element):
    return element.tag.rsplit("}", 1)[-1]

try:
    settings = tree.parse(sys.argv[1]).getroot()
except tree.ParseError:
    sys.exit(1)
for servers in (child for child in settings if local(child) == "servers"):
    for server in (child for child in servers if local(child) == "server"):
        fields = {local(child): (child.text or "").strip() for child in server}
        if fields.get("id") == "central":
            print(fields.get(sys.argv[2], ""))
            sys.exit(0)
' "$1" "$2" || { echo "$1 is not XML this can read" >&2; exit 1; }
}

# Runs <command> for at most <seconds>, and ends it then, whatever it does with signals.
# bin/limited.pl says how.
limited() {
    perl "$here/limited.pl" "$@"
}

# curl reads the header from its standard input (-K -), so the token is on no command line. Every
# request has a limit, given first: a Portal that never answers would otherwise hold a wait past
# every limit it has.
central() {
    local limit="$1"
    shift
    printf 'header = "Authorization: Bearer %s"\n' "$token" \
        | curl -q --silent --show-error --fail-with-body --connect-timeout 30 --max-time "$limit" -K - "$@"
}

# The state a status answer of the Portal says, or nothing.
state_of() {
    printf '%s' "$1" | sed -nE 's/.*"deploymentState"[[:space:]]*:[[:space:]]*"([A-Z]+)".*/\1/p'
}

if [ "${1:-}" = --state ]; then
    if [ "$#" -ne 2 ]; then
        usage
    fi
    if [[ ! "$2" =~ ^[A-Za-z0-9-]+$ ]]; then
        echo "$2 is not the id of a deployment" >&2
        exit 2
    fi
    read_token
    if ! status="$(central 60 -X POST "$api/status?id=$2")"; then
        echo "the Portal did not say how deployment $2 is: ${status:-it said nothing}" >&2
        exit 1
    fi
    state="$(state_of "$status")"
    if [ -z "$state" ]; then
        echo "the Portal said no state of deployment $2: $status" >&2
        exit 1
    fi
    printf '%s\n' "$state"
    exit 0
fi

rehearse=false
untagged=false
submit=false
while [ "$#" -gt 1 ]; do
    case "$1" in
        --rehearse) rehearse=true ;;
        --untagged) untagged=true ;;
        --submit) submit=true ;;
        *) break ;;
    esac
    shift
done
if [ "$#" -ne 1 ]; then
    usage
fi
if [ "$untagged" = true ] && [ "$rehearse" = false ]; then
    echo "--untagged is for a rehearsal: a bundle is uploaded only as the one its tag's release records" >&2
    exit 2
fi
if [ "$submit" = true ] && [ "$rehearse" = true ]; then
    usage
fi
given="$1"
if [ ! -f "$given" ]; then
    echo "no file $given: give the central-bundle.zip the artifact central-bundle was downloaded as" >&2
    exit 1
fi

scratch="$(mktemp -d "${TMPDIR:-/tmp}/souther-central.XXXXXX")"
trap 'rm -rf "$scratch"' EXIT
staging="$scratch/staging"
mkdir "$staging"
unzip -q "$given" -d "$staging"

if [ ! -d "$staging/$group_path" ]; then
    echo "$given holds no $group_path" >&2
    exit 1
fi
other="$(cd "$staging" && find . -mindepth 1 -maxdepth 2 ! -path './org' ! -path "./$group_path")"
other="${other%%$'\n'*}"
if [ -n "$other" ]; then
    echo "$given holds $other, which is not of $group_path" >&2
    exit 1
fi

# One version, the release's: every artifact of the group at it, and nothing at any other.
versions="$(cd "$staging/$group_path" && find . -mindepth 2 -maxdepth 2 -type d | sed 's#^\./[^/]*/##' | sort -u)"
if [ -z "$versions" ]; then
    echo "$given holds no version of anything" >&2
    exit 1
fi
if [ "$(printf '%s\n' "$versions" | wc -l | tr -d ' ')" -ne 1 ]; then
    echo "$given holds more than one version, and a release is one:" >&2
    printf '  %s\n' $versions >&2
    exit 1
fi
version="$versions"
case "$version" in
    *-SNAPSHOT)
        echo "$version is a snapshot, which Maven Central does not take: a release is built from a v<version> tag" >&2
        exit 1
        ;;
esac
# Which bundle of the tag is the release's. The checks of the bundle's contents say it is a release,
# not that it is the one the tag built: a bundle built anywhere else, from any commit, passes them.
# The release workflow attests the bundle it built on the tag, which holds it to that workflow, on
# that tag; and the job that attached the release's assets wrote the bundle's digest beside them,
# which holds it to the one run whose assets the release carries, of however many ran on the tag.
if [ "$untagged" = false ]; then
    if ! said="$(limited 300 gh attestation verify "$given" --repo souther-lang/souther \
            --signer-workflow souther-lang/souther/.github/workflows/release.yml \
            --source-ref "refs/tags/v$version" 2>&1)"; then
        echo "gh attestation verify did not find $given attested as the bundle release.yml built on v$version, or could not ask:" >&2
        printf '%s\n' "$said" >&2
        exit 1
    fi
    echo "attested: built by release.yml on v$version"
    mkdir "$scratch/record"
    if ! said="$(limited 300 gh release download "v$version" --repo souther-lang/souther \
            -p central-bundle.zip.sha256 -D "$scratch/record" 2>&1)"; then
        echo "the record of the bundle of the release v$version was not downloaded:" >&2
        printf '%s\n' "$said" >&2
        exit 1
    fi
    recorded="$(cut -d' ' -f1 < "$scratch/record/central-bundle.zip.sha256")"
    actual="$(openssl dgst -sha256 -r "$given")" || exit 1
    if [ "${actual%% *}" != "$recorded" ]; then
        echo "$given is not the bundle the release v$version records: another run of the tag built it" >&2
        exit 1
    fi
    echo "recorded: the bundle of the run whose assets v$version carries"
fi

# What the release must hold is the reactor's to say, as its tag holds it. The reactor is the one
# bin/reactor.py reads, as bin/release-step reads it for every step before this one: from what git
# stores at the tag, whatever this checkout is at, and not through git archive, which leaves out
# what an attribute says not to export; a rehearsal has no tag, and reads the tree it built. Its
# poms are copied as git stores them, and bin/RequireCentralBundle.java is handed the modules it
# read, so the check walks the reactor this read and no other.
if [ "$untagged" = false ]; then
    if ! git -C "$top" rev-parse -q --verify "refs/tags/v$version" > /dev/null; then
        echo "this clone has no tag v$version: fetch the tags, whose poms say what it publishes" >&2
        exit 1
    fi
    python3 -I "$here/reactor.py" "$top" "v$version" > "$scratch/reactor.read"
    reactor="$scratch/reactor"
    mkdir "$reactor"
    while IFS='|' read -r pom _; do
        mkdir -p "$reactor/$(dirname "$pom")"
        git -C "$top" cat-file blob "v$version:$pom" > "$reactor/$pom"
    done < "$scratch/reactor.read"
else
    python3 -I "$here/reactor.py" --dir "$top" > "$scratch/reactor.read"
    reactor="$top"
fi
modules=()
while IFS='|' read -r pom _; do
    if [ "$pom" != pom.xml ]; then
        modules+=("${pom%/pom.xml}")
    fi
done < "$scratch/reactor.read"
java "$here/RequireCentralBundle.java" "$reactor" "$given" ${modules[@]+"${modules[@]}"}

# What is published, as opposed to what is said about it: the files Central wants a signature and
# checksums beside.
published="$(cd "$staging" && find "$group_path" -type f \
    ! -name '*.md5' ! -name '*.sha1' ! -name '*.sha256' ! -name '*.sha512' ! -name '*.asc' | sort)"

# Signatures are the owner's to make, so any that came with the download are dropped and made again.
find "$staging" -type f -name '*.asc' -delete

# The same on macOS and Linux: openssl prints the digest, a space, and the file.
digest() {
    local said
    said="$(openssl dgst "-$1" -r "$2")" || exit 1
    printf '%s' "${said%% *}"
}

for file in $published; do
    for algorithm in md5 sha1 sha256 sha512; do
        sum="$staging/$file.$algorithm"
        actual="$(digest "$algorithm" "$staging/$file")"
        if [ -f "$sum" ]; then
            recorded="$(tr -d '[:space:]' < "$sum")"
            if [ "$recorded" != "$actual" ]; then
                echo "$file is not the file its $algorithm says it is: download the artifact again" >&2
                exit 1
            fi
        else
            printf '%s' "$actual" > "$sum"
        fi
    done
done

# gpg's own default key unless SOUTHER_GPG_KEY names one.
signer=()
if [ -n "${SOUTHER_GPG_KEY:-}" ]; then
    signer=(--local-user "$SOUTHER_GPG_KEY")
fi
echo "signing the publication of $version with gpg"
for file in $published; do
    gpg --armor --detach-sign ${signer[@]+"${signer[@]}"} --output "$staging/$file.asc" "$staging/$file"
    if ! said="$(gpg --verify "$staging/$file.asc" "$staging/$file" 2>&1)"; then
        echo "the signature gpg wrote for $file does not verify:" >&2
        printf '%s\n' "$said" >&2
        exit 1
    fi
done

bundle="$scratch/souther-$version.zip"
(cd "$staging" && zip -qr "$bundle" "$group_path")

if [ "$rehearse" = true ]; then
    cp "$bundle" .
    echo "rehearsed: the bundle is $(pwd)/$(basename "$bundle"), and nothing was uploaded"
    exit 0
fi

read_token

# What a caller has to know before an upload may have begun, it says in SOUTHER_BEFORE_UPLOAD: a
# program run here, after everything that can fail without uploading, and nothing is uploaded if it
# fails. bin/release-step records there that an upload is starting.
if [ -n "${SOUTHER_BEFORE_UPLOAD:-}" ]; then
    if ! "$SOUTHER_BEFORE_UPLOAD"; then
        echo "$SOUTHER_BEFORE_UPLOAD failed, and nothing was uploaded" >&2
        exit 1
    fi
fi

echo "uploading $(basename "$bundle")"
# What the upload became is said only as far as the answer says it. A success, 201, holds the id of
# the deployment the Portal took it as. A status that says the request was refused as it was made, before anything of
# it was kept, says the Portal did not take it: 400, the request was not one it takes; 401 and 403,
# not as this token; 413, too large; 429, not now. Every other answer, a 502 or 504 that a proxy
# gives for a request the Portal may have taken among them, and no answer at all, a limit reached
# among those, leaves whether it took it unknown, and that is said rather than either.
unknown="so whether the Portal took it is not known: look for souther-$version on https://central.sonatype.com/publishing/deployments"
if ! code="$(printf 'header = "Authorization: Bearer %s"\n' "$token" \
        | curl -q --silent --show-error --connect-timeout 30 --max-time 1800 -K - -o "$scratch/answer" \
            -w '%{http_code}' -X POST -F "bundle=@$bundle" "$api/upload?publishingType=AUTOMATIC&name=souther-$version")"; then
    echo "the upload had no answer, $unknown" >&2
    exit 1
fi
answer="$(cat "$scratch/answer" 2> /dev/null || true)"
case "$code" in
    2??) deployment="$answer" ;;
    400 | 401 | 403 | 413 | 429)
        echo "the Portal did not take the upload ($code): ${answer:-it said nothing}" >&2
        exit 1
        ;;
    *)
        echo "the Portal answered the upload $code (${answer:-it said nothing}), $unknown" >&2
        exit 1
        ;;
esac
echo "deployment: $deployment"

if [ "$submit" = true ]; then
    if [[ ! "$deployment" =~ ^[A-Za-z0-9-]+$ ]]; then
        echo "the Portal took the upload and answered $deployment, which is not the id of a deployment" >&2
        exit 1
    fi
    if [ -n "${SOUTHER_AFTER_UPLOAD:-}" ] && ! "$SOUTHER_AFTER_UPLOAD" "$deployment"; then
        echo "uploaded as deployment $deployment, and $SOUTHER_AFTER_UPLOAD failed" >&2
        exit 1
    fi
    exit 0
fi

# Until Central says it is published or has failed. Interrupting this leaves the deployment going;
# its state is on https://central.sonatype.com/publishing/deployments.
last=""
while true; do
    if ! status="$(central 60 -X POST "$api/status?id=$deployment")"; then
        echo "the Portal did not say how deployment $deployment is: ${status:-it said nothing}" >&2
        exit 1
    fi
    state="$(state_of "$status")"
    if [ -z "$state" ]; then
        echo "the Portal said no state of deployment $deployment: $status" >&2
        exit 1
    fi
    if [ "$state" != "$last" ]; then
        echo "state: $state"
        last="$state"
    fi
    case "$state" in
        PUBLISHED)
            exit 0
            ;;
        FAILED)
            echo "$status" >&2
            exit 1
            ;;
    esac
    sleep 10
done
