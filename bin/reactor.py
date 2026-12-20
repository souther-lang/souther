#!/usr/bin/env python3
"""The reactor a Souther release is made of, read once for every step that asks it.

    python3 -I bin/reactor.py <repository> <tree-ish>
    python3 -I bin/reactor.py --dir <directory>

Reads the root pom and the pom of each module its <modules> names, from what git stores at
<tree-ish> in <repository> or from the files under <directory>, and prints a line for each, the
root's first:

    <path of the pom>|<the version it declares>|<the version of its parent>

either version empty where the pom declares none. bin/release-step asks it of what it checks, sets
and tags; bin/publish-to-central.sh of the tag it publishes, and hands what it reads to
bin/RequireCentralBundle.java. So every step reads one reactor, and a way of writing a pom one of
them reads otherwise than another cannot arise.

The poms are read as XML, by the elements Maven reads, matched whatever their namespace. What this
cannot read as Maven would is refused, with the reason on standard error and status 1: a file that
is not a pom, a root with a parent (the release's version is the root's own), a root that declares
no version, modules named in a profile (which profiles are on is not known here), a module with
modules of its own, a module whose pom is not there, and a module named by anything but a relative
path of plain names.
"""

import os
import re
import subprocess
import sys
import xml.etree.ElementTree as tree

PLAIN = re.compile(r"[A-Za-z0-9_][A-Za-z0-9._-]*")


class Refused(Exception):
    pass


def local(element):
    return element.tag.rsplit("}", 1)[-1]


def children(elements, name):
    return [child for element in elements for child in element if local(child) == name]


def at(project, *names):
    found = [project]
    for name in names:
        found = children(found, name)
    return found


def text(element):
    return " ".join("".join(element.itertext()).split())


def first(project, *names):
    found = at(project, *names)
    return text(found[0]) if found else ""


def parse(content, said):
    try:
        project = tree.fromstring(content)
    except tree.ParseError:
        raise Refused(f"{said} is not a pom this can read")
    if local(project) != "project":
        raise Refused(f"{said} is not a pom this can read")
    return project


def read(source, where):
    """The reactor's poms as (path, own version, parent version), the root's first."""
    root_said = f"the root pom {where}"
    content = source("pom.xml")
    if content is None:
        raise Refused(f"{where} there is no root pom")
    root = parse(content, root_said)
    if at(root, "parent"):
        raise Refused(f"{root_said} has a parent, and the release's version is read as the root's own")
    version = first(root, "version")
    if not version:
        raise Refused(f"{root_said} declares no version")
    if at(root, "profiles", "profile", "modules"):
        raise Refused(f"{root_said} names modules in a profile, and this reads only the reactor every build has")
    reactor = [("pom.xml", version, "")]
    for module in at(root, "modules", "module"):
        name = text(module)
        parts = name.split("/")
        if not name or not all(PLAIN.fullmatch(part) for part in parts):
            raise Refused(f"{root_said} names a module, {name!r}, by other than a relative path of plain names")
        path = f"{name}/pom.xml"
        content = source(path)
        if content is None:
            raise Refused(f"{root_said} names a module whose pom, {path}, it does not hold")
        pom = parse(content, f"{path} {where}")
        if at(pom, "modules", "module"):
            raise Refused(f"{path} {where} has modules of its own, and this reads the reactor one level deep")
        reactor.append((path, first(pom, "version"), first(pom, "parent", "version")))
    for path, own, parent in reactor:
        if "|" in own + parent:
            raise Refused(f"{path} {where} declares a version with a |, which this prints between fields")
    return reactor


def from_git(repository, treeish):
    def source(path):
        done = subprocess.run(["git", "-C", repository, "cat-file", "blob", f"{treeish}:{path}"],
                              capture_output=True)
        return done.stdout if done.returncode == 0 else None
    return source


def from_directory(directory):
    def source(path):
        file = os.path.join(directory, path)
        if not os.path.isfile(file):
            return None
        with open(file, "rb") as pom:
            return pom.read()
    return source


def main(arguments):
    if len(arguments) == 2 and arguments[0] == "--dir":
        source, where = from_directory(arguments[1]), f"in {arguments[1]}"
    elif len(arguments) == 2 and not arguments[0].startswith("-"):
        source, where = from_git(*arguments), f"at {arguments[1]}"
    else:
        print("usage: bin/reactor.py <repository> <tree-ish> | --dir <directory>", file=sys.stderr)
        return 2
    try:
        reactor = read(source, where)
    except Refused as refused:
        print(refused, file=sys.stderr)
        return 1
    for path, own, parent in reactor:
        print(f"{path}|{own}|{parent}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
