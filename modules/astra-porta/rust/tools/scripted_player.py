"""Scripted players for a Horizon server, joined over the game's protocol: no client, offline mode, 127.0.0.1 only.

    python scripted_player.py [--port 25565] [-- <command that runs the server>]

With a command the server is started and its output relayed, and lines on stdin go to its console. The server needs
`online_mode = false` and no whitelist, so use a throwaway one. Lines starting with "!" are what a player does;
"name: !..." is another player than PortaBot.

    !join            join; a server not seen before, or one whose blocks or items changed, drops the first join, so
                     send it twice then
    !on x y z face   use the held item on that face of a block (0 down, 1 up, 2 north, 3 south, 4 west, 5 east)
    !use             use the held item in the air
    !slot n          hold hotbar slot n
    !wait s          let the server tick that long before the next line
    !sneak on|off    hold or let go of the sneak key
    !walk x y z x y z    walk from one point to another
    !cmd command     run a command as the player
    !respawn         come back after dying
    !press label|key=value...   press a button of the last dialog, with what its fields hold
"""
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import uuid
import zlib
from pathlib import Path

PROTOCOL, NAME, PORT = 779, "PortaBot", 25565


def varint(n):
    n &= 0xFFFFFFFF
    out = bytearray()
    while True:
        byte, n = n & 0x7F, n >> 7
        out.append(byte | (0x80 if n else 0))
        if not n:
            return bytes(out)


def string(s):
    raw = s.encode()
    return varint(len(raw)) + raw


def read_varint(buf, at=0):
    value = shift = 0
    while True:
        byte = buf[at]
        at += 1
        value |= (byte & 0x7F) << shift
        shift += 7
        if not byte & 0x80:
            return value, at


def plain(part):
    """The English of a text component: its own text, or the fallback of a translation with its arguments."""
    if not isinstance(part, dict):
        return str(part)
    out = part.get("text", "")
    if "translate" in part:
        template = part.get("fallback", part["translate"])
        for argument in part.get("with", []):
            template = template.replace("%s", plain(argument), 1)
        out += template.replace("%%", "%")
    return out + "".join(plain(child) for child in part.get("extra", []))


def nbt(buf, at, kind):
    """One value of network NBT (strings, ints, bytes, lists and compounds are all a dialog has)."""
    if kind == 1:
        return buf[at], at + 1
    if kind == 3:
        return struct.unpack_from(">i", buf, at)[0], at + 4
    if kind == 8:
        length = struct.unpack_from(">H", buf, at)[0]
        return buf[at + 2:at + 2 + length].decode(), at + 2 + length
    if kind == 9:
        element, count = buf[at], struct.unpack_from(">i", buf, at + 1)[0]
        at += 5
        items = []
        for _ in range(count):
            item, at = nbt(buf, at, element)
            items.append(item)
        return items, at
    if kind == 10:
        out = {}
        while buf[at]:
            child = buf[at]
            name, at = nbt(buf, at + 1, 8)
            out[name], at = nbt(buf, at, child)
        return out, at + 1
    raise ValueError(f"NBT type {kind}")


def tag(value):
    if isinstance(value, int):
        return 3, struct.pack(">i", value)
    if isinstance(value, str):
        raw = value.encode()
        return 8, struct.pack(">H", len(raw)) + raw
    body = b""
    for name, child in value.items():
        kind, data = tag(child)
        body += bytes([kind]) + tag(name)[1] + data
    return 10, body + bytes(1)


class Bot:
    def __init__(self, name, port):
        self.name = name
        self.sock = socket.create_connection(("127.0.0.1", port), timeout=30)
        self.sock.settimeout(None)
        self.threshold = None
        self.seen = 0
        self.pending = None
        self.state = "login"
        self.sequence = 0
        self.dialog = None
        self.lock = threading.Lock()
        self.send(0, varint(PROTOCOL) + string("127.0.0.1") + struct.pack(">H", port) + varint(2))
        self.send(0, string(name) + uuid.uuid3(uuid.NAMESPACE_DNS, name).bytes)
        threading.Thread(target=self.read, daemon=True).start()

    def send(self, packet, body=b""):
        data = varint(packet) + body
        if self.threshold is not None:
            if len(data) >= self.threshold >= 0:
                data = varint(len(data)) + zlib.compress(data)
            else:
                data = varint(0) + data
        with self.lock:
            self.sock.sendall(varint(len(data)) + data)

    def exactly(self, count):
        out = bytearray()
        while len(out) < count:
            got = self.sock.recv(count - len(out))
            if not got:
                raise ConnectionError("closed")
            out += got
        return bytes(out)

    def receive(self):
        length = shift = 0
        while True:
            byte = self.exactly(1)[0]
            length |= (byte & 0x7F) << shift
            shift += 7
            if not byte & 0x80:
                break
        data = self.exactly(length)
        if self.threshold is not None:
            size, at = read_varint(data)
            data = zlib.decompress(data[at:]) if size else data[at:]
        packet, at = read_varint(data)
        return packet, data[at:]

    def read(self):
        try:
            while True:
                packet, body = self.receive()
                getattr(self, "in_" + self.state)(packet, body)
        except Exception as error:
            print(f"{self.name} stopped: {error!r}", flush=True)

    def in_login(self, packet, body):
        if packet == 3:
            # Whether frames are compressed from here on is seen from the next one.
            self.pending = read_varint(body)[0]
        elif packet == 2:
            self.send(3)
            self.threshold = self.pending
            self.state = "configuration"
            self.send(0, string("en_us") + bytes([10]) + varint(0) + bytes([1, 0x7F]) + varint(1) + bytes([0, 1]) + varint(0))
        elif packet == 0:
            print(self.name, "refused at login:", body[1:200], flush=True)

    def in_configuration(self, packet, body):
        if packet == 1:
            channel = body[1:1 + body[0]]
            if channel == b"minecraft:brand":
                self.send(2, string("minecraft:brand") + string("horizon"))
                self.send(2, string("horizon:build") + string("0.1.0"))
            elif channel == b"horizon:block_registry":
                # The same content as the server's: its own fingerprint is the right answer.
                self.send(2, body)
            elif channel == b"horizon:payloads":
                # An offer of no payloads of our own, then the mods: what a Horizon client tells.
                offer = Path(tempfile.gettempdir()) / f"astraporta_offer_{PROTOCOL}.bin"
                if body[1 + body[0]] == 0:
                    # The same payloads as the server's, as far as an earlier join has seen them.
                    mine = offer.read_bytes() if offer.exists() else bytes([1, 1]) + varint(0)
                    self.send(2, string("horizon:payloads") + mine)
                else:
                    offer.write_bytes(body[1 + body[0]:])
                    return
                self.send(2, string("horizon:mod_list") + varint(1) + string("astraporta") + string("1.1.0-alpha.1"))
        elif packet == 15:
            self.send(7, varint(0))
        elif packet == 4:
            self.send(4, body)
        elif packet == 5:
            self.send(5, body)
        elif packet == 20:
            self.send(9)
        elif packet == 3:
            self.send(3)
            self.state = "play"
            print(self.name, "in play", flush=True)
        elif packet == 2:
            print(self.name, "disconnected in configuration:", body[:300], flush=True)

    def in_play(self, packet, body):
        if packet == 125:
            print(self.name, "told", "(overlay)" if body[-1:] == b"\x01" else "(chat)", body[:200], flush=True)
        if packet == 144:
            holder, at = read_varint(body)
            if holder == 0:
                self.dialog = nbt(body, at + 1, body[at])[0]
                lines = [plain(line["contents"]) for line in self.dialog.get("body", [])]
                print(self.name, "dialog", plain(self.dialog["title"]), lines, flush=True)
                print(self.name, "buttons", [plain(a["label"]) for a in self.dialog["actions"]], flush=True)
        if packet == 46:
            self.send(28, body)
        elif packet == 63:
            self.send(45, body)
        elif packet == 74:
            # The confirmation names where the player now stands.
            teleport, at = read_varint(body)
            self.send(0, varint(teleport) + body[at:at + 24] + struct.pack(">ff", 0.0, 0.0))
            self.send(44)
        elif packet == 12:
            self.send(11, struct.pack(">f", 20.0))
        elif packet == 33:
            print(self.name, "disconnected:", body[:300], flush=True)

    def use_on(self, x, y, z, face):
        self.sequence += 1
        position = ((x & 0x3FFFFFF) << 38) | ((z & 0x3FFFFFF) << 12) | (y & 0xFFF)
        cursor = [0.5, 0.5, 0.5]
        axis, high = {0: (1, 0), 1: (1, 1), 2: (2, 0), 3: (2, 1), 4: (0, 0), 5: (0, 1)}[face]
        cursor[axis] = float(high)
        self.send(66, varint(0) + struct.pack(">Q", position) + varint(face) + struct.pack(">fff", *cursor)
                  + bytes([0, 0]) + varint(self.sequence))

    def use(self):
        self.sequence += 1
        self.send(67, varint(0) + varint(self.sequence) + struct.pack(">ff", 0.0, 0.0))

    def walk(self, start, end):
        """Steps a walking player would send, from one point to another."""
        steps = max(1, int(max(abs(b - a) for a, b in zip(start, end)) / 0.2))
        for i in range(1, steps + 1):
            at = [a + (b - a) * i / steps for a, b in zip(start, end)]
            self.send(30, struct.pack(">ddd", *at) + bytes([1]))
            # One position per client tick: the server counts them by this.
            self.send(13)
            time.sleep(0.12)

    def sneak(self, on):
        self.send(43, bytes([0x20 if on else 0]))

    def press(self, label, typed):
        action = next(a["action"] for a in self.dialog["actions"] if plain(a["label"]).startswith(label))
        kind, data = tag({**action["additions"], **typed})
        payload = bytes([kind]) + data
        self.send(68, string(action["id"]) + varint(len(payload)) + payload)

    def slot(self, n):
        self.send(54, struct.pack(">h", n))


def main():
    args = sys.argv[1:]
    command = []
    if "--" in args:
        command = args[args.index("--") + 1:]
        args = args[:args.index("--")]
    port = int(args[args.index("--port") + 1]) if "--port" in args else PORT
    server = None
    if command:
        server = subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                  text=True, encoding="utf-8", errors="replace")

        def relay():
            for line in server.stdout:
                print(line.rstrip()[:400], flush=True)
            print("SERVER exited", flush=True)

        threading.Thread(target=relay, daemon=True).start()
    players = {}
    for line in sys.stdin:
        line = line.rstrip("\n")
        name, colon, rest = line.partition(": !")
        name, line = (name, "!" + rest) if colon and " " not in name else (NAME, line)
        words = line.split()
        if not words:
            continue
        try:
            if words[0] == "!join":
                players[name] = Bot(name, port)
            elif words[0] == "!wait":
                time.sleep(float(words[1]))
            elif not words[0].startswith("!"):
                if server:
                    server.stdin.write(line + "\n")
                    server.stdin.flush()
                if words[0] == "stop":
                    break
            else:
                bot = players[name]
                if words[0] == "!on":
                    bot.use_on(*map(int, words[1:5]))
                elif words[0] == "!use":
                    bot.use()
                elif words[0] == "!walk":
                    bot.walk(tuple(map(float, words[1:4])), tuple(map(float, words[4:7])))
                elif words[0] == "!cmd":
                    bot.send(7, string(" ".join(words[1:])))
                elif words[0] == "!respawn":
                    bot.send(12, varint(0))
                elif words[0] == "!sneak":
                    bot.sneak(words[1] == "on")
                elif words[0] == "!press":
                    label, *typed = line[len("!press "):].split("|")
                    bot.press(label, dict(pair.split("=", 1) for pair in typed))
                elif words[0] == "!slot":
                    bot.slot(int(words[1]))
                else:
                    print("no such action:", words[0], flush=True)
        except Exception as error:
            print(f"{name} {words[0]} failed: {error!r}", flush=True)
    if server:
        server.wait(timeout=90)


if __name__ == "__main__":
    main()
