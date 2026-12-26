import json
import os
import subprocess
import sys
import tempfile
import time
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import playtest  # noqa: E402

PASS = "[x] All 3 required tests passed :)"


class PlaytestTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        os.environ["PLAYTEST_HOME"] = str(self.root / "state")

    def tearDown(self):
        os.environ.pop("PLAYTEST_HOME", None)
        self.temp.cleanup()

    def module(self, mod):
        build = self.root / mod / "neoforge/build/mc26.3"
        (build / "libs").mkdir(parents=True)
        with zipfile.ZipFile(build / "libs" / f"{mod}-1-neoforge-26.3.jar", "w") as jar:
            jar.writestr("META-INF/neoforge.mods.toml", f'[[mods]]\nmodId = "{mod}"\n')
            jar.writestr("data/tag.json", "mod")
        tests = build / "resources/gametest/data"
        tests.mkdir(parents=True)
        (tests / "tag.json").write_text("test", encoding="utf-8")
        return self.root / mod

    def submit(self, mod, age=1000):
        return playtest.submit(self.module(mod) if not (self.root / mod).exists() else self.root / mod,
                               now=time.time() - age)

    def test_tests_go_into_the_jar_and_win_over_the_mod(self):
        ticket = self.submit("one")
        with zipfile.ZipFile(playtest.state_root() / "tickets" / ticket / "one.jar") as jar:
            self.assertEqual(b"test", jar.read("data/tag.json"))
            self.assertEqual(1, jar.namelist().count("data/tag.json"))

    def test_world_presets_of_two_mods_are_joined(self):
        name = playtest.PRESETS + "flat.json"
        jars = [self.root / "a.jar", self.root / "b.jar"]
        for jar, dimension in zip(jars, ("a:moon", "b:space")):
            with zipfile.ZipFile(jar, "w") as out:
                out.writestr(name, '{"dimensions": {"%s": {}}}' % dimension)
        playtest.merge_presets(jars)
        for jar in jars:
            with zipfile.ZipFile(jar) as archive:
                self.assertEqual(["a:moon", "b:space"], sorted(json.loads(archive.read(name))["dimensions"]))

    def test_a_stand_in_for_a_mod_that_is_there_is_left_out(self):
        jar = self.root / "a.jar"
        with zipfile.ZipFile(jar, "w") as out:
            out.writestr("data/b/dimension/space.json", "stand-in")
            out.writestr("data/b/recipe/real.json", "of the mod itself")
            out.writestr("data/a/test.json", "own")
        playtest.drop_stand_ins(jar, ["data/a/test.json", "data/b/dimension/space.json"], {"b"})
        with zipfile.ZipFile(jar) as archive:
            self.assertEqual(["data/a/test.json", "data/b/recipe/real.json"], sorted(archive.namelist()))

    def test_a_scenario_passes_only_when_all_say_so(self):
        good = {"server": "SMOKE: scenario PASSED", "a": "SMOKE PASSED", "b": "SMOKE PASSED"}
        self.assertEqual([], playtest.judge(good, "SMOKE: scenario PASSED"))
        self.assertEqual(1, len(playtest.judge({**good, "b": ""}, "SMOKE: scenario PASSED")))
        self.assertEqual(2, len(playtest.judge({**good, "server": "SMOKE: scenario FAILED: x"},
                                               "SMOKE: scenario PASSED")))

    def test_operators_get_the_id_of_their_name(self):
        entry = json.loads(playtest.operators(["Notch"]))[0]
        self.assertEqual("b50ad385-829d-3141-a216-7e7d7539ba7f", entry["uuid"])

    def test_two_sessions_share_one_game(self):
        first, second = self.submit("one"), self.submit("two")
        games = []

        def launch(mc, tickets, game):
            games.append(sorted(t["mod"] for t in tickets))
            return PASS

        self.assertTrue(playtest.wait(first, window=0, launch=launch)["passed"])
        self.assertTrue(playtest.wait(second, window=0, launch=launch)["passed"])
        self.assertEqual([["one", "two"]], games)

    def test_a_fresh_submission_waits_for_others(self):
        self.submit("one", age=0)
        self.assertEqual([], playtest.next_batch(playtest.pending(), time.time()))

    def test_the_same_mod_twice_takes_two_games(self):
        self.submit("one", age=2000)
        self.submit("one", age=1000)
        self.assertEqual(1, len(playtest.next_batch(playtest.pending(), time.time())))

    def test_a_failure_is_tried_alone(self):
        first, second = self.submit("one"), self.submit("two")

        def launch(mc, tickets, game):
            if len(tickets) > 1:
                return "[x] 1 required tests failed :(\n[x]:    - two:breaks: boom\n"
            return PASS

        result = playtest.wait(second, window=0, launch=launch)
        self.assertEqual((["breaks: boom"], []), (result["together"], result["alone"]))
        self.assertTrue(playtest.wait(first, window=0, launch=launch)["passed"])

    def test_a_crash_is_nobodys_pass(self):
        first = self.submit("one")
        result = playtest.wait(first, window=0, launch=lambda *_: "Exception in thread main")
        self.assertFalse(result["passed"])
        self.assertIsNone(result["together"])

    def test_a_runner_that_died_leaves_the_ticket_and_no_lock(self):
        ticket = self.submit("one")
        code = ("import sys, time; sys.path.insert(0, sys.argv[1]); import playtest\n"
                "with playtest.lock('run') as mine:\n print(mine, flush=True); time.sleep(60)")
        holder = subprocess.Popen([sys.executable, "-c", code, str(Path(playtest.__file__).parent)],
                                  stdout=subprocess.PIPE, text=True)
        try:
            self.assertEqual("True", holder.stdout.readline().strip())
            self.assertIsNone(playtest.wait(ticket, limit=0, window=0, launch=lambda *_: PASS))
        finally:
            holder.kill()
            holder.wait()
            holder.stdout.close()
        self.assertTrue(playtest.wait(ticket, window=0, launch=lambda *_: PASS)["passed"])


if __name__ == "__main__":
    unittest.main()
