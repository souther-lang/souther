#!/usr/bin/env bash
# Writes the Linux packages of the command line into souther-cli/target/linux:
#
#   souther_<version>-1_all.deb               for Debian and Ubuntu, over openjdk-25-jdk-headless
#   souther-<version>-1-any.pkg.tar.zst       for Arch Linux, over jdk25-openjdk
#
# Both are written by nfpm from packaging/linux/nfpm.yaml, which says what each holds. Run it after
# `mvn package` has written the launcher, with nfpm on PATH:
#
#   mvn -B -DskipTests package
#   bin/package-linux.sh

set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"

jar=souther-cli/target/souther.jar
for file in "$jar" souther-cli/target/souther; do
    if [ ! -f "$file" ]; then
        echo "$file is missing: package the reactor first" >&2
        exit 1
    fi
done

# The build stamps the version into the jar, and asking the jar is asking the thing being packaged:
# a version read from anywhere else is a second answer that can differ from this one.
stamp="$(unzip -p "$jar" META-INF/maven/org.souther-lang/souther-cli/pom.properties)"
version="$(printf '%s\n' "$stamp" | sed -n 's/^version=//p' | tr -d '\r')"
if [ -z "$version" ]; then
    echo "$jar states no version" >&2
    exit 1
fi
echo "packaging souther $version"

out=souther-cli/target/linux
rm -rf "$out"
mkdir -p "$out"

# A Maven version that is not a final release carries a qualifier after a hyphen, and neither
# packager reads a hyphen in a version the way Maven means it: Debian takes it as the start of the
# package's own revision, and Arch Linux refuses it. Each is given the spelling that sorts the
# qualified version below the final release of the same number: Debian puts a tilde before the
# qualifier, and Arch Linux sorts a version ending in letters below the same version without them.
# A hyphen inside the qualifier is a separator there as anywhere, and is given as a dot.
tilde='~'
debian="${version/-/$tilde}"
debian="${debian//-/.}"
arch="${version/-/}"
arch="${arch//-/.}"

SOUTHER_VERSION="$debian" nfpm package \
    --config packaging/linux/nfpm.yaml --packager deb --target "$out/"
SOUTHER_VERSION="$arch" nfpm package \
    --config packaging/linux/nfpm.yaml --packager archlinux --target "$out/"
