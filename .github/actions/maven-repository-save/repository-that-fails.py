"""A Maven repository of three artifacts of the group `t`, version 1, two of which fail.

Run by verify.sh, beside this, as

    python3 -I -B repository-that-fails.py <file>

It listens on a port of the machine's choosing, writes that port to <file> once it listens, and
serves until it is killed. Every request for `r` is refused with 429, as Maven Central refuses a
client that asked too much. Every other artifact's POM is served whole, with no checksum beside
it, and said to be there when asked; then `a`'s jar is served whole, and `d`'s is begun and never
ended, so that a Maven killed while it waits is killed in the middle of a download. What is sent of
`d`'s jar is more than a buffer the resolver writes through holds, so part of it is in the file the
download writes. Anything else is not there.
"""

import http.server
import sys
import time

POM = "<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>{0}</artifactId><version>1</version></project>"


class Repository(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        parts = self.path.strip("/").split("/")
        name = parts[-1]
        if self.path.startswith("/t/r/"):
            self.refused()
        elif len(parts) == 4 and parts[0] == "t" and name == "%s-1.pom" % parts[1]:
            self.whole(POM.format(parts[1]).encode())
        elif self.path == "/t/a/1/a-1.jar":
            self.whole(b"jar of a" * 1000)
        elif self.path == "/t/d/1/d-1.jar":
            self.send_response(200)
            self.send_header("Content-Length", "1000000")
            self.end_headers()
            self.wfile.write(b"begun" * 26215)
            self.wfile.flush()
            time.sleep(600)
        else:
            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.end_headers()

    def do_HEAD(self):
        """Whether a POM is there, which the resolver asks of a file it has and no record of."""
        if self.path.startswith("/t/r/"):
            self.refused()
            return
        parts = self.path.strip("/").split("/")
        there = len(parts) == 4 and parts[0] == "t" and parts[-1] == "%s-1.pom" % parts[1]
        self.send_response(200 if there else 404)
        self.send_header("Content-Length", str(len(POM.format(parts[1]))) if there else "0")
        self.end_headers()

    def refused(self):
        """What Maven Central says to a client that asked too much: 429."""
        self.send_response(429)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def whole(self, body):
        self.send_response(200)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Repository)
server.daemon_threads = True
with open(sys.argv[1], "w") as port:
    port.write(str(server.server_address[1]))
server.serve_forever()
