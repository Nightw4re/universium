"""Mods released as one JAR per mod loader and Minecraft version, built from a commit of their own branch."""

import json
import os
import re
import zipfile

from release_history import ReleaseError, run

LOADERS = {"neoforge": "NeoForge", "fabric": "Fabric", "forge": "Forge"}
METADATA = {"neoforge": "META-INF/neoforge.mods.toml", "fabric": "fabric.mod.json", "forge": "META-INF/mods.toml"}


def targets(project):
    return [(loader, version) for loader, versions in project["loaders"].items() for version in versions]


def game_versions(loader, minecraft):
    return [minecraft, LOADERS[loader], "Client", "Server"]


def build_tasks(project, loader):
    """The Gradle tasks that make the shipped jar."""
    if project.get("loaderRoot"):
        # Mods that share one Gradle build per loader name their project in it.
        return [project["gradleProject"] + ":build"]
    if loader == "neoforge" and project.get("layout") != "single":
        # Not a plain `build`: that also compiles `common` against vanilla, which is never shipped and needs
        # access that only the loader builds are given.
        return [":core:test", ":neoforge:build"]
    return ["build"]


def specialize(projects, loader, minecraft):
    """The registry as seen by one loader and Minecraft version."""
    result = {}
    for name, project in projects.items():
        if "loaders" not in project or minecraft not in project["loaders"].get(loader, []):
            result[name] = project
            continue
        stream = project["tagPrefix"].removesuffix("/v")
        result[name] = {**project, "loader": loader, "minecraftTarget": minecraft,
                        "tagPrefix": f'{stream}-{loader}-mc{minecraft.replace(".", "-")}/v',
                        "gameVersions": game_versions(loader, minecraft), **project.get("loaderSettings", {})}
        result[name]["tasks"] = build_tasks(result[name], loader)
    return result


def artifact_name(project, version):
    if "loader" not in project:
        return f'{project["archive"]}-{version}.jar'
    return f'{project["archive"]}-{version}-{project["loader"]}-{project["minecraftTarget"]}.jar'


def external_relations(project):
    return [dict(relation) for relation in project.get("external", {}).get(project.get("loader"), [])]


def read_committed(repo, commit, path):
    """The text of a file as committed, or None."""
    if not run(repo, ["git", "ls-tree", "--name-only", commit, "--", path]).strip():
        return None
    return run(repo, ["git", "show", f"{commit}:{path}"])


def output_directory(source, project):
    directory = source / project["directory"]
    if root := project.get("loaderRoot"):
        if project["loader"] != "neoforge":
            directory = source / root / project["loader"] / project["gradleProject"].lstrip(":")
        return directory / "build" / ("mc" + project["minecraftTarget"]) / "libs"
    if project.get("layout") == "single":
        return directory / "build" / "libs"
    return directory / project["loader"] / "build" / ("mc" + project["minecraftTarget"]) / "libs"


def build(source, project, offline):
    """Runs `gradlew build` for one mod. NeoForge builds use the root wrapper, the other loaders their own."""
    loader, minecraft = project["loader"], project["minecraftTarget"]
    needed = project.get("requiresEnvironment")
    if needed and not os.environ.get(needed):
        raise ReleaseError(f'Set {needed} to build {project["name"]}.')
    if root := project.get("loaderRoot"):
        home, selection = source if loader == "neoforge" else source / root / loader, []
    elif loader == "neoforge":
        home, selection = source, ["-p", project["directory"]]
    else:
        home, selection = source / project["directory"] / loader, []
    wrapper = home / ("gradlew.bat" if os.name == "nt" else "gradlew")
    if not wrapper.is_file():
        raise ReleaseError(f'The build source of {project["name"]} has no Gradle Wrapper for {loader}.')
    launcher = ["cmd.exe", "/d", "/c", str(wrapper)] if os.name == "nt" else ["sh", str(wrapper)]
    # No daemon: one left running would hold files of the temporary source.
    run(home, [*launcher, "--console=plain", "--no-daemon", *selection, f"-PminecraftVersion={minecraft}",
               *project["tasks"], *(["--offline"] if offline else [])], capture=False)


def _tables(document, name):
    parts = re.split(r"(?m)^\s*\[\[([a-zA-Z0-9_.-]+)\]\][^\S\n]*(?:\n|$)", document.replace("\r\n", "\n"))
    for kind, body in zip(parts[1::2], parts[2::2]):
        if kind == name:
            fields = re.findall(r'(?m)^\s*([a-zA-Z0-9]+)\s*=\s*(?:"([^"\n]*)"|(true|false))', body)
            yield {key: text or flag for key, text, flag in fields}


def _read_metadata(document, project):
    """Mod id, version, license, Minecraft requirement and required mods, as the loader reads them."""
    if project["loader"] == "fabric":
        data = json.loads(document)
        depends = data.get("depends", {})
        return data.get("id"), data.get("version"), data.get("license"), depends.get("minecraft"), set(depends)
    header = re.split(r"(?m)^\s*\[\[", document, maxsplit=1)[0]
    license_name = re.search(r'(?m)^\s*license\s*=\s*"([^"]*)"', header)
    mods = [mod for mod in _tables(document, "mods") if not mod.get("modId", "").endswith("_gametest")]
    if len(mods) != 1:
        raise ReleaseError("The JAR must declare exactly one mod.")
    required = {}
    for dependency in _tables(document, "dependencies." + project["modId"]):
        if dependency.get("type") == "required" or dependency.get("mandatory") == "true":
            required[dependency.get("modId")] = dependency.get("versionRange")
    return (mods[0].get("modId"), mods[0].get("version"), license_name and license_name.group(1),
            required.get("minecraft"), set(required))


def _covers(requirement, minecraft):
    """Whether a requirement such as 26.3, [26.3] or [26.3, 26.4) names this Minecraft version."""
    if requirement in (minecraft, f"[{minecraft}]"):
        return True
    match = re.fullmatch(r"\[\s*([0-9.]+)\s*,\s*([0-9.]+)\s*\)", requirement or "")
    if not match:
        return False
    low, high, wanted = (tuple(map(int, text.split("."))) for text in (*match.groups(), minecraft))
    return low <= wanted < high


def native_platforms(artifact, project):
    prefix = project.get("nativeDirectory")
    if not prefix:
        return []
    with zipfile.ZipFile(artifact) as jar:
        return sorted({name[len(prefix):].split("/", 1)[0] for name in jar.namelist()
                       if name.startswith(prefix) and not name.endswith("/")})


def verify(artifact, project, version, projects):
    if artifact.name != artifact_name(project, version) or not artifact.is_file() or artifact.is_symlink():
        raise ReleaseError(f"Expected production archive {artifact_name(project, version)}.")
    try:
        with zipfile.ZipFile(artifact) as jar:
            names = jar.namelist()
            if len(names) != len(set(names)):
                raise ReleaseError("The JAR has duplicate entries.")
            if "META-INF/LICENSE" not in names:
                raise ReleaseError("The JAR lacks its license.")
            document = jar.read(METADATA[project["loader"]]).decode("utf-8")
            if jar.testzip() is not None:
                raise ReleaseError("The JAR has an entry with an invalid checksum.")
        mod_id, mod_version, license_name, minecraft, required = _read_metadata(document, project)
    except (OSError, KeyError, ValueError, zipfile.BadZipFile) as error:
        raise ReleaseError(f'The production JAR is unreadable or lacks {project["loader"]} metadata.') from error
    if mod_id != project["modId"] or mod_version != version:
        raise ReleaseError("The JAR's mod ID or version disagrees with the release plan.")
    if license_name != project["license"]:
        raise ReleaseError("The JAR license disagrees with the release registry.")
    if not _covers(minecraft, project["minecraftTarget"]):
        raise ReleaseError("The JAR's Minecraft version disagrees with the release plan.")
    for relation in project["dependencies"]:
        if relation["type"] == "requiredDependency" and projects[relation["mod"]]["modId"] not in required:
            raise ReleaseError(f'The JAR does not require {relation["mod"]}.')
    if project.get("nativeDirectory") and not native_platforms(artifact, project):
        raise ReleaseError("The JAR lacks its native library.")
