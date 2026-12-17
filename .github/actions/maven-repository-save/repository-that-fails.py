"""A Maven repository of the group `t` that fails as a remote repository fails, and then heals.

Run by verify.sh, beside this, as

    python3 -I -B repository-that-fails.py <directory>

It listens on a port of the machine's choosing and serves until it is killed. Before it listens, it
writes into <directory> every file it serves whole, under `served/` by its path, so that what a
resolver kept can be compared with it; once it listens, it writes the port to `port`. Each failure
it answers is added to `failed` as a line of its status and the path, so that what it failed is
known whatever the resolver says of it.

Until a file `healed` is in <directory>, it fails, a way to each artifact:

  - `a`, version 1, is served whole;
  - `n`, version 1, has its POM and no jar (404);
  - `s`, version 1-SNAPSHOT, has no metadata (404), so which snapshot it is cannot be found;
  - each of those failures is answered only once a file `go-<artifact>` is in <directory>, so that
    the one that runs this chooses what a resolver has completed before it fails;
  - `d`, version 1, has its POM served whole and its jar begun and never ended, so that a resolver
    killed while it waits is killed in the middle of a download. What is sent of the jar is more
    than a buffer the resolver writes through holds, so part of it is in the file the download
    writes.

From then on, at the same address, every one of them is there and served whole, as a repository is
once what failed is put right: a resolver that kept what it was told while it failed and believes
it still is told apart from one that asks again.

A snapshot is served as a deployed one is: its metadata names the one build there is, and the files
are named by that build; the name a snapshot is written by, `1-SNAPSHOT`, names no file. A jar is a
zip, as a resolver's user reads one: Maven opens a build extension's.
"""

import hashlib
import http.server
import io
import os
import sys
import threading
import time
import zipfile

GROUP = "t"
STAMP = "20260101.000000"
BUILD = "1"
UPDATED = "20260101000000"
RELEASES = ["a", "n", "d"]
SNAPSHOTS = ["s"]


def pom(artifact, version):
    return ("<project><modelVersion>4.0.0</modelVersion><groupId>%s</groupId><artifactId>%s</artifactId>"
            "<version>%s</version></project>" % (GROUP, artifact, version)).encode()


def jar(artifact, size):
    """A zip of one file, stored and not compressed, so that it is <size> bytes and more."""
    out = io.BytesIO()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as written:
        written.writestr("%s.txt" % artifact, b"x" * size)
    return out.getvalue()


def metadata(artifact):
    built = "1-%s-%s" % (STAMP, BUILD)
    versions = "".join("<snapshotVersion><extension>%s</extension><value>%s</value><updated>%s</updated>"
                       "</snapshotVersion>" % (extension, built, UPDATED) for extension in ("pom", "jar"))
    return ("<metadata><groupId>%s</groupId><artifactId>%s</artifactId><version>1-SNAPSHOT</version>"
            "<versioning><snapshot><timestamp>%s</timestamp><buildNumber>%s</buildNumber></snapshot>"
            "<lastUpdated>%s</lastUpdated><snapshotVersions>%s</snapshotVersions></versioning></metadata>"
            % (GROUP, artifact, STAMP, BUILD, UPDATED, versions)).encode()


def files():
    """Every file this serves once it is healed, by its path, each with its SHA-1 beside it."""
    served = {}
    for artifact in RELEASES:
        base = "%s/%s/1/%s-1" % (GROUP, artifact, artifact)
        served[base + ".pom"] = pom(artifact, "1")
        served[base + ".jar"] = jar(artifact, 1000000 if artifact == "d" else 10)
    for artifact in SNAPSHOTS:
        directory = "%s/%s/1-SNAPSHOT" % (GROUP, artifact)
        base = "%s/%s-1-%s-%s" % (directory, artifact, STAMP, BUILD)
        served[directory + "/maven-metadata.xml"] = metadata(artifact)
        served[base + ".pom"] = pom(artifact, "1-SNAPSHOT")
        served[base + ".jar"] = jar(artifact, 10)
    for path, body in list(served.items()):
        served[path + ".sha1"] = hashlib.sha1(body).hexdigest().encode()
    return served


FILES = files()
HERE = sys.argv[1]
HEALED = os.path.join(HERE, "healed")
FAILED = threading.Lock()


def failing(path):
    """What this answers of <path> while it fails, where it is not what it answers once healed."""
    parts = path.split("/")
    if len(parts) < 2 or parts[0] != GROUP:
        return None
    artifact = parts[1]
    if path == "t/n/1/n-1.jar":
        return 404
    if artifact == "s" and "/maven-metadata.xml" in path:
        return 404
    if path == "t/d/1/d-1.jar":
        return "begun"
    return None


class Repository(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        self.answer(True)

    def do_HEAD(self):
        """Whether a file is there, which a resolver asks of a file it has and no record of."""
        self.answer(False)

    def answer(self, with_body):
        path = self.path.split("?")[0].strip("/")
        fails = None if os.path.exists(HEALED) else failing(path)
        if fails == "begun" and with_body:
            body = FILES[path]
            self.send_response(200)
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body[:131075])
            self.wfile.flush()
            time.sleep(600)
        elif fails == 404:
            # Held until the one that runs this says to answer, so that what a resolver has
            # completed before it fails is the case's to choose and not the order it asks in.
            while not os.path.exists(os.path.join(HERE, "go-" + path.split("/")[1])):
                time.sleep(0.01)
            with FAILED:
                with open(os.path.join(HERE, "failed"), "a") as failed:
                    failed.write("%d %s\n" % (fails, path))
            self.empty(fails)
        elif path in FILES:
            body = FILES[path]
            self.send_response(200)
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            if with_body:
                self.wfile.write(body)
        else:
            self.empty(404)

    def empty(self, status):
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def log_message(self, *args):
        pass


for path, body in FILES.items():
    target = os.path.join(HERE, "served", path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    with open(target, "wb") as written:
        written.write(body)
server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Repository)
server.daemon_threads = True
with open(os.path.join(HERE, "port.part"), "w") as port:
    port.write(str(server.server_address[1]))
os.rename(os.path.join(HERE, "port.part"), os.path.join(HERE, "port"))
server.serve_forever()
