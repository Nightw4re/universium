import contextlib
import hashlib
import io
import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch
from types import SimpleNamespace

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import release
import release_loaders
from curseforge import CurseForge, UploadError, secret
from release_build import verify_artifact
from release_history import (
    ReleaseError, cliff_executable, git, history, merge_sections, notes, release_type, revision_range, run,
)


ROOT = Path(__file__).resolve().parents[2]
TOKEN = "fixture-author-upload-token"


class Fixture(unittest.TestCase):
    def setUp(self):
        area = tempfile.TemporaryDirectory()
        self.addCleanup(area.cleanup)
        self.repo = Path(area.name)
        git(self.repo, "init", "--quiet")
        git(self.repo, "config", "user.name", "Release Fixture")
        git(self.repo, "config", "user.email", "fixture@example.invalid")
        git(self.repo, "config", "commit.gpgsign", "false")
        git(self.repo, "config", "tag.gpgSign", "false")
        git(self.repo, "config", "core.autocrlf", "false")
        (self.repo / "releases").mkdir()
        shutil.copyfile(ROOT / "releases/mods.json", self.repo / "releases/mods.json")
        shutil.copyfile(ROOT / "releases/cliff.toml", self.repo / "releases/cliff.toml")
        (self.repo / ".gitignore").write_text("/release.local.json\n/release.local.properties\n/releases/output/\n")
        self.projects = release.load_projects(self.repo)
        for project in self.projects.values():
            path = self.repo / project["directory"]
            path.mkdir(parents=True)
            fixture_properties = "modVersion=1.0.0-beta.1\n"
            if project["dependencies"]:
                fixture_properties += "webcraftApiRange=[1.0.0-beta.1,1.1.0-alpha.0)\n"
            (path / "gradle.properties").write_text(fixture_properties, encoding="utf-8")
        self.base = self.commit("chore: establish a test baseline")

    def commit(self, message):
        git(self.repo, "add", ".")
        git(self.repo, "commit", "--quiet", "-m", message)
        return git(self.repo, "rev-parse", "HEAD")

    def change(self, path, message):
        file = self.repo / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(message, encoding="utf-8")
        return self.commit(message)

    def arguments(self, *args):
        with patch.object(sys, "argv", ["release.py", *args]):
            return release.parse_arguments()

    def test_webcraft_releases_one_file_per_loader_from_its_shared_builds(self):
        projects = release.load_projects(self.repo)
        for loader in ("neoforge", "fabric", "forge"):
            view = release.release_loaders.specialize(projects, loader, "26.4.1")["webcraft-essentials"]
            self.assertEqual("MIT", view["license"])
            self.assertEqual([":webcraft-essentials:build"], view["tasks"])
            self.assertEqual(f"webcraft-essentials-{loader}-mc26-4-1/v", view["tagPrefix"])
        fabric = release.release_loaders.output_directory(Path("source"), view | {"loader": "fabric"})
        self.assertEqual(Path("source/modules/webcraft/fabric/webcraft-essentials/build/mc26.4.1/libs"), fabric)
        neoforge = release.release_loaders.output_directory(Path("source"), view | {"loader": "neoforge"})
        self.assertEqual(Path("source/modules/webcraft/essentials/build/mc26.4.1/libs"), neoforge)

    def test_build_target_uses_two_distributions_and_ignores_retired_local_settings(self):
        (self.repo / "release.local.json").write_text(json.dumps({"webcraft-exporter": {"projectId": 999}}))
        self.assertEqual({"webcraft", "webcraft-essentials"},
                         {name for name, project in release.load_projects(self.repo).items() if "gradleProject" in project})
        args = self.arguments("--mod", "webcraft", "--minecraft-version", "26.1.2", "--build-only")
        with patch("release.prepare") as prepare:
            release.execute(self.repo, args, None)
        project = prepare.call_args.args[3]
        self.assertEqual("[26.1.2]", project["minecraftRange"])
        self.assertIn("webcraft_exporter.mixins.json", project["requiredEntries"])
        self.assertNotIn("org/lwjgl/cuda/CU.class", project["requiredEntries"])

        args = self.arguments("--mod", "webcraft", "--minecraft-version", "26.1.2", "--dry-run")
        with contextlib.redirect_stdout(io.StringIO()) as output:
            release.execute(self.repo, args, None)
        plan = json.loads(output.getvalue())
        self.assertEqual("webcraft-mc26-1-2/v1.0.0-beta.1", plan["tag"])
        self.assertEqual(["26.1.2", "NeoForge", "Client", "Server"], plan["gameVersionNames"])
        self.assertEqual("MIT", plan["license"])

    def test_selects_independent_beta_ranges_with_two_tags_on_one_commit(self):
        first = self.change("modules/webcraft/core/file", "feat: first WebCraft change")
        git(self.repo, "tag", "webcraft/v1.0.0-beta.1", first)
        git(self.repo, "tag", "webcraft-essentials/v1.0.0-alpha.1", first)
        git(self.repo, "tag", "v99.0.0", first)
        latest = self.change("modules/webcraft/essentials/features", "fix: essentials behavior")
        for name, previous in [("webcraft", "webcraft/v1.0.0-beta.1"),
                               ("webcraft-essentials", "webcraft-essentials/v1.0.0-alpha.1")]:
            releases = history(self.repo, self.projects[name], latest)
            self.assertEqual([previous], [tag.name for tag in releases])
            self.assertEqual(f"{first}..{latest}", revision_range(self.repo, latest, releases[-1]))
        self.assertEqual(f"{self.base}..{latest}", revision_range(self.repo, latest, None))
        with self.assertRaisesRegex(ReleaseError, "newer"):
            release.ensure_new_tag(self.repo, self.projects["webcraft"], "1.0.0-beta.1")

    @unittest.skipUnless(os.environ.get("UNIVERSIUM_GIT_CLIFF") or shutil.which("git-cliff"), "git-cliff is not installed")
    def test_real_git_cliff_filters_shared_paths_and_both_sides_of_renames(self):
        first = self.change("modules/webcraft/core/src/main/java/com/universium/webcraft/api/Channel.java",
                            "feat: introduce shared channel")
        git(self.repo, "tag", "webcraft/v1.0.0-alpha.1", first)
        git(self.repo, "tag", "webcraft-essentials/v1.0.0-alpha.1", first)
        self.change("modules/webcraft/core/private", "older informal core message")
        self.change("modules/webcraft/exporter/client", "fix: renderer-only change")
        k = "modules/webcraft/core/src/main/java/com/universium/webcraft/api/Channel.java"
        moved = "modules/webcraft/essentials/Channel.java"
        git(self.repo, "mv", k, moved)
        self.commit("refactor!: move the shared channel")
        head = self.change("settings.gradle", "build: update a shared project setting")
        cli = cliff_executable(os.environ.get("UNIVERSIUM_GIT_CLIFF"))
        results = {mod: notes(self.repo, cli, project, f"{first}..{head}")
                   for mod, project in self.projects.items() if "loaders" not in project}
        self.assertIn("older informal core message", results["webcraft"])
        self.assertIn("Other changes", results["webcraft"])
        for mod in ("webcraft", "webcraft-essentials"):
            self.assertIn("**Breaking:** move the shared channel", results[mod])
            self.assertNotIn("introduce shared channel", results[mod])
            self.assertIn("update a shared project setting", results[mod])
        self.assertIn("renderer-only change", results["webcraft"])
        self.assertNotIn("renderer-only change", results["webcraft-essentials"])

    def test_dry_run_changes_no_files_and_needs_no_transport_or_token(self):
        self.change("build.gradle", "build: shared task")
        before = git(self.repo, "status", "--porcelain")
        with contextlib.ExitStack() as stack:
            stack.enter_context(patch("release.CurseForge", side_effect=AssertionError))
            stack.enter_context(patch("release.secret", side_effect=AssertionError))
            output = stack.enter_context(contextlib.redirect_stdout(io.StringIO()))
            release.execute(self.repo, self.arguments("--mod", "webcraft", "--dry-run"), None)
            plan = json.loads(output.getvalue())
        self.assertEqual("1.0.0-beta.1", plan["version"])
        self.assertEqual("beta", plan["releaseType"])
        self.assertIsNone(plan["projectId"])
        self.assertEqual(before, git(self.repo, "status", "--porcelain"))
        self.assertFalse((self.repo / "releases/output").exists())
        self.assertEqual("", git(self.repo, "tag"))

    def test_selects_each_modules_authoritative_version(self):
        project = self.projects["webcraft-essentials"]
        path = self.repo / project["directory"] / "gradle.properties"
        path.write_text(path.read_text().replace("modVersion=1.0.0-beta.1", "modVersion=1.3.0-rc.2"))
        self.commit("build: independent Essentials version")
        for name, version in (("webcraft", "1.0.0-beta.1"), ("webcraft-essentials", "1.3.0-rc.2")):
            plan = release.plan_for(self.repo, self.arguments("--mod", name, "--dry-run"),
                                    self.projects, self.projects[name])
            self.assertEqual(version, plan["version"])
            self.assertEqual("beta", plan["releaseType"])

    def test_matching_publish_and_dry_run_are_rejected(self):
        with contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit) as failure:
            self.arguments("--mod", "webcraft", "--dry-run", "--publish")
        self.assertEqual(2, failure.exception.code)

    def test_concurrent_same_version_lock_is_rejected(self):
        with release.locked(self.repo, "webcraft", "1.0.0-beta.1"):
            with self.assertRaisesRegex(ReleaseError, "already locked"):
                with release.locked(self.repo, "webcraft", "1.0.0-beta.1"):
                    self.fail("overlapping lock acquired")
            with release.locked(self.repo, "webcraft-essentials", "1.0.0-beta.1"):
                pass

    def test_local_token_is_data_and_environment_takes_priority(self):
        path = self.repo / "release.local.properties"
        path.write_text("# Fixture\nCURSEFORGE_UPLOAD_TOKEN=fixture-$(not-executed)\n")
        self.assertEqual(TOKEN, secret(self.repo, TOKEN))
        self.assertEqual("fixture-$(not-executed)", secret(self.repo, None))
        with self.assertRaises(ReleaseError):
            secret(self.repo, "")

    def test_project_id_validation_and_missing_id_prevents_any_network(self):
        self.change("build.gradle", "build: shared task")
        args = self.arguments("--mod", "webcraft", "--publish")
        with patch("release.CurseForge", side_effect=AssertionError):
            with self.assertRaisesRegex(ReleaseError, "verified CurseForge projectId"):
                release.execute(self.repo, args, TOKEN)
        release.write_json(self.repo / "release.local.json", {"webcraft": {"projectId": True}})
        with self.assertRaisesRegex(ReleaseError, "positive"):
            release.load_projects(self.repo)

    def test_dependencies_require_compatible_tag_and_id_and_slug(self):
        head = self.change("modules/webcraft/core/file", "feat: add core API")
        target = self.projects["webcraft"]
        target["curseforge"].update(projectId=123, slug="fixture-core")
        essentials = self.projects["webcraft-essentials"]
        git(self.repo, "tag", "webcraft/v1.0.0-beta.0", head)
        with self.assertRaisesRegex(ReleaseError, "compatible"):
            release.relations(self.repo, essentials, self.projects, head)
        git(self.repo, "tag", "webcraft/v1.0.0-beta.1", head)
        self.assertEqual([{"slug": "fixture-core", "projectID": 123, "type": "requiredDependency"}],
                         release.relations(self.repo, essentials, self.projects, head))
        self.assertEqual([], release.relations(self.repo, target, self.projects, head))

    def test_hash_and_internal_mod_metadata_reject_wrong_artifact(self):
        project = self.projects["webcraft"]
        jar = self.repo / "webcraft-1.0.0-beta.1.jar"
        template = '''
modLoader="javafml"
license="All Rights Reserved"
[[mods]]
modId="webcraft_core"
version="{version}"
[[dependencies.webcraft_core]]
modId="minecraft"
type="required"
versionRange="[1.21.1,1.21.2)"
side="BOTH"
[[dependencies.webcraft_core]]
modId="neoforge"
type="required"
versionRange="[21.1.230,)"
side="BOTH"
'''
        for version in ("1.0.0-beta.2", "1.0.0-beta.1"):
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("META-INF/neoforge.mods.toml", template.format(version=version))
                for entry in project["requiredEntries"]:
                    archive.writestr(entry, b"entry fixture")
            if version.endswith(".2"):
                with self.assertRaisesRegex(ReleaseError, "version disagrees"):
                    verify_artifact(jar, project, "1.0.0-beta.1", self.projects, self.repo)
        verify_artifact(jar, project, "1.0.0-beta.1", self.projects, self.repo)
        with self.assertRaisesRegex(ReleaseError, "Expected production"):
            verify_artifact(self.repo / "webcraft-test.jar", project, "1.0.0-beta.1", self.projects, self.repo)

    def test_failed_build_prevents_upload(self):
        self.change("build.gradle", "build: shared task")
        release.write_json(self.repo / "release.local.json", {"webcraft": {"projectId": 123}})
        with contextlib.ExitStack() as stack:
            stack.enter_context(patch("release.cliff_executable", return_value="fixture"))
            stack.enter_context(patch("release.notes", return_value="Changes."))
            stack.enter_context(patch("release.build_artifact", side_effect=ReleaseError("Gradle failed.")))
            stack.enter_context(patch("release.CurseForge", side_effect=AssertionError))
            with self.assertRaisesRegex(ReleaseError, "Gradle failed"):
                release.execute(self.repo, self.arguments("--mod", "webcraft", "--publish"), TOKEN)
        self.assertEqual("", git(self.repo, "tag"))

    def test_failed_finalization_and_duplicate_attempt_do_not_repeat_post(self):
        head = self.change("build.gradle", "build: shared task")
        archive = self.repo / "fake.jar"
        archive.write_bytes(b"fixture")
        plan = {"mod": "webcraft", "version": "1.0.0-beta.1", "commit": head, "tag": "webcraft/v1.0.0-beta.1",
                "sha256": hashlib.sha256(b"fixture").hexdigest(), "projectId": 123, "manualRelease": False}
        transport = FakeTransport([(200, b'{"id":456}')])
        client = CurseForge(TOKEN, transport)
        with release.locked(self.repo, "webcraft", plan["version"]) as journal:
            with patch("release.finalize", side_effect=ReleaseError("simulated tag failure")):
                with self.assertRaises(ReleaseError):
                    release.submit(self.repo, journal, client, plan, archive, {})
            saved = release.json_file(journal)
            self.assertEqual("uploaded", saved["status"])
            self.assertEqual(456, saved["fileId"])
            with contextlib.redirect_stdout(io.StringIO()):
                release.finalize(self.repo, journal, saved)
            with self.assertRaisesRegex(ReleaseError, "already recorded"):
                release.submit(self.repo, journal, client, plan, archive, {})
        self.assertEqual(head, git(self.repo, "rev-parse", plan["tag"] + "^{commit}"))
        self.assertEqual(1, len(transport.requests))
        self.assertNotIn(TOKEN, journal.read_text())

    def test_timeout_blocks_retry_and_can_record_manually_verified_file_id(self):
        head = self.change("build.gradle", "build: shared task")
        artifact = self.repo / "fake.jar"
        artifact.write_bytes(b"fixture")
        plan = {"mod": "webcraft", "version": "1.0.0-beta.1", "commit": head, "tag": "webcraft/v1.0.0-beta.1",
                "sha256": hashlib.sha256(b"fixture").hexdigest(), "projectId": 123, "manualRelease": False}
        transport = FakeTransport([TimeoutError("secret response")])
        with release.locked(self.repo, "webcraft", plan["version"]) as journal:
            with self.assertRaises(UploadError):
                release.submit(self.repo, journal, CurseForge(TOKEN, transport), plan, artifact, {})
            self.assertEqual("indeterminate", release.json_file(journal)["status"])
            with self.assertRaisesRegex(ReleaseError, "already recorded"):
                release.submit(self.repo, journal, CurseForge(TOKEN, transport), plan, artifact, {})
        self.assertEqual(1, len(transport.requests))
        with contextlib.redirect_stdout(io.StringIO()):
            release.execute(self.repo, self.arguments("--mod", "webcraft", "--version", plan["version"],
                                                      "--finalize", "--recover-file-id", "987"), None)
        self.assertEqual(987, release.json_file(journal)["fileId"])
        self.assertEqual(head, git(self.repo, "rev-parse", plan["tag"] + "^{commit}"))


class BranchMods(unittest.TestCase):
    """Mods released per loader from a commit of their branch."""

    commit, arguments = Fixture.commit, Fixture.arguments

    def setUp(self):
        Fixture.setUp(self)
        for name in ("astra-fabrica", "astra-navis"):
            (self.repo / "modules" / name / "gradle.properties").write_text("modVersion=0.1.0-alpha.1\n")
        self.released = self.commit("build: alpha versions")

    def run_release(self, *args):
        with contextlib.redirect_stdout(io.StringIO()) as output:
            release.execute(self.repo, self.arguments(*args), TOKEN)
        return output.getvalue()

    def plans(self, *args):
        text, decoder, result = self.run_release(*args, "--dry-run").strip(), json.JSONDecoder(), []
        while text:
            plan, end = decoder.raw_decode(text)
            result.append(plan)
            text = text[end:].strip()
        return result

    def test_every_loader_and_version_gets_its_own_stream_from_the_branch(self):
        for name in ("astra-fabrica", "astra-navis"):
            (self.repo / "modules" / name / "gradle.properties").write_text("modVersion=9.9.9\n")
        plans = self.plans("--mod", "astra-navis", "--ref", self.released)
        self.assertEqual(6, len({plan["tag"] for plan in plans}))
        self.assertEqual({"0.1.0-alpha.1"}, {plan["version"] for plan in plans})
        self.assertEqual({"alpha"}, {plan["releaseType"] for plan in plans})
        self.assertEqual({self.released}, {plan["commit"] for plan in plans})
        one = self.plans("--mod", "astra-navis", "--ref", self.released, "--loader", "fabric",
                         "--minecraft-version", "26.4.1")
        self.assertEqual(["astra-navis-fabric-mc26-4-1/v0.1.0-alpha.1"], [plan["tag"] for plan in one])
        self.assertEqual(["26.4.1", "Fabric", "Client", "Server"], one[0]["gameVersionNames"])
        with self.assertRaisesRegex(ReleaseError, "requires releaseType alpha"):
            self.plans("--mod", "astra-navis", "--ref", self.released, "--release-type", "beta")

    def test_a_module_missing_from_the_ref_and_unequal_versions_stop(self):
        with self.assertRaisesRegex(ReleaseError, "not committed"):
            self.plans("--mod", "astra-navis", "--ref", self.orphan())
        (self.repo / "modules/astra-fabrica/gradle.properties").write_text("modVersion=0.2.0\n")
        head = self.commit("build: Fabrica moves on")
        with self.assertRaisesRegex(ReleaseError, "same version"):
            self.plans("--mod", "astra-navis", "--ref", head)

    def orphan(self):
        tree = subprocess.check_output(["git", "mktree"], cwd=self.repo, input="", encoding="utf-8").strip()
        return git(self.repo, "commit-tree", tree, "-m", "chore: empty")

    def test_publishing_needs_the_dependency_and_skips_what_is_published(self):
        args = ("--mod", "astra-navis", "--ref", self.released, "--publish", "--loader", "neoforge",
                "--minecraft-version", "26.3")
        with patch("release.CurseForge", side_effect=AssertionError):
            with self.assertRaisesRegex(ReleaseError, "Publish astra-fabrica 0.1.0-alpha.1"):
                self.run_release(*args)
            git(self.repo, "tag", "astra-navis-neoforge-mc26-3/v0.1.0-alpha.1", self.released)
            self.assertIn("Already published", self.run_release(*args))

    def test_loader_metadata_is_checked(self):
        projects = release_loaders.specialize(release.load_projects(self.repo), "fabric", "26.3")
        project = projects["astra-navis"]
        jar = self.repo / "astra-navis-1.0.0-fabric-26.3.jar"
        metadata = {"id": "astranavis", "version": "1.0.0", "license": "MIT",
                    "depends": {"minecraft": "26.3", "astrafabrica": "*"}}

        def write(data, native=True):
            with zipfile.ZipFile(jar, "w") as archive:
                archive.writestr("fabric.mod.json", json.dumps(data))
                archive.writestr("META-INF/LICENSE", "MIT")
                if native:
                    archive.writestr("astranavis/native/windows-x86_64/astranavis_native.dll", b"x")

        write(metadata)
        release_loaders.verify(jar, project, "1.0.0", projects)
        self.assertEqual(["windows-x86_64"], release_loaders.native_platforms(jar, project))
        for data, native, message in [
                ({**metadata, "depends": {"minecraft": "26.3"}}, True, "does not require"),
                ({**metadata, "version": "0.9.0"}, True, "version disagrees"),
                ({**metadata, "depends": {"minecraft": "26.4.1", "astrafabrica": "*"}}, True, "Minecraft version"),
                (metadata, False, "native library")]:
            write(data, native)
            with self.assertRaisesRegex(ReleaseError, message):
                release_loaders.verify(jar, project, "1.0.0", projects)
        for loader, entry, required in [("neoforge", "META-INF/neoforge.mods.toml", 'type = "required"'),
                                        ("forge", "META-INF/mods.toml", "mandatory=true")]:
            view = release_loaders.specialize(release.load_projects(self.repo), loader, "26.3")
            target = self.repo / f"astra-navis-1.0.0-{loader}-26.3.jar"
            document = ('modLoader="javafml"\nlicense = "MIT"\n[[mods]]\nmodId = "astranavis"\nversion = "1.0.0"\n'
                        + "".join(f'[[dependencies.astranavis]]\n  modId="{mod}"\n  {required}\n'
                                  f'  versionRange="{spec}"\n'
                                  for mod, spec in [("minecraft", "[26.3]"), ("astrafabrica", "[0.1.0,)")]))
            with zipfile.ZipFile(target, "w") as archive:
                archive.writestr(entry, document)
                archive.writestr("META-INF/LICENSE", "MIT")
                archive.writestr("astranavis/native/windows-x86_64/astranavis_native.dll", b"x")
            release_loaders.verify(target, view["astra-navis"], "1.0.0", view)


class FakeTransport:
    def __init__(self, responses):
        self.responses = iter(responses)
        self.requests = []

    def __call__(self, host, timeout):
        assert host == "minecraft.curseforge.com"
        assert timeout == 60
        return self

    def request(self, method, path, *, body, headers):
        self.requests.append((method, path, body, headers))

    def getresponse(self):
        result = next(self.responses)
        if isinstance(result, Exception):
            raise result
        self.status, self.body = result
        return self

    def read(self, length):
        return self.body[:length]

    def close(self):
        pass


class Contracts(unittest.TestCase):
    def test_native_commands_do_not_inherit_the_author_token(self):
        with patch.dict(os.environ, {"CURSEFORGE_UPLOAD_TOKEN": TOKEN}):
            with patch("release_history.subprocess.run", return_value=SimpleNamespace(returncode=0, stdout="ok")) as child:
                run(ROOT, ["fixture"])
        self.assertNotIn(TOKEN, child.call_args.kwargs["env"].values())

    def test_prerelease_mapping_conflicts_and_invalid_versions(self):
        for version, expected in [("1.0.0", "release"), ("1.0.0-alpha.2", "alpha"),
                                  ("1.0.0-beta.1", "beta"), ("1.0.0-rc.3", "beta")]:
            self.assertEqual(expected, release_type(version))
        for version in ["1.0", "01.0.0", "1.0.0-preview.1", "1.0.0-beta.01", "v1.0.0"]:
            with self.assertRaises(ReleaseError):
                release_type(version)
        with self.assertRaisesRegex(ReleaseError, "requires"):
            release_type("1.0.0-beta.1", "release")

    def test_cumulative_notes_are_idempotent_and_keep_older_authored_text(self):
        existing = "# Changelog\n\n## [0.2.0] - 2025-01-01\n\nManual notes.\n"
        merged = merge_sections(existing, [("0.3.0", "## 0.3.0\n\nNew.\n"), ("0.2.0", "Overwrite")])
        self.assertIn("Manual notes.", merged)
        self.assertNotIn("Overwrite", merged)
        self.assertEqual(merged, merge_sections(merged, [("0.3.0", "Different generated text")]))

    def test_exact_game_versions_and_multipart_upload(self):
        catalog = b'[{"id":12,"name":"1.21.1"},{"id":13,"name":"NeoForge"},{"id":14,"name":"Client"}]'
        transport = FakeTransport([(200, catalog), (200, b'{"id":88}')])
        client = CurseForge(TOKEN, transport)
        ids = client.game_versions(["1.21.1", "NeoForge", "Client"], {})
        dependency = {"slug": "fixture", "projectID": "42", "type": "requiredDependency"}
        plan = {"version": "1.0.0-beta.1", "releaseType": "beta", "manualRelease": True}
        metadata = release.metadata_for({"name": "Fixture"}, plan, "notes", ids, [dependency])
        self.assertEqual(88, client.upload(123, "fixture.jar", b"fixture-data", metadata))
        method, path, body, headers = transport.requests[1]
        self.assertEqual(("POST", "/api/projects/123/upload-file"), (method, path))
        self.assertEqual(TOKEN, headers["X-Api-Token"])
        self.assertIn('name="metadata"', body[0].decode())
        self.assertEqual([12, 13, 14], json.loads(body[1])["gameVersions"])
        self.assertEqual({"projects": [dependency]}, json.loads(body[1])["relations"])
        self.assertTrue(json.loads(body[1])["isMarkedForManualRelease"])
        self.assertIn('name="file"; filename="fixture.jar"', body[2].decode())
        self.assertEqual(b"fixture-data", body[3])
        self.assertEqual(str(sum(map(len, body))), headers["Content-Length"])

    def test_http_errors_never_follow_redirects_or_log_response_content(self):
        for status, uncertain in [(302, True), (401, False), (403, False), (404, False),
                                  (429, False), (500, True), (200, True)]:
            with self.subTest(status=status):
                transport = FakeTransport([(status, json.dumps({"message": TOKEN}).encode())])
                with self.assertRaises(UploadError) as raised:
                    CurseForge(TOKEN, transport).upload(123, "fixture.jar", b"fixture", {})
                self.assertEqual(uncertain, raised.exception.indeterminate)
                self.assertNotIn(TOKEN, str(raised.exception))
                self.assertEqual(1, len(transport.requests))


if __name__ == "__main__":
    unittest.main()
