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
# comparison, over every Souther version the small numbers below make, so the order is asked of
# the grammar the spelling is defined on rather than of versions picked out of it. Each is spelled
# and each is asked to sort below the next: a packager's comparison is a total order, so a list in
# which every neighbour is in order is in order throughout. What lies outside the grammar is asked
# to be refused. A spelling cannot be changed once a package has been published under it,
# so it is asked here, before the first one is.

set -euo pipefail

src="$1"
# shellcheck source=versions.sh
. "$src/packaging/linux/versions.sh"
. /etc/os-release
# No locale, as a container or a service starts with none: the launcher is what gives the JVM one
# that can spell the classes the catalog names in Japanese, and a locale set here would leave that
# unasked.
unset LANG LANGUAGE LC_ALL LC_CTYPE

# The versions in the order they are released in: by their numbers, and within one number the
# snapshot, then the candidates by their number, then the release. Numbers of one and two digits
# meet in every place, so a comparison of text where numbers are meant is caught wherever it is.
ascending=()
for numbers in 0.9.0 0.9.10 0.10.0 0.10.9 1.0.0 9.0.0 10.0.0; do
    ascending+=("$numbers-SNAPSHOT")
    for candidate in 1 2 9 10; do
        ascending+=("$numbers-rc$candidate")
    done
    ascending+=("$numbers")
done
notVersions=(0.6.0-rc.1 0.6.0-1 0.6.0-RC1 0.6.0-rc0 0.6.0-rc01 0.6.0-snapshot 0.6 0.06.0
             v0.6.0 0.6.0-rc1-SNAPSHOT "")

case "$ID" in
    debian|ubuntu)
        export DEBIAN_FRONTEND=noninteractive
        apt-get update -qq
        # What this script runs besides the package: cmp is in diffutils, which these
        # distributions install on every system, so only the older JDK is asked for.
        apt-get install -y -qq openjdk-21-jdk-headless
        apt-get install -y -qq "$src"/souther-cli/target/linux/souther_*_all.deb
        old="/usr/lib/jvm/java-21-openjdk-$(dpkg --print-architecture)"
        update-alternatives --set java "$old/bin/java"
        installed() { dpkg-query -W -f '${Version}' souther; }
        spelling=debian_version
        below() { dpkg --compare-versions "$1" lt "$2"; }
        remove() { apt-get remove -y -qq souther; }
        ;;
    arch)
        # What this script runs besides the package: the older JDK, and cmp, which is in
        # diffutils and is not in Arch Linux's base system.
        pacman -Syu --noconfirm --quiet jdk21-openjdk diffutils
        pacman -U --noconfirm "$src"/souther-cli/target/linux/souther-*-any.pkg.tar.zst
        old=/usr/lib/jvm/java-21-openjdk
        archlinux-java set java-21-openjdk
        installed() { pacman -Q souther | cut -d' ' -f2; }
        spelling=arch_version
        below() { [ "$(vercmp "$1" "$2")" = -1 ]; }
        remove() { pacman -R --noconfirm souther; }
        ;;
    *)
        echo "no package is written for $ID" >&2
        exit 1
        ;;
esac

# The package's version: the spelling, and the package's own revision. A spelling that fails fails
# here, on a line of its own, rather than inside a substitution whose failure nothing stops at.
spelled() {
    local spelling_of
    spelling_of="$("$spelling" "$1")" || return 1
    printf '%s-1\n' "$spelling_of"
}

for refused in "${notVersions[@]}"; do
    if "$spelling" "$refused" > /dev/null 2>&1; then
        echo "$spelling spells '$refused', which is not a Souther version" >&2
        exit 1
    fi
done

package=()
for version in "${ascending[@]}"; do
    spelling_of="$(spelled "$version")"
    package+=("$spelling_of")
done
for ((i = 1; i < ${#ascending[@]}; i++)); do
    if ! below "${package[i - 1]}" "${package[i]}"; then
        echo "$ID sorts ${package[i - 1]} (${ascending[i - 1]}) at or above ${package[i]} (${ascending[i]})" >&2
        exit 1
    fi
done

export JAVA_HOME="$old"
export PATH="$old/bin:$PATH"

said="$(souther --version)"
version="${said#souther }"
expected="$(spelled "$version")"
package_is="$(installed)"
if [ "$package_is" != "$expected" ]; then
    echo "the package is $package_is, and the jar in it says $said" >&2
    exit 1
fi
# What the package installed is the launcher the build wrote, byte for byte: the release attaches
# that file as `souther` too, so every distribution carries what was verified.
# cmp answers 1 for files that differ and more for a comparison it could not make, which says
# nothing about the package and is said as what it is.
compared=0
cmp "$src/souther-cli/target/souther" /usr/lib/souther/souther || compared=$?
case "$compared" in
    0) ;;
    1)
        echo "the package installed a souther other than the one the build wrote" >&2
        exit 1
        ;;
    *)
        echo "could not compare the installed souther with the one the build wrote ($compared)" >&2
        exit 1
        ;;
esac
souther compile "$src/souther-test-support/src/main/resources/souther/corpus/catalog/catalog.sou" \
    -d /tmp/classes > /dev/null
souther japi net.unit8.raoh.Result > /dev/null

remove
if [ -e /usr/lib/souther ] || [ -e /usr/bin/souther ]; then
    echo "the package left files behind after its removal" >&2
    exit 1
fi
echo "$PRETTY_NAME: souther $version installed, ran and was removed"
