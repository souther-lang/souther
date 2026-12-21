# shellcheck shell=bash
# The spelling of a Souther version for each Linux packager, sourced by bin/package-linux.sh, which
# names its packages with these, and by packaging/linux/smoke.sh, which holds them to the packager's
# own comparison.
#
# A Souther version is one bin/version.ere admits: three numbers, and after them nothing for a
# release, `-rcN` for a release candidate, or `-SNAPSHOT` for a build between releases. That is the
# whole of what is spelled here, and anything else is refused rather than spelled: a version the
# packagers would sort out of the order it was released in (`0.6.0-rc.1` below `0.6.0-rc2`, or
# `0.6.0-1` above `0.6.0`) cannot be taken back once a package has been published under it.
#
# Neither packager reads a hyphen in a version the way Maven means it: Debian takes it as the start
# of the package's own revision, and Arch Linux refuses it. Debian puts a tilde before the
# qualifier, which sorts it below the release of the same numbers; Arch Linux sorts a version that
# ends in letters and a number below the same version without them.
#
# Between the qualifiers of one number the packagers compare the text, and both put `SNAPSHOT`
# below `rc`, as an uppercase letter sorts below a lowercase one. Maven puts it above. The packages'
# order is the one kept: a snapshot is built while a number is being worked on, before its first
# candidate, and a machine that has the candidate installed is not to be taken back to the snapshot.

souther_version_grammar="$(< "$(dirname "${BASH_SOURCE[0]}")/../../bin/version.ere")"

# Succeeds for a Souther version, and says why it refuses anything else.
souther_version() {
    if [[ ! "$1" =~ $souther_version_grammar ]]; then
        echo "$1 is not a Souther version: three numbers, then -rcN, -SNAPSHOT or nothing" >&2
        return 1
    fi
}

debian_version() {
    souther_version "$1" || return 1
    local tilde='~'
    printf '%s\n' "${1/-/$tilde}"
}

arch_version() {
    souther_version "$1" || return 1
    printf '%s\n' "${1/-/}"
}
