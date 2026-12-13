# The spelling of a Maven version for each Linux packager, sourced by bin/package-linux.sh, which
# names its packages with these, and by packaging/linux/smoke.sh, which holds them to the packager's
# own comparison.
#
# A Maven version that is not a final release carries a qualifier after a hyphen (`0.6.0-rc.1`,
# `0.1.0-rc1`, `0.5.1-SNAPSHOT`), and neither packager reads a hyphen in a version the way Maven
# means it: Debian takes it as the start of the package's own revision, and Arch Linux refuses it.
# Each is given the spelling that sorts the qualified version below the final release of the same
# number: Debian puts a tilde before the qualifier, and Arch Linux sorts a version ending in letters
# below the same version without them. A hyphen inside the qualifier is a separator there as
# anywhere, and is given as a dot.
#
# Between two qualifiers of one number the packagers compare the text, and both put `SNAPSHOT`
# below `rc`, as an uppercase letter sorts below a lowercase one. Maven puts it above. The packages'
# order is the one kept: a snapshot is built while a number is being worked on, before its first
# candidate, and a machine that has the candidate installed is not to be taken back to the snapshot.

debian_version() {
    local tilde='~'
    local spelled="${1/-/$tilde}"
    printf '%s\n' "${spelled//-/.}"
}

arch_version() {
    local spelled="${1/-/}"
    printf '%s\n' "${spelled//-/.}"
}
