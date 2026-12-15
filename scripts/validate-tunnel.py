"""Synthetic loopback smoke test. Run only with the tunnel-test Compose override."""
import base64
import json
import os
import subprocess
import time
import uuid
import urllib.error
import urllib.request

os.chdir(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
os.environ.setdefault("PROD_DB_PASSWORD", "synthetic-test-only")
os.environ.setdefault("JWT_KEY_DIRECTORY", "./target/tunnel-test-keys")
COMPOSE = ["docker", "compose", "-p", "vampire-tunnel-validation", "-f",
           "docker-compose.tunnel.yml", "-f", "docker-compose.tunnel-test.yml"]
BASE = "http://127.0.0.1:" + os.environ.get("TUNNEL_WEB_PORT", "8090")


def compose(*args):
    return subprocess.check_output(COMPOSE + list(args), text=True).strip()


def request(path, data=None, headers=None, method=None, status=200):
    req = urllib.request.Request(BASE + path, data=data, headers=headers or {}, method=method)
    try:
        response = urllib.request.urlopen(req, timeout=15)
    except urllib.error.HTTPError as error:
        response = error
    body = response.read()
    assert response.status == status, (path, response.status, body[:300])
    return body, response.headers


# Refuse to test with production bind mounts accidentally selected.
config = json.loads(compose("config", "--format", "json"))
for service in ("api", "web", "db", "backup"):
    for mount in config["services"][service].get("volumes", []):
        if mount["target"] in ("/backups", "/app/frontend/badges", "/var/lib/vampiredatabase/badges"):
            assert mount["type"] == "volume", mount
web_id = compose("ps", "--status", "running", "-q", "web")
assert web_id, "Synthetic web container is not running"
bindings = json.loads(subprocess.check_output(["docker", "inspect", web_id], text=True))[0]["NetworkSettings"]["Ports"]["80/tcp"]
assert bindings == [{"HostIp": "127.0.0.1", "HostPort": os.environ.get("TUNNEL_WEB_PORT", "8090")}], bindings
compose("exec", "-T", "web", "nginx", "-t")
for attempt in range(60):
    try:
        request("/api/health")
        break
    except (AssertionError, OSError):
        time.sleep(1)
else:
    raise AssertionError("API did not become ready")
request("/")
request("/q/openapi", status=404)
request("/api/admin/ping", status=401)
request("/api/health", headers={"Forwarded": "proto=http;host=evil.example",
                               "X-Forwarded-Proto": "http", "X-Forwarded-For": "1.2.3.4"})
login = json.dumps({"username": "Admin", "password": "12345enz!"}).encode()
headers = {"Content-Type": "application/json", "Origin": "https://127.0.0.1:" + os.environ.get("TUNNEL_WEB_PORT", "8090")}
request("/api/auth/login", login, dict(headers, Origin="https://evil.example"), status=403)
request("/api/auth/login", login, dict(headers, **{"Sec-Fetch-Site": "cross-site"}), status=403)
body, response_headers = request("/api/auth/login", login, headers)
assert "no-store" in response_headers.get("Cache-Control", "")
cookie = response_headers["Set-Cookie"]
assert "Secure" in cookie and "HttpOnly" in cookie, cookie
access = json.loads(body)["accessToken"]
request("/api/admin/ping", headers={"Authorization": "Bearer " + access})
# Test an actual uploaded badge through the API and Nginx static mount.
auth = {"Authorization": "Bearer " + access}
categories, _ = request("/api/admin/index/categories", headers=auth)
category = json.loads(categories)[0]["id"]
boundary = "validation" + uuid.uuid4().hex
parts = []
for name, value in {"name": boundary, "categoryId": category, "rankPoints": "0"}.items():
    parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n").encode())
png = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=")
parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"badgeFile\"; filename=\"validation.png\"\r\nContent-Type: image/png\r\n\r\n").encode() + png + b"\r\n")
parts.append(("--" + boundary + "--\r\n").encode())
tag, _ = request("/api/admin/index/tags", b"".join(parts), dict(auth, **{"Content-Type": "multipart/form-data; boundary=" + boundary}), status=201)
tag = json.loads(tag)
uploaded, _ = request("/badges/" + tag["badgeFilename"])
assert uploaded == png
request("/api/admin/index/tags/" + tag["id"], headers=auth, method="DELETE", status=204)

old_cookie = cookie.split(";", 1)[0]
_, refreshed = request("/api/auth/refresh", b"", {"Cookie": old_cookie})
request("/api/auth/refresh", b"", {"Cookie": old_cookie}, status=401)
new_cookie = refreshed["Set-Cookie"].split(";", 1)[0]
_, expired = request("/api/auth/logout", b"", {"Cookie": new_cookie}, status=204)
assert "Max-Age=0" in expired["Set-Cookie"]
request("/api/auth/refresh", b"", {"Cookie": new_cookie}, status=401)

# Backup and restore synthetic database into a second database, never production.
compose("exec", "-T", "backup", "/opt/vampiredatabase/backup/run-backup.sh")
dump = compose("exec", "-T", "db", "sh", "-c", "ls -1 /backups/*.dump | tail -1")
compose("exec", "-T", "db", "dropdb", "-U", "vampire", "--if-exists", "validation_restore")
compose("exec", "-T", "db", "createdb", "-U", "vampire", "validation_restore")
compose("exec", "-T", "db", "pg_restore", "-U", "vampire", "-d", "validation_restore", "--exit-on-error", dump)
query = "select (select count(*) from users), (select count(*) from person), (select count(*) from flyway_schema_history)"
source = compose("exec", "-T", "db", "psql", "-U", "vampire", "-d", "vampiredatabase", "-Atc", query)
restored = compose("exec", "-T", "db", "psql", "-U", "vampire", "-d", "validation_restore", "-Atc", query)
assert source == restored, (source, restored)
assert int(source.split("|")[0]) >= 2 and int(source.split("|")[1]) >= 40, source
compose("exec", "-T", "db", "dropdb", "-U", "vampire", "validation_restore")
print("PASS: Nginx, API, auth, secure cookies, refresh rotation, logout, origin rejection, permissions, badge upload, synthetic seeds, backup and restore")
