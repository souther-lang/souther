#!/usr/bin/env bash
# Writes the Linux packages of the command line into souther-cli/target/linux:
#
#   souther_<version>-1_all.deb               for Debian and Ubuntu
#   souther-<version>-1-any.pkg.tar.zst       for Arch Linux
#
# Both are written by nfpm from packaging/linux/nfpm.yaml, which says what each holds, around the
# launcher and jar a build has already written: this script builds nothing. The release workflow
# runs it on what its build job verified, so the packages carry the same file the release attaches
# as `souther`. Run it with nfpm and jq on PATH:
#
#   mvn -B -DskipTests package
#   bin/package-linux.sh

set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
# shellcheck source=../packaging/linux/versions.sh
. packaging/linux/versions.sh

jar=souther-cli/target/souther.jar
for file in "$jar" souther-cli/target/souther; do
    if [ ! -f "$file" ]; then
        echo "$file is missing: package the reactor first" >&2
        exit 1
    fi
done

# The build stamps the version into the jar, and states there the Java its classes need, in the
# tooling metadata every client reads. Asking the jar is asking the thing being packaged: a value
# read from anywhere else is a second answer that can differ from this one.
stamp="$(unzip -p "$jar" META-INF/maven/org.souther-lang/souther-cli/pom.properties)"
version="$(printf '%s\n' "$stamp" | sed -n 's/^version=//p' | tr -d '\r')"
if [ -z "$version" ]; then
    echo "$jar states no version" >&2
    exit 1
fi
java="$(unzip -p "$jar" META-INF/souther/tooling.json | jq -er '.runtime.java.minimumFeature')"
if ! [[ "$java" =~ ^[0-9]+$ ]]; then
    echo "$jar states no Java it needs: '$java'" >&2
    exit 1
fi
# Spelled before anything is written, each on a line of its own: a substitution that fails inside a
# command's own assignments does not stop the script, and the package would be named with nothing.
debian="$(debian_version "$version")"
arch="$(arch_version "$version")"
echo "packaging souther $version over Java $java"

out=souther-cli/target/linux
rm -rf "$out"
for packager in debian archlinux; do
    mkdir -p "$out/stage/$packager"
    sed "s/@souther.java.minimum@/$java/g" "packaging/linux/$packager/souther" \
        > "$out/stage/$packager/souther"
done

SOUTHER_VERSION="$debian" SOUTHER_JAVA="$java" nfpm package \
    --config packaging/linux/nfpm.yaml --packager deb --target "$out/"
SOUTHER_VERSION="$arch" SOUTHER_JAVA="$java" nfpm package \
    --config packaging/linux/nfpm.yaml --packager archlinux --target "$out/"
