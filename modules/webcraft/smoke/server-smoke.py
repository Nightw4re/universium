#!/usr/bin/env python3
"""Start a dedicated server with the built WebCraft JARs and exercise its HTTP and WebSocket API.

The server must already be installed (any mod loader); everything after "--" is its launch command:

    python server-smoke.py --server DIR --jar core.jar --jar essentials.jar -- java @args.txt nogui

The directory's world, mods and config are replaced. Accept the Minecraft EULA there beforehand (eula.txt).
"""

import argparse
import base64
import gzip
import json
import os
import queue
import re
import secrets
import shutil
import socket
import struct
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

TIMEOUT = 240
failures = []


def check(name, condition, detail=""):
    print(("ok   " if condition else "FAIL ") + name + (f"  {detail}" if detail else ""), flush=True)
    if not condition:
        failures.append(name)


def free_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


class Server:
    def __init__(self, directory, command, token):
        self.lines = []
        self.pending = queue.Queue()
        self.process = subprocess.Popen(
            command, cwd=directory, env={**os.environ, "WEBCRAFT_TOKEN": token}, stdin=subprocess.PIPE,
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        threading.Thread(target=self._read, daemon=True).start()

    def _read(self):
        for line in self.process.stdout:
            self.lines.append(line.rstrip())
            self.pending.put(line)
        self.pending.put(None)

    def wait_for(self, pattern):
        deadline = time.monotonic() + TIMEOUT
        while time.monotonic() < deadline:
            try:
                line = self.pending.get(timeout=1)
            except queue.Empty:
                continue
            if line is None:
                break
            match = re.search(pattern, line)
            if match:
                return match
        raise RuntimeError(f"Server never printed {pattern!r}:\n" + "\n".join(self.lines[-60:]))

    def command(self, text):
        self.process.stdin.write(text + "\n")
        self.process.stdin.flush()

    def stop(self):
        if self.process.poll() is None:
            try:
                self.command("stop")
            except OSError:
                pass
        try:
            return self.process.wait(timeout=90)
        except subprocess.TimeoutExpired:
            self.process.kill()
            return None


def saved_player():
    """A minimal player save: two stacks, so item reading and serialization run without a game client."""
    def tag(kind, name, value):
        return bytes([kind]) + struct.pack(">H", len(name)) + name.encode() + value

    def stack(slot, item, count):
        return (tag(1, "Slot", bytes([slot]))
                + tag(8, "id", struct.pack(">H", len(item)) + item.encode())
                + tag(3, "count", struct.pack(">i", count)) + b"\0")

    items = [stack(8, "minecraft:diamond_sword", 1), stack(35, "minecraft:diamond", 3)]
    return gzip.compress(b"\x0a\0\0" + tag(3, "DataVersion", struct.pack(">i", 3955))
                         + tag(3, "SelectedItemSlot", struct.pack(">i", 8))
                         + tag(9, "Inventory", b"\x0a" + struct.pack(">i", len(items)) + b"".join(items)) + b"\0")


def request(base, path, token=None, body=None):
    data = None if body is None else json.dumps(body).encode()
    headers = {} if token is None else {"Authorization": "Bearer " + token}
    if data is not None:
        headers["Content-Type"] = "application/json"
    try:
        with urllib.request.urlopen(urllib.request.Request(base + path, data, headers), timeout=30) as response:
            return response.status, response.read()
    except urllib.error.HTTPError as error:
        return error.code, error.read()


def socket_snapshot(port, path, command, token):
    """Subscribe over a raw WebSocket and return the first message."""
    with socket.create_connection(("127.0.0.1", port), timeout=30) as sock:
        key = base64.b64encode(os.urandom(16)).decode()
        sock.sendall((f"GET {path} HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\nUpgrade: websocket\r\n"
                      f"Authorization: Bearer {token}\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n").encode())
        stream = sock.makefile("rb")
        status = stream.readline().decode()
        if " 101 " not in status:
            return {"type": "handshake", "status": status.strip()}
        while stream.readline() not in (b"\r\n", b""):
            pass
        message = {"id": "smoke", "op": "subscribe", "path": command}
        payload = json.dumps(message).encode()
        mask = os.urandom(4)
        length = bytes([0x80 | len(payload)]) if len(payload) < 126 else b"\xfe" + struct.pack(">H", len(payload))
        sock.sendall(b"\x81" + length + mask + bytes(b ^ mask[i % 4] for i, b in enumerate(payload)))
        head = stream.read(2)
        size = head[1] & 0x7F
        if size == 126:
            size = struct.unpack(">H", stream.read(2))[0]
        elif size == 127:
            size = struct.unpack(">Q", stream.read(8))[0]
        return json.loads(stream.read(size))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--server", type=Path, required=True)
    parser.add_argument("--jar", type=Path, action="append", required=True)
    parser.add_argument("--previews", type=Path, help="previews.zip of a client export; adds catalog and design checks")
    parser.add_argument("launch", nargs="+")
    args = parser.parse_args()
    server_dir = args.server.resolve()
    if not (server_dir / "eula.txt").is_file():
        parser.error("accept the Minecraft EULA in the server directory first (eula.txt)")

    for name in ("world", "config", "mods", "logs", "crash-reports", "webcraft-assets"):
        shutil.rmtree(server_dir / name, ignore_errors=True)
    (server_dir / "mods").mkdir()
    (server_dir / "config").mkdir()
    if args.previews:
        (server_dir / "webcraft-assets").mkdir()
        shutil.copy2(args.previews, server_dir / "webcraft-assets/previews.zip")
    for jar in args.jar:
        shutil.copy2(jar, server_dir / "mods" / jar.name)
    for jar in sorted((server_dir / "loader-mods").glob("*.jar")):
        shutil.copy2(jar, server_dir / "mods" / jar.name)

    api_port, game_port = free_port(), free_port()
    token = secrets.token_urlsafe(32)
    (server_dir / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={game_port}\nlevel-type=minecraft\\:flat\nonline-mode=false\n"
        "generate-structures=false\nview-distance=2\nsimulation-distance=3\n", encoding="ascii")
    # A first start of a fresh instance has no configuration files; the mods must create them.
    first = Server(server_dir, args.launch, "")
    try:
        first.wait_for(r"Done \(")
    finally:
        check("first start without any configuration", first.stop() == 0,
              "\n".join(line for line in first.lines if "Exception" in line)[:600])
    # Where player data lives changed in 26.1, and 1.21.1 refuses a world that has the newer folder.
    player_data = "world/playerdata" if (server_dir / "world/playerdata").is_dir() else "world/players/data"
    shutil.rmtree(server_dir / "world", ignore_errors=True)

    server_config = server_dir / "config/webcraft-server.toml"
    settings = [
        "listenerEnabled = true", 'apiTransport = "BOTH"', "apiDocsEnabled = true", "accountLinksEnabled = true",
        "playerHistoryEnabled = true", "onlinePlayersEnabled = true", "playerRosterEnabled = true",
        "playerPrivacyEnabled = true", "modAttributionsEnabled = true", "advancementsEnabled = true"]
    server_config.write_text("\n".join(settings) + "\n", encoding="ascii")
    viewer = uuid.uuid4()
    (server_dir / "config/webcraft-instance.toml").write_text(
        f'port = {api_port}\nviewerUuid = "{viewer}"\nserverName = "Smoke"\n', encoding="ascii")
    (server_dir / "config/webcraft-equipment.toml").write_text("allowOfflineEquipment = true\n", encoding="ascii")
    (server_dir / player_data).mkdir(parents=True)
    (server_dir / player_data / f"{viewer}.dat").write_bytes(saved_player())
    (server_dir / "usercache.json").write_text(json.dumps(
        [{"name": "SmokePlayer", "uuid": str(viewer), "expiresOn": "2099-01-01 00:00:00 +0000"}]), encoding="ascii")

    for feed in ("info", "status"):
        (server_dir / f"config/webcraft-server-{feed}.toml").write_text(
            "enabled = true\n" + ("publishWorldAge = true\n" if feed == "info" else ""), encoding="ascii")

    # A world's own file supplies the start of the world; Forge reads serverconfig, the others also syncedconfig.
    for folder in ("serverconfig", "syncedconfig"):
        (server_dir / "world" / folder).mkdir(parents=True, exist_ok=True)
        (server_dir / "world" / folder / "webcraft-server-info.toml").write_text(
            'enabled = true\npublishWorldAge = true\nworldStartTimestamp = "2020-01-02T03:04:05Z"\n', encoding="ascii")

    base = f"http://127.0.0.1:{api_port}"
    server = Server(server_dir, args.launch, token)
    try:
        modules = server.wait_for(r"WebCraft registered modules: \[(.*)\]").group(1)
        server.wait_for(r"WebCraft API is listening")
        module_ids = [item.strip() for item in modules.split(",") if item.strip()]
        check("add-ons registered their modules", len(module_ids) >= 3, modules)

        # Enabling the modules afterwards also covers /webcraft reload.
        server_config.write_text(
            server_config.read_text(encoding="utf-8").rstrip() + "\n", encoding="utf-8")
        text = server_config.read_text(encoding="utf-8")
        enabled = "enabledModules = " + json.dumps(module_ids)
        text, replaced = re.subn(r"(?m)^(\s*)enabledModules\s*=.*$", lambda m: m.group(1) + enabled, text)
        server_config.write_text(text if replaced else enabled + "\n" + text, encoding="utf-8")
        time.sleep(3)
        server.command("webcraft reload")
        server.wait_for(r"WebCraft reloaded\. The API listener is active")
        check("/webcraft reload", True)
        server.command("webcraft link")
        # 1.21.1 hides the command from the console; later versions refuse it there.
        server.wait_for(r"A player is required|Incorrect argument for command|Unknown or incomplete command")
        check("/webcraft link refuses the console", True)

        # Defaults: server info under the public prefix, server status under the internal one; both need the token.
        reads = ["/api/v1/server-info", "/api/v1/modules", "/api/v1/internal/server-status",
                 "/api/v1/internal/players", "/api/v1/internal/players/online", "/api/v1/internal/players/all",
                 "/api/v1/internal/advancements", "/api/v1/internal/mod-attributions"]
        for path in reads:
            status, body = request(base, path, token)
            check("GET " + path, status == 200, f"{status} {body[:160]!r}")
            for wrong in (None, "x" * 43):
                status, _ = request(base, path, wrong)
                check(("no token " if wrong is None else "wrong token ") + path, status == 401, str(status))

        for path in ("/api/v1/docs", "/api/v1/openapi.json"):
            status, body = request(base, path, token)
            print(f"     GET {path} -> {status} ({len(body)} bytes)")

        status, body = request(base, "/api/v1/modules", token)
        listing = json.loads(body) if status == 200 else {}
        routes = sorted(set(re.findall(r'"(/api/v1/[a-zA-Z0-9_./-]+)"', json.dumps(listing))))
        print(f"     module listing: {json.dumps(listing)[:900]}")
        for path in routes:
            status, body = request(base, path, token)
            check("GET " + path, status < 500, f"{status} {body[:120]!r}")

        status, body = request(base, "/api/v1/server-info", token)
        age = json.loads(body).get("worldAgeDays", 0) if status == 200 else 0
        # Only the world's file names a start; a fresh world would be zero days old.
        check("the world's own start timestamp counts", age > 2000, f"{status} {body[:200]!r}")

        status, body = request(base, "/api/v1/internal/mod-attributions", token)
        report = json.loads(body) if status == 200 else {}
        report = report.get("data", report)
        attributed = {mod["modId"]: mod for mod in report.get("mods", [])}
        loaders = [name for name, mod in attributed.items() if mod["kind"] == "loader"]
        check("one mod loader is attributed", len(loaders) == 1 and "java" not in attributed, str(loaders))
        unreadable = [a["id"] for a in report.get("artifacts", [])
                      if any(issue["code"] == "unreadable_artifact" for issue in a.get("issues", []))]
        check("every mod file can be read", not unreadable, str(unreadable[:5]))
        license_of = attributed.get("webcraft_core", {}).get("metadata", {}).get("license", {})
        # The 1.21.1 distributions keep their earlier license notice.
        check("WebCraft declares its license", license_of.get("declared") in ("MIT", "All Rights Reserved"),
              str(license_of)[:160])

        status, body = request(base, "/api/v1/internal/players/all", token)
        check("saved player is listed", b"SmokePlayer" in body, f"{body[:160]!r}")
        for route in ("loadout", "inventory"):
            status, body = request(base, "/api/v1/modules/webcraft_equipment/equipment/" + route, token)
            check("saved " + route, status == 200 and b"minecraft:diamond" in body, f"{status} {body[:160]!r}")

        if args.previews:
            catalog = "/api/v1/modules/webcraft_catalog/items/"
            for path in (catalog + "items", catalog + "detail?id=minecraft%3Astone",
                         catalog + "icon?id=minecraft%3Astone", "/api/v1/modules/webcraft_designs/armor/data",
                         "/api/v1/modules/webcraft_designs/armor/geometry"):
                status, body = request(base, path, token)
                check("previews " + path, status == 200 and len(body) > 50, f"{status} {body[:160]!r}")

        status, body = request(base, "/api/v1/internal/account-links/redeem", token,
                               {"code": "A" * 16, "attemptId": str(uuid.uuid4())})
        check("redeem an unknown link code", 400 <= status < 500, f"{status} {body[:160]!r}")

        for socket_path, feed in (("/api/v1/ws", "/api/v1/server-info"),
                                  ("/api/v1/internal/ws", "/api/v1/internal/server-status")):
            message = socket_snapshot(api_port, socket_path, feed, token)
            check("WebSocket subscription " + feed, message.get("type") == "snapshot", json.dumps(message)[:200])
    finally:
        code = server.stop()
        (server_dir / "smoke.log").write_text("\n".join(server.lines) + "\n", encoding="utf-8")

    check("clean shutdown", code == 0, f"exit {code}")
    problems = [line for line in server.lines
                if re.search(r"/(ERROR|FATAL)\]|Exception|Mixin apply .*failed", line) and "webcraft" in line.lower()]
    check("no WebCraft errors in the log", not problems, "\n".join(problems[:8]))
    print(f"{len(failures)} failure(s); full log: {server_dir / 'smoke.log'}")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
