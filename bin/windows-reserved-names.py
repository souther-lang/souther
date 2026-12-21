#!/usr/bin/env python3
"""Writes which names Windows keeps no file of, to the table NameOnEveryDisk's test holds it to.

    python3.13 bin/windows-reserved-names.py

The table is what CPython's ntpath answers, from Microsoft's "Naming Files, Paths, and
Namespaces", for every name a class file or a directory could be tried with: every reserved device
in three cases with every ending the rule reads, the names beside them that are not devices, and
every ASCII character between two letters. Which names are taken in a directory at all (`.`, `..`,
the empty name, short names) is NameOnEveryDisk's own rule and held by its own test.

The first line says what wrote the table, after `#`. Each other line is `1` where Windows keeps no
file of the name as it is spelt and `0` where it does, a space, and the name, with a space, a
backslash and every character outside printable ASCII written `\\uXXXX`, so that no line ends in a
space an editor would take off.
"""

import ntpath
import pathlib
import platform
import sys

if sys.version_info < (3, 13):
    sys.exit("ntpath answers which names Windows reserves from Python 3.13")

TABLE = (pathlib.Path(__file__).resolve().parent.parent
         / "souther-compiler/src/test/resources/souther/compiler/io/windows-reserved-names.txt")

DEVICES = sorted(ntpath._reserved_names)
NEAR = ["COM0", "COM10", "COM⁴", "COM２", "LPT0", "LPT⁰", "CONSOLE", "CONIN",
        "CONOUT", "CONIN$$", "_CON", "_CONIN$", "XCON", "ICON", "Order", "Behavior", "Data", "x",
        "CONıN$", "ſHOP", "AUХ"]
ENDINGS = ["", " ", "  ", ".class", " .class", ".tar.gz", ". class", "x", "-", "_", ".", "..",
           "$", "$1.class"]
OTHERS = [".", "..", "...", "a.", "a..", "a ", " a", ".a", "a.b.", "_Con.class", "x.CON",
          "x.nul.class"]


def written(name):
    return "".join(c if 0x20 < ord(c) < 0x7f and c != "\\" else "\\u%04x" % ord(c)
                   if ord(c) <= 0xffff else "\\u%04x\\u%04x" % surrogates(c) for c in name)


def surrogates(c):
    code = ord(c) - 0x10000
    return 0xd800 + (code >> 10), 0xdc00 + (code & 0x3ff)


def cases(name):
    return dict.fromkeys([name, name.lower(), name[:1] + name[1:].lower()])


def names():
    for base in DEVICES + NEAR:
        for spelt in cases(base):
            for ending in ENDINGS:
                yield spelt + ending
    for code in range(0x80):
        yield "a" + chr(code) + "b"
    yield from OTHERS


lines = [("1" if ntpath._isreservedname(name) else "0") + " " + written(name)
         for name in dict.fromkeys(names())]
TABLE.write_text("".join(line + "\n" for line in
                         [f"# CPython {platform.python_version()} ntpath._isreservedname"] + lines),
                 encoding="ascii")
print(f"{TABLE.name}: {len(lines)} lines, {sum(line[0] == '1' for line in lines)} of them 1")
