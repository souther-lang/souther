"""A Maven repository of four artifacts of the group `t`, version 1, each failing as a download does.

Run by verify.sh, beside this, as

    python3 -I -B repository-that-fails.py <file>

It listens on a port of the machine's choosing, writes that port to <file> once it listens, and
serves until it is killed. Every artifact's POM is served whole, with no checksum beside it; then
`a`'s jar is served whole, `b`'s is answered with HTTP 429, as Maven Central answers a client it
limits, and `d`'s is begun and never ended, so that a Maven killed while it waits is killed in the
middle of a download. Anything else is not there.
"""

import http.server
import sys
import time

POM = "<project><modelVersion>4.0.0</modelVersion><groupId>t</groupId><artifactId>{0}</artifactId><version>1</version></project>"


class Repository(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        parts = self.path.strip("/").split("/")
        name = parts[-1]
        if len(parts) == 4 and parts[0] == "t" and name == "%s-1.pom" % parts[1]:
            self.whole(POM.format(parts[1]).encode())
        elif self.path == "/t/a/1/a-1.jar":
            self.whole(b"jar of a" * 1000)
        elif self.path == "/t/b/1/b-1.jar":
            self.send_response(429)
            self.send_header("Content-Length", "0")
            self.end_headers()
        elif self.path == "/t/d/1/d-1.jar":
            self.send_response(200)
            self.send_header("Content-Length", "100000")
            self.end_headers()
            self.wfile.write(b"begun" * 1000)
            self.wfile.flush()
            time.sleep(600)
        else:
            self.send_response(404)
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
