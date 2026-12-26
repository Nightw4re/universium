"""One game for several mods, and one heavy run at a time on this machine.

Sessions working on different mods hand in their builds; builds for the same loader and Minecraft version are
tested together in one game.

    python scripts/playtest.py submit <module dir> [--mc 26.3] [--note "what to look at"] [-D key=value]
    python scripts/playtest.py wait <ticket>        # exit 0 passed, 1 failed, 3 not finished yet: call again
    python scripts/playtest.py scenario [name ...]  # a server with its clients, or one client, playing itself
    python scripts/playtest.py play [--mc 26.3] [--server --clients 2]
    python scripts/playtest.py exec -- <command>    # any other run that starts a game, held to the same limit
    python scripts/playtest.py status

State lives outside the repository, so that every clone and worktree shares it.
"""
import argparse
import contextlib
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import uuid
import zipfile
from pathlib import Path

REPOSITORY = Path(__file__).resolve().parents[1]
RUNTIME = REPOSITORY / "scripts/playtest"
SCENARIOS = RUNTIME / "scenarios.json"
CLIENT_OPTIONS = ("onboardAccessibility:false\nskipMultiplayerWarning:true\nnarrator:0\npauseOnLostFocus:false\n"
                  "tutorialStep:none\nsoundCategory_master:0.0\n")
NEOFORGE = {"26.3": "26.3.0.119", "26.4.1": "26.4.1.5-beta"}
# How long a fresh submission waits for others to join its game.
WINDOW = 90
NOT_FINISHED = 3


def state_root():
    override = os.environ.get("PLAYTEST_HOME")
    base = Path(override) if override else Path(os.environ.get("LOCALAPPDATA", Path.home())) / "universium-playtest"
    base.mkdir(parents=True, exist_ok=True)
    return base


@contextlib.contextmanager
def lock(name):
    """An operating system lock, given up by the system when its holder dies. Yields False when taken."""
    handle = open(state_root() / f"{name}.lock", "a+b")
    held = False
    try:
        try:
            if os.name == "nt":
                import msvcrt
                handle.seek(0)
                msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
            held = True
        except OSError:
            pass
        yield held
    finally:
        if held and os.name == "nt":
            handle.seek(0)
            msvcrt.locking(handle.fileno(), msvcrt.LK_UNLCK, 1)
        handle.close()


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    part = path.with_name(path.name + ".part")
    part.write_text(json.dumps(value, indent=2), encoding="utf-8")
    os.replace(part, path)


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


# Submitting

def build_directory(module, mc):
    for candidate in (module / "neoforge/build" / f"mc{mc}", module / "build"):
        if (candidate / "libs").is_dir():
            return candidate
    sys.exit(f"No build of {module} for {mc}; build the mod first")


def release_jar(build, mc):
    jars = [j for j in (build / "libs").glob("*.jar")
            if j.stem.endswith(mc) and "neoforge" in j.stem]
    if len(jars) != 1:
        sys.exit(f"Expected one NeoForge {mc} jar in {build / 'libs'}, found {[j.name for j in jars]}")
    return jars[0]


def mod_id(jar):
    with zipfile.ZipFile(jar) as archive:
        toml = archive.read("META-INF/neoforge.mods.toml").decode("utf-8")
    return re.search(r'^\s*\[\[mods\]\].*?^\s*modId\s*=\s*"([a-z0-9_]+)"', toml, re.M | re.S).group(1)


def merge_tests(jar, build, target):
    """The release jar with the game tests of the mod in it; a file of the tests wins over one of the mod.

    Returns the names of the files that came from the tests.
    """
    with zipfile.ZipFile(jar) as source, zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as out:
        added = set()
        for root in (build / "classes/java/gametest", build / "resources/gametest"):
            for file in sorted(root.rglob("*")) if root.is_dir() else []:
                name = file.relative_to(root).as_posix()
                if file.is_file() and name not in added:
                    out.write(file, name)
                    added.add(name)
        for name in source.namelist():
            if name not in added:
                out.writestr(name, source.read(name))
    return sorted(added)


def drop_stand_ins(jar, tests, others):
    """Tests may bring data standing in for another mod; it must not replace that mod when it is there itself."""
    stand_ins = {n for n in tests if n.startswith("data/") and n.split("/")[1] in others}
    if not stand_ins:
        return
    with zipfile.ZipFile(jar) as archive:
        entries = [(n, archive.read(n)) for n in archive.namelist() if n not in stand_ins]
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as out:
        for name, data in entries:
            out.writestr(name, data)


PRESETS = "data/minecraft/worldgen/world_preset/"


def merge_presets(jars):
    """World presets replace each other, unlike tags: give every jar the dimensions of all of them."""
    merged = {}
    owned = {}
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.startswith(PRESETS) and name.endswith(".json"):
                    preset = json.loads(archive.read(name))
                    merged.setdefault(name, {}).setdefault("dimensions", {}).update(preset["dimensions"])
                    owned.setdefault(name, {}).update(
                        {k: v for k, v in preset["dimensions"].items() if k.split(":")[0] == Path(jar).stem})
    for name, dimensions in owned.items():
        merged[name]["dimensions"].update(dimensions)
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            entries = [(n, archive.read(n)) for n in archive.namelist()]
        if any(n in merged for n, _ in entries):
            with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as out:
                for name, data in entries:
                    out.writestr(name, json.dumps(merged[name]) if name in merged else data)


def submit(module, mc="26.3", note="", properties=(), now=None):
    """Copies the build as it is now, so that a later rebuild does not change what gets tested."""
    if mc not in NEOFORGE:
        sys.exit(f"Unknown Minecraft version {mc}; known: {', '.join(NEOFORGE)}")
    module = Path(module).resolve()
    build = build_directory(module, mc)
    jar = release_jar(build, mc)
    mod = mod_id(jar)
    now = time.time() if now is None else now
    ticket = f"{time.strftime('%H%M%S', time.localtime(now))}-{mod}-{uuid.uuid4().hex[:4]}"
    folder = state_root() / "tickets" / ticket
    folder.mkdir(parents=True)
    tests = merge_tests(jar, build, folder / f"{mod}.jar")
    write_json(folder / "ticket.json", {"ticket": ticket, "mod": mod, "mc": mc, "module": str(module),
                                        "note": note, "properties": list(properties), "tests": tests,
                                        "submitted": now})
    latest = state_root() / "latest" / mc
    latest.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(jar, latest / f"{mod}.jar")
    write_json(latest / f"{mod}.json", {"mod": mod, "module": str(module), "note": note,
                                        "properties": list(properties), "tests": tests, "submitted": now})
    (latest / "tests").mkdir(exist_ok=True)
    shutil.copyfile(folder / f"{mod}.jar", latest / "tests" / f"{mod}.jar")
    return ticket


def pending():
    tickets = []
    for folder in (state_root() / "tickets").glob("*"):
        if (folder / "ticket.json").is_file() and not (folder / "result.json").is_file():
            tickets.append(read_json(folder / "ticket.json"))
    return sorted(tickets, key=lambda t: (t["submitted"], t["ticket"]))


def next_batch(tickets, now, window=WINDOW):
    """The oldest submission and all others for its version, one for each mod; empty while others may still join."""
    if not tickets or now - tickets[0]["submitted"] < window:
        return []
    batch = {}
    for ticket in tickets:
        if ticket["mc"] == tickets[0]["mc"]:
            batch.setdefault(ticket["mod"], ticket)
    return list(batch.values())


# Running

def free_gigabytes():
    if os.name != "nt":
        return float("inf")
    import ctypes

    class Status(ctypes.Structure):
        _fields_ = [("length", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [
            (name, ctypes.c_ulonglong) for name in
            ("total", "available", "total_page", "free_page", "total_virtual", "free_virtual", "extended")]

    status = Status(length=ctypes.sizeof(Status))
    ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(status))
    return status.available / 2 ** 30


def game_command(run, game, mc, extra):
    wrapper = REPOSITORY / ("gradlew.bat" if os.name == "nt" else "gradlew")
    return [str(wrapper), "-p", str(RUNTIME), "--no-daemon", "--console=plain", run,
            f"-PneoVersion={NEOFORGE[mc]}", f"-PgameDir={game}", *extra]


def jvm_arguments_file(game, properties):
    path = game / "jvm.txt"
    path.write_text("".join(f"-D{p}\n" for p in properties), encoding="utf-8")
    return path


def install_mods(game, entries, jar_of):
    """A fresh game directory holding these mods, with their tests."""
    shutil.rmtree(game, ignore_errors=True)
    (game / "mods").mkdir(parents=True)
    for entry in entries:
        jar = game / "mods" / f"{entry['mod']}.jar"
        shutil.copyfile(jar_of(entry), jar)
        drop_stand_ins(jar, entry["tests"], {e["mod"] for e in entries} - {entry["mod"]})
    merge_presets(sorted((game / "mods").glob("*.jar")))


def run_game_tests(mc, tickets, game):
    """Returns the log of one game test server holding the mods of these tickets."""
    install_mods(game, tickets, lambda t: state_root() / "tickets" / t["ticket"] / f"{t['mod']}.jar")
    jvm = jvm_arguments_file(game, [p for t in tickets for p in t["properties"]])
    command = game_command("runGameTestServer", game, mc,
                           [f"-PjvmArgsFile={jvm}", f"-Pnamespaces={','.join(t['mod'] for t in tickets)}"])
    log = game / "game.log"
    with open(log, "w", encoding="utf-8", errors="replace") as out:
        process = subprocess.Popen(command, cwd=REPOSITORY, stdout=out, stderr=subprocess.STDOUT)
        write_json(state_root() / "running.json", {"pid": process.pid, "log": str(log)})
        try:
            process.wait()
        finally:
            if process.poll() is None:
                stop_tree(process.pid)
    return log.read_text(encoding="utf-8", errors="replace")


def stop_tree(pid):
    """Stops a game this runner started, with the processes below it."""
    if os.name == "nt":
        subprocess.run(["taskkill", "/T", "/F", "/PID", str(pid)], capture_output=True)
    else:
        os.kill(pid, 9)


def verdicts(log, mods):
    """Mod id to its failed tests, or None for all when the game never got to report."""
    if not re.search(r"(All \d+ required tests passed|\d+ required tests failed)", log):
        return {mod: None for mod in mods}
    failed = {mod: [] for mod in mods}
    for mod, test in re.findall(r"\]:?\s+- ([a-z0-9_]+):(\S+?: .*)$", log, re.M):
        failed.setdefault(mod, []).append(test)
    return {mod: failed[mod] for mod in mods}


def run_batch(batch, launch=run_game_tests):
    """Tests the batch together, then each mod that did not pass by itself, to tell whose fault it is."""
    number = f"{time.strftime('%m%d-%H%M%S')}-{uuid.uuid4().hex[:4]}"
    folder = state_root() / "batches" / number
    mc = batch[0]["mc"]
    mods = [t["mod"] for t in batch]
    together = verdicts(launch(mc, batch, folder / "together"), mods)
    # Those that passed hear of it at once, before the others are tried alone.
    for ticket in sorted(batch, key=lambda t: together[t["mod"]] != []):
        mod = ticket["mod"]
        failed = together[mod]
        alone = failed
        if failed != [] and len(batch) > 1:
            alone = verdicts(launch(mc, [ticket], folder / f"alone-{mod}"), [mod])[mod]
        write_json(state_root() / "tickets" / ticket["ticket"] / "result.json", {
            "passed": failed == [], "with": [m for m in mods if m != mod], "together": failed, "alone": alone,
            "logs": str(folder)})


def wait(ticket, limit=540, window=WINDOW, launch=run_game_tests, sleep=time.sleep):
    folder = state_root() / "tickets" / ticket
    if not (folder / "ticket.json").is_file():
        sys.exit(f"No such ticket: {ticket}")
    deadline = time.time() + limit
    while True:
        if (folder / "result.json").is_file():
            return read_json(folder / "result.json")
        with lock("run") as mine:
            batch = next_batch(pending(), time.time(), window) if mine else []
            # A game takes minutes: do not start one that the caller's time limit would cut off.
            if batch and deadline - time.time() > limit / 2 and free_gigabytes() > 4.5:
                run_batch(batch, launch)
                continue
        if time.time() >= deadline:
            return None
        sleep(5)


def operators(names):
    """The list that makes players operators on a server without accounts, where their ids come from their names."""
    entries = []
    for name in names:
        digest = hashlib.md5(f"OfflinePlayer:{name}".encode()).digest()
        entries.append({"uuid": str(uuid.UUID(bytes=digest, version=3)), "name": name, "level": 4,
                        "bypassesPlayerLimit": False})
    return json.dumps(entries)


def judge(logs, server_line=None):
    """Passed when every client said so and nothing said otherwise. Returns the complaints."""
    complaints = []
    for name, log in logs.items():
        complaints += [f"{name}: {line.strip()[-200:]}" for line in log.splitlines()
                       if "SMOKE FAILED" in line or "scenario FAILED" in line]
        expected = server_line if name == "server" else "SMOKE PASSED"
        if expected and expected not in log:
            complaints.append(f"{name}: never said {expected!r}")
    return complaints


def read_log(path):
    return path.read_text(encoding="utf-8", errors="replace") if path.is_file() else ""


def await_line(process, log, line, limit):
    deadline = time.time() + limit
    while time.time() < deadline and process.poll() is None:
        if line in read_log(log):
            return True
        time.sleep(3)
    return line in read_log(log)


def accepted_eula():
    eula = state_root() / "eula.txt"
    # Accepting it is for the person to do, not for this script.
    if "eula=true" not in read_log(eula):
        sys.exit(f"Read https://aka.ms/MinecraftEULA and, if you agree, write eula=true into {eula}")
    return eula


def free_port(preferred):
    """The preferred port, or any free one when another run holds it."""
    for port in (preferred, 0):
        with socket.socket() as probe:
            try:
                probe.bind(("127.0.0.1", port))
            except OSError:
                continue
            return probe.getsockname()[1]
    raise OSError("no free port")


def server_files(game, server, eula):
    shutil.copyfile(eula, game / "eula.txt")
    lines = ["server-ip=127.0.0.1", f"server-port={server['port']}", "online-mode=false",
             "enforce-secure-profile=false", "white-list=false", "gamemode=creative", "difficulty=peaceful",
             "level-type=minecraft\\:flat", "level-seed=1", "spawn-protection=0"]
    (game / "server.properties").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (game / "ops.json").write_text(operators(server.get("operators", [])), encoding="utf-8")


def run_scenario(mc, name, scenario, manifests, limit=900):
    """One scripted game with every mod handed in: a server and its clients, or a client alone."""
    root = state_root() / "scenarios" / mc / name
    tests = state_root() / "latest" / mc / "tests"
    server = scenario.get("server")
    if server:
        server = dict(server, port=free_port(server["port"]))
    eula = accepted_eula() if server else None
    parts = [("server", "runServer", server)] if server else []
    parts += [(client["name"], "runClient" if i == 0 else "runClient2", client)
              for i, client in enumerate(scenario["clients"])]
    running, logs = {}, {}
    try:
        for who, run, part in parts:
            game = root / who
            install_mods(game, manifests, lambda m: tests / f"{m['mod']}.jar")
            properties = part.get("properties", []) + [p for m in manifests for p in m["properties"]]
            extra = [f"-PjvmArgsFile={jvm_arguments_file(game, properties)}", "-Pheap=2G", f"-Pusername={who}"]
            if who == "server":
                server_files(game, server, eula)
            else:
                # A fresh game would stop at its first screens instead of joining.
                (game / "options.txt").write_text(CLIENT_OPTIONS, encoding="utf-8")
            if who != "server" and server:
                extra.append(f"-Pjoin=127.0.0.1:{server['port']}")
            logs[who] = game / "out.log"
            with open(logs[who], "w", encoding="utf-8", errors="replace") as out:
                running[who] = subprocess.Popen(game_command(run, game, mc, extra), cwd=REPOSITORY, stdout=out,
                                                stderr=subprocess.STDOUT)
            # One after another: Gradle prepares one run at a time, and a client needs its server.
            started = "Done (" if who == "server" else "Sound engine started"
            if not await_line(running[who], logs[who], started, 600):
                return [f"{who}: did not start, see {logs[who]}"]
        deadline = time.time() + limit
        clients = [p for who, p in running.items() if who != "server"]
        while time.time() < deadline and any(p.poll() is None for p in clients):
            time.sleep(3)
        if server and server.get("passes"):
            await_line(running["server"], logs["server"], server["passes"], 30)
        return judge({who: read_log(log) for who, log in logs.items()}, server and server.get("passes"))
    finally:
        for process in running.values():
            if process.poll() is None:
                stop_tree(process.pid)


def scenarios(mc, names):
    """Runs the named scenarios, or all whose mod was handed in, those with a server first."""
    known = json.loads(SCENARIOS.read_text(encoding="utf-8"))
    manifests = [read_json(p) for p in sorted((state_root() / "latest" / mc).glob("*.json"))]
    present = {m["mod"] for m in manifests}
    chosen = names or [n for n, s in known.items() if s["mod"] in present]
    for name in chosen:
        if name not in known:
            sys.exit(f"No scenario {name}; known: {', '.join(known)}")
        if known[name]["mod"] not in present:
            sys.exit(f"{known[name]['mod']} was not handed in for {mc}")
    failures = 0
    for name in chosen:
        while True:
            with lock("run") as mine:
                if mine and free_gigabytes() > (8 if "server" in known[name] else 4.5):
                    complaints = run_scenario(mc, name, known[name], manifests)
                    break
            time.sleep(10)
        print(f"{'FAILED' if complaints else 'PASSED'} {name}", flush=True)
        for complaint in complaints:
            print("  " + complaint)
        failures += bool(complaints)
    print("Logs:", state_root() / "scenarios" / mc)
    return 1 if failures else 0


def report(result):
    together = ", ".join(result["with"]) or "no other mod"
    if result["passed"]:
        print(f"PASSED, in one game with {together}")
        return 0
    for label, failed in (("in one game with " + together, result["together"]), ("alone", result["alone"])):
        if failed is None:
            print(f"FAILED {label}: the game did not get to report its tests")
        elif failed:
            print(f"FAILED {label}:")
            print("\n".join("  " + f for f in failed))
        else:
            print(f"passed {label}")
    print("Logs:", result["logs"])
    return 1


def wait_for_server(process, log, limit=600):
    deadline = time.time() + limit
    while time.time() < deadline and process.poll() is None:
        if log.is_file() and "Done (" in log.read_text(encoding="utf-8", errors="replace"):
            return
        time.sleep(3)
    sys.exit(f"The server did not start, see {log}")


def play(mc, server, clients):
    """A game for a person, with the latest build of every mod handed in."""
    latest = state_root() / "latest" / mc
    manifests = [read_json(p) for p in sorted(latest.glob("*.json"))]
    if not manifests:
        sys.exit(f"Nothing handed in for {mc}")
    with lock("play") as mine:
        if not mine:
            sys.exit("A game for playing is already running")
        root = state_root() / "play" / mc
        properties = [p for m in manifests for p in m["properties"]]
        parts = [("runServer", "server")] if server else []
        parts += [("runClient", f"client{i + 1}") for i in range(clients)]
        running = []
        try:
            for run, name in parts:
                game = root / name
                shutil.rmtree(game / "mods", ignore_errors=True)
                (game / "mods").mkdir(parents=True)
                for manifest in manifests:
                    shutil.copyfile(latest / f"{manifest['mod']}.jar", game / "mods" / f"{manifest['mod']}.jar")
                extra = [f"-PjvmArgsFile={jvm_arguments_file(game, properties)}", f"-Pusername={name}",
                         "-Pheap=3G"]
                if run == "runServer":
                    eula = game / "eula.txt"
                    # Accepting it is for the person to do, not for this script.
                    if not eula.is_file() or "eula=true" not in eula.read_text(encoding="utf-8"):
                        sys.exit(f"Read https://aka.ms/MinecraftEULA and, if you agree, write eula=true into {eula}")
                    if not (game / "server.properties").exists():
                        (game / "server.properties").write_text("online-mode=false\n", encoding="utf-8")
                elif server:
                    extra.append("-Pjoin=127.0.0.1:25565")
                log = game / "logs/latest.log"
                if run == "runServer":
                    log.unlink(missing_ok=True)
                running.append(subprocess.Popen(game_command(run, game, mc, extra), cwd=REPOSITORY))
                if run == "runServer":
                    wait_for_server(running[-1], log)
            print("To look at:")
            for manifest in manifests:
                print(f"  {manifest['mod']}: {manifest['note'] or '(no note)'}")
            for process in running[1 if server else 0:]:
                process.wait()
        finally:
            for process in running:
                if process.poll() is None:
                    stop_tree(process.pid)


def execute(command, sleep=time.sleep):
    while True:
        with lock("run") as mine:
            if mine:
                return subprocess.run(command, shell=os.name == "nt").returncode
        sleep(5)


def status():
    for ticket in pending():
        print(f"waiting  {ticket['ticket']}  {ticket['mc']}  {ticket['note']}")
    with lock("run") as mine:
        print("no run in progress" if mine else "a run is in progress")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    one = commands.add_parser("submit")
    one.add_argument("module")
    one.add_argument("--mc", default="26.3")
    one.add_argument("--note", default="")
    one.add_argument("-D", dest="properties", action="append", default=[])
    two = commands.add_parser("wait")
    two.add_argument("ticket")
    two.add_argument("--limit", type=int, default=540)
    scripted = commands.add_parser("scenario")
    scripted.add_argument("names", nargs="*")
    scripted.add_argument("--mc", default="26.3")
    three = commands.add_parser("play")
    three.add_argument("--mc", default="26.3")
    three.add_argument("--server", action="store_true")
    three.add_argument("--clients", type=int, default=1)
    commands.add_parser("status")
    four = commands.add_parser("exec")
    four.add_argument("rest", nargs=argparse.REMAINDER)
    args = parser.parse_args(argv)
    if args.command == "submit":
        print(submit(args.module, args.mc, args.note, args.properties))
    elif args.command == "wait":
        result = wait(args.ticket, args.limit)
        if result is None:
            print("Not finished; call wait again")
            return NOT_FINISHED
        return report(result)
    elif args.command == "scenario":
        return scenarios(args.mc, args.names)
    elif args.command == "play":
        play(args.mc, args.server, args.clients)
    elif args.command == "status":
        status()
    else:
        rest = args.rest[1:] if args.rest[:1] == ["--"] else args.rest
        if not rest:
            parser.error("exec needs a command")
        return execute(rest)
    return 0


if __name__ == "__main__":
    sys.exit(main())
