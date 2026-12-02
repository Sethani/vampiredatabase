"""Local TLS proxy with a real Secure-cookie jar; requires Python cryptography.
The synthetic stack must already be running. No DNS or cloudflared is used.
"""
from datetime import datetime, timedelta, timezone
import http.client
from http.cookiejar import CookieJar
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import ipaddress
import json
import os
from pathlib import Path
import ssl
import subprocess
import threading
import urllib.request

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.x509.oid import NameOID

root = Path(__file__).resolve().parents[1]
os.chdir(root)
os.environ.setdefault("PROD_DB_PASSWORD", "synthetic-test-only")
os.environ.setdefault("JWT_KEY_DIRECTORY", "./target/tunnel-test-keys")
port = int(os.environ.get("TUNNEL_WEB_PORT", "8090"))
compose = ["docker", "compose", "-p", "vampire-tunnel-validation", "-f", "docker-compose.tunnel.yml", "-f", "docker-compose.tunnel-test.yml"]
web_id = subprocess.check_output(compose + ["ps", "--status", "running", "-q", "web"], text=True).strip()
assert web_id, "Synthetic web container must be running"
bindings = json.loads(subprocess.check_output(["docker", "inspect", web_id], text=True))[0]["NetworkSettings"]["Ports"]["80/tcp"]
assert bindings == [{"HostIp": "127.0.0.1", "HostPort": str(port)}], bindings
key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "localhost")])
now = datetime.now(timezone.utc)
cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
        .serial_number(x509.random_serial_number()).not_valid_before(now - timedelta(minutes=1))
        .not_valid_after(now + timedelta(days=1))
        .add_extension(x509.SubjectAlternativeName([x509.DNSName("localhost"), x509.IPAddress(ipaddress.ip_address("127.0.0.1"))]), critical=False)
        .add_extension(x509.BasicConstraints(ca=True, path_length=None), critical=True)
        .sign(key, hashes.SHA256()))
tls_dir = root / "target" / "tunnel-test-tls"
tls_dir.mkdir(parents=True, exist_ok=True)
cert_file, key_file = tls_dir / "cert.pem", tls_dir / "key.pem"
cert_file.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
key_file.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))


class Proxy(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def forward(self):
        conn = http.client.HTTPConnection("127.0.0.1", port, timeout=15)
        body = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        conn.request(self.command, self.path, body, dict(self.headers))
        response = conn.getresponse()
        data = response.read()
        self.send_response(response.status)
        for name, value in response.getheaders():
            if name.lower() not in ("transfer-encoding", "content-length", "connection"):
                self.send_header(name, value)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)
        conn.close()

    do_GET = forward
    do_POST = forward


server = ThreadingHTTPServer(("127.0.0.1", 0), Proxy)
context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
context.load_cert_chain(cert_file, key_file)
server.socket = context.wrap_socket(server.socket, server_side=True)
thread = threading.Thread(target=server.serve_forever, daemon=True)
thread.start()
base = "https://localhost:" + str(server.server_port)
jar = CookieJar()
opener = urllib.request.build_opener(urllib.request.HTTPSHandler(context=ssl.create_default_context(cafile=str(cert_file))), urllib.request.HTTPCookieProcessor(jar))
try:
    login = json.dumps({"username": "Admin", "password": "12345enz!"}).encode()
    with opener.open(urllib.request.Request(base + "/api/auth/login", data=login, headers={"Content-Type": "application/json", "Origin": base})) as response:
        assert response.status == 200
    assert len(jar) == 1 and all(cookie.secure for cookie in jar)
    insecure = urllib.request.Request("http://localhost:" + str(server.server_port) + "/api/auth/refresh")
    jar.add_cookie_header(insecure)
    assert insecure.get_header("Cookie") is None, "Secure cookie leaked to HTTP"
    with opener.open(urllib.request.Request(base + "/api/auth/refresh", data=b"", headers={"Origin": base})) as response:
        assert response.status == 200
    with opener.open(urllib.request.Request(base + "/api/auth/logout", data=b"", headers={"Origin": base})) as response:
        assert response.status == 204
    assert not list(jar)
    print("PASS: verified local TLS, same-origin login, automatic Secure-cookie refresh, HTTP suppression and logout")
finally:
    server.shutdown()
    server.server_close()
    thread.join()
