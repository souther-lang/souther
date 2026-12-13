#!/usr/bin/env bash
# Installs the package bin/package-linux.sh wrote on the distribution this runs on, runs it, and
# removes it. Run as root in a container of that distribution, with the repository at the path
# given as the only argument and the packages under souther-cli/target/linux in it:
#
#   docker run --rm -v "$PWD:/src:ro" debian:stable /src/packaging/linux/smoke.sh /src
#
# The machine it makes is the one the package's script on PATH is written for: a JDK 21 is
# installed beside the one the package depends on, made the default, put first on PATH and named
# by JAVA_HOME. A run that reached it rather than the JDK the package depends on is refused for the
# version of the classes in the jar.
#
# It also holds the spelling of versions in packaging/linux/versions.sh to this packager's own
# comparison: a release candidate sorts below its final release, a later candidate above an
# earlier one, and every release above the one before it. A spelling cannot be changed once a
# package has been published under it, so it is asked here, before the first one is.

set -euo pipefail

src="$1"
# shellcheck source=versions.sh
. "$src/packaging/linux/versions.sh"
. /etc/os-release
# No locale, as a container or a service starts with none: the launcher is what gives the JVM one
# that can spell the classes the catalog names in Japanese, and a locale set here would leave that
# unasked.
unset LANG LANGUAGE LC_ALL LC_CTYPE

# Each pair is in the order a release would publish them, so each sorts above the one before it.
# Both spellings of a candidate are here, because tags have used both, and a snapshot below the
# first candidate of its number, which is where versions.sh says the packages put it.
ascending=(0.1.0-rc1 0.1.0-rc2 0.1.0 0.5.1-SNAPSHOT 0.5.1 0.6.0-SNAPSHOT 0.6.0-rc.1 0.6.0-rc.2
           0.6.0-rc.10 0.6.0 0.6.1-rc.1 0.6.1 0.7.0)

case "$ID" in
    debian|ubuntu)
        export DEBIAN_FRONTEND=noninteractive
        apt-get update -qq
        apt-get install -y -qq openjdk-21-jdk-headless
        apt-get install -y -qq "$src"/souther-cli/target/linux/souther_*_all.deb
        old="/usr/lib/jvm/java-21-openjdk-$(dpkg --print-architecture)"
        update-alternatives --set java "$old/bin/java"
        installed() { dpkg-query -W -f '${Version}' souther; }
        spelled() { echo "$(debian_version "$1")-1"; }
        below() { dpkg --compare-versions "$1" lt "$2"; }
        remove() { apt-get remove -y -qq souther; }
        ;;
    arch)
        pacman -Syu --noconfirm --quiet jdk21-openjdk
        pacman -U --noconfirm "$src"/souther-cli/target/linux/souther-*-any.pkg.tar.zst
        old=/usr/lib/jvm/java-21-openjdk
        archlinux-java set java-21-openjdk
        installed() { pacman -Q souther | cut -d' ' -f2; }
        spelled() { echo "$(arch_version "$1")-1"; }
        below() { [ "$(vercmp "$1" "$2")" = -1 ]; }
        remove() { pacman -R --noconfirm souther; }
        ;;
    *)
        echo "no package is written for $ID" >&2
        exit 1
        ;;
esac

for ((i = 1; i < ${#ascending[@]}; i++)); do
    earlier="$(spelled "${ascending[i - 1]}")"
    later="$(spelled "${ascending[i]}")"
    if ! below "$earlier" "$later"; then
        echo "$ID sorts $earlier (${ascending[i - 1]}) at or above $later (${ascending[i]})" >&2
        exit 1
    fi
done

export JAVA_HOME="$old"
export PATH="$old/bin:$PATH"

said="$(souther --version)"
version="${said#souther }"
if [ "$(installed)" != "$(spelled "$version")" ]; then
    echo "the package is $(installed), and the jar in it says $said" >&2
    exit 1
fi
souther compile "$src/souther-test-support/src/main/resources/souther/corpus/catalog/catalog.sou" \
    -d /tmp/classes > /dev/null
souther japi net.unit8.raoh.Result > /dev/null

remove
if [ -e /usr/lib/souther ] || [ -e /usr/bin/souther ]; then
    echo "the package left files behind after its removal" >&2
    exit 1
fi
echo "$PRETTY_NAME: souther $version installed, ran and was removed"
