"""Use Gradle's production artifact output and verify the installed mod metadata."""

import hashlib
import os
import re
import shutil
import tempfile
import zipfile
from pathlib import Path

import release_loaders
from release_history import ReleaseError, run


def properties(path):
    return {key.strip(): value.strip()
            for line in path.read_text(encoding="utf-8-sig").splitlines()
            if "=" in line and not line.lstrip().startswith(("#", "!"))
            for key, value in [line.split("=", 1)]}


def metadata_sections(source, name):
    # Release metadata uses NeoForge's array-of-tables and single-line quoted fields.
    tables = re.split(r"(?m)^\s*\[\[([a-zA-Z0-9_.-]+)\]\][^\S\n]*\n", source)
    for kind, body in zip(tables[1::2], tables[2::2]):
        if kind == name:
            yield dict(re.findall(r"(?m)^\s*([a-zA-Z0-9]+)\s*=\s*\"([^\"\r\n]*)\"", body))


def verify_artifact(artifact, project, version, projects, source):
    filename = f'{project["archive"]}-{version}.jar'
    if artifact.name != filename or not artifact.is_file() or artifact.is_symlink():
        raise ReleaseError(f"Expected production archive {filename}.")
    try:
        with zipfile.ZipFile(artifact) as jar:
            names = jar.namelist()
            if len(names) != len(set(names)):
                raise ReleaseError("The JAR has duplicate entries.")
            if (not set(project["requiredEntries"]).issubset(names)
                    or any(name.startswith(prefix) for name in names for prefix in project["excludedEntries"])):
                raise ReleaseError("The JAR has missing required entries or includes code for a different distribution.")
            metadata = jar.getinfo("META-INF/neoforge.mods.toml")
            if metadata.file_size > 256 * 1024:
                raise ReleaseError("The JAR's NeoForge metadata is too large.")
            document = jar.read(metadata).decode("utf-8")
            if jar.testzip() is not None:
                raise ReleaseError("The JAR has an entry with an invalid checksum.")
    except (OSError, KeyError, zipfile.BadZipFile, UnicodeError) as error:
        raise ReleaseError("The production JAR is unreadable or lacks NeoForge metadata.") from error
    mods = list(metadata_sections(document, "mods"))
    if len(mods) != 1 or mods[0].get("modId") != project["modId"] or mods[0].get("version") != version:
        raise ReleaseError("The JAR's mod ID or version disagrees with the release plan.")
    license_name = project.get("license")
    header = document.split("[[", 1)[0]
    if license_name and not re.search(r'^license\s*=\s*"' + re.escape(license_name) + r'"\s*$', header, re.MULTILINE):
        raise ReleaseError("The JAR license disagrees with the release registry.")
    if not re.search(r'(?m)^\s*modLoader\s*=\s*"javafml"', document):
        raise ReleaseError("The JAR does not declare the expected JavaFML loader.")
    sections = list(metadata_sections(document, "dependencies." + project["modId"]))
    dependencies = {item.get("modId"): item for item in sections if item.get("type") == "required"}
    if len(dependencies) != sum(item.get("type") == "required" for item in sections):
        raise ReleaseError("The JAR has duplicate required dependencies.")
    expected = {"minecraft": project["minecraftRange"]}
    environments = set(project["gameVersions"]) & {"Client", "Server"}
    side = "BOTH" if len(environments) == 2 else next(iter(environments), "").upper()
    neo = dependencies.get("neoforge", {})
    if (neo.get("side") != side or dependencies.get("minecraft", {}).get("side") != side
            or neo.get("versionRange") != project["neoForgeRange"]):
        raise ReleaseError("The JAR's Minecraft or NeoForge environment disagrees with the release plan.")
    for relation in project["dependencies"]:
        if relation["type"] == "requiredDependency":
            expected[projects[relation["mod"]]["modId"]] = properties(
                source / project["directory"] / "gradle.properties")[relation["rangeProperty"]]
    for mod_id, required in expected.items():
        if dependencies.get(mod_id, {}).get("versionRange") != required:
            raise ReleaseError(f"The JAR has an unexpected required range for {mod_id}.")
    if dependencies.keys() != expected.keys() | {"neoforge"}:
        raise ReleaseError("The JAR has an unexpected required dependency.")


def digest(path):
    checksum = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            checksum.update(chunk)
    return checksum.hexdigest()


def gradle(source, project, offline):
    tasks = [project["gradleProject"] + ":" + task for task in project["tasks"]]
    wrapper = source / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if not wrapper.is_file():
        raise ReleaseError("The build source needs the committed Gradle Wrapper.")
    launcher = ["cmd.exe", "/d", "/c", "gradlew.bat"] if os.name == "nt" else ["sh", "./gradlew"]
    target = project.get("minecraftTarget")
    target_args = [f"-PminecraftVersion={target}"] if target else []
    run(source, [*launcher, "--console=plain", *target_args, *tasks, *(["--offline"] if offline else [])], capture=False)


def build_artifact(repo, destination, project, projects, version, commit, *, working_tree, offline):
    def build_loader(source):
        # A mod it needs is built first from the same source: the build takes its JAR from there.
        for relation in project["dependencies"]:
            release_loaders.build(source, projects[relation["mod"]], offline)
        release_loaders.build(source, project, offline)
        name = release_loaders.artifact_name(project, version)
        artifact = release_loaders.output_directory(source, project) / name
        if project.get("loaderRoot") and project["loader"] == "neoforge":
            # The root build does not name the loader in its JAR; the released file does.
            artifact = artifact.with_name(f'{project["archive"]}-{version}.jar').rename(artifact)
        release_loaders.verify(artifact, project, version, projects)
        target = destination / name
        shutil.copyfile(artifact, target)
        return target

    def build(source):
        if "loader" in project:
            return build_loader(source)
        gradle(source, project, offline)
        name = f'{project["archive"]}-{version}.jar'
        output = source / project["directory"] / "build"
        if target := project.get("minecraftTarget"):
            output /= "mc" + target
        output /= "release-artifact"
        # releaseArtifact runs on every invocation, copying only the selected Jar task output.
        if not output.is_dir() or sorted(path.name for path in output.iterdir()) != [name]:
            raise ReleaseError("Gradle did not stage exactly the expected production JAR.")
        artifact = output / name
        verify_artifact(artifact, project, version, projects, source)
        target = destination / name
        shutil.copyfile(artifact, target)
        return target

    if working_tree:
        return build(repo)
    with tempfile.TemporaryDirectory(prefix="universium-release-") as directory:
        scratch = Path(directory)
        archive = scratch / "source.zip"
        run(repo, ["git", "archive", "--format=zip", "-o", str(archive), commit])
        source = scratch / "source"
        with zipfile.ZipFile(archive) as snapshot:
            snapshot.extractall(source)
        return build(source)
