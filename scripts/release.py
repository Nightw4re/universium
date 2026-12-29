"""Local release orchestration. Only --publish can send an upload."""

import argparse
import hashlib
import json
import os
import re
import sys
import tempfile
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path, PurePosixPath

import release_loaders
from curseforge import CurseForge, TOKEN_NAME, UploadError, positive_id, secret
from release_build import build_artifact, digest, properties
from release_history import (
    ReleaseError, clean, cliff_executable, cumulative, git, history, notes,
    release_type, revision_range, section, tags, version_key,
)

ROOT = Path(__file__).resolve().parents[1]
NAME = re.compile(r"[a-z0-9][a-z0-9-]*")
SHA = re.compile(r"[0-9a-f]{40,64}")
OUTPUT = Path("releases/output")
CLIFF_COPY = "releases/tools/git-cliff-2.14.2/git-cliff-2.14.2/git-cliff.exe"
TYPES = {"requiredDependency", "optionalDependency", "embeddedLibrary", "incompatible", "tool"}


def json_file(path):
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (OSError, ValueError):
        raise ReleaseError(f"Cannot read valid JSON from {path.name}.") from None


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", newline="\n", prefix=".release-",
                                         dir=path.parent, delete=False) as handle:
            temporary = Path(handle.name)
            handle.write(text)
            handle.flush()
            os.fsync(handle.fileno())
        os.replace(temporary, path)
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def write_json(path, data):
    write(path, json.dumps(data, ensure_ascii=False, indent=2) + "\n")


def load_projects(repo):
    registry = json_file(repo / "releases/mods.json")
    if registry.get("schemaVersion") != 1 or not isinstance(registry.get("mods"), dict):
        raise ReleaseError("Unsupported release registry structure.")
    projects = registry["mods"]
    local_file = repo / "release.local.json"
    local = json_file(local_file) if local_file.is_file() else {}
    if not isinstance(local, dict) or set(local) - projects.keys() - {"webcraft-exporter"}:
        raise ReleaseError("release.local.json contains an unknown mod.")
    ids, prefixes = set(), set()
    for name, project in projects.items():
        if not NAME.fullmatch(name) or not NAME.fullmatch(project["archive"]):
            raise ReleaseError("Invalid mod or archive identifier in the release registry.")
        directory = PurePosixPath(project["directory"])
        if (directory.is_absolute() or ".." in directory.parts or "\\" in str(directory)
                or not (repo / directory).resolve().is_relative_to(repo.resolve())):
            raise ReleaseError("A mod directory must be inside the repository.")
        if "loaders" in project:
            if (not project["loaders"] or set(project["loaders"]) - release_loaders.LOADERS.keys()
                    or any(not re.fullmatch(r"[0-9]+(\.[0-9]+)+", v) for vs in project["loaders"].values() for v in vs)):
                raise ReleaseError(f"Invalid loaders for {name}.")
        # A mod can have both: its root Gradle project, and builds per loader for later Minecraft versions.
        if "gradleProject" in project and (not re.fullmatch(r":[a-z0-9-]+(?::[a-z0-9-]+)*", project["gradleProject"])
                or any(not re.fullmatch(r"[a-zA-Z][a-zA-Z0-9]*", task) for task in project["tasks"])
                or "releaseArtifact" not in project["tasks"]):
            raise ReleaseError("Invalid Gradle release project or tasks.")
        variants = project.get("buildVariants", {})
        for release_project in (project, *variants.values()):
            prefix = release_project["tagPrefix"]
            if not re.fullmatch(r"[a-z0-9][a-z0-9-]*/v", prefix) or prefix in prefixes:
                raise ReleaseError("Each mod and Minecraft target needs a distinct, safe release tag prefix.")
            prefixes.add(prefix)
        game_versions = set(project.get("gameVersions", ())).union(*(item["gameVersions"] for item in variants.values()))
        if "loaders" in project:
            game_versions = game_versions.union(*(release_loaders.game_versions(*target)
                                                  for target in release_loaders.targets(project)))
        override = local.get(name, {})
        if not isinstance(override, dict) or set(override) - {"projectId", "slug", "gameVersionIds"}:
            raise ReleaseError(f"Unsupported local CurseForge settings for {name}.")
        project["curseforge"].update(override)
        remote = project["curseforge"]
        project_id, slug = remote.get("projectId"), remote.get("slug")
        if project_id is not None:
            if not positive_id(project_id) or project_id in ids:
                raise ReleaseError(f"Use a distinct, positive CurseForge project ID for {name}.")
            ids.add(project_id)
        if slug is not None and (not isinstance(slug, str) or not NAME.fullmatch(slug)):
            raise ReleaseError(f"Invalid CurseForge project slug for {name}.")
        versions = remote.get("gameVersionIds", {})
        if (not isinstance(versions, dict) or set(versions) - game_versions
                or any(not positive_id(value) for value in versions.values())
                or len(set(versions.values())) != len(versions)):
            raise ReleaseError(f"Invalid gameVersionIds for {name}.")
        for relation in project["dependencies"]:
            if relation["mod"] not in projects or relation["mod"] == name or relation["type"] not in TYPES:
                raise ReleaseError(f"Invalid dependency for {name}.")
    return projects


def in_range(version, spec):
    # The supported Maven ranges use plain endpoints and the same ordered prerelease families as the CLI.
    match = re.fullmatch(r"(\[|\()([^,]+),([^,]+)(\]|\))", spec)
    if not match:
        raise ReleaseError("Dependency ranges require two explicit bounds.")
    left, low, high, right = match.groups()
    key, minimum, maximum = map(version_key, (version, low, high))
    return (minimum < key or (left == "[" and key == minimum)) and (key < maximum or (right == "]" and key == maximum))


def source_properties(repo, project):
    """The module's gradle.properties: of the pinned commit for a branch build, else of the checkout."""
    path = project["directory"] + "/gradle.properties"
    if commit := project.get("sourceCommit"):
        text = release_loaders.read_committed(repo, commit, path)
        if text is None:
            raise ReleaseError(f'{project["name"]} is not committed at {commit[:7]}. Commit it, or select its branch with -Ref.')
        return dict((key.strip(), value.strip()) for key, _, value in
                    (line.partition("=") for line in text.splitlines()) if key.strip() and not key.startswith("#"))
    return properties(repo / path)


def relations(repo, project, projects, commit, version=None):
    result = release_loaders.external_relations(project)
    for dependency in project["dependencies"]:
        target = projects[dependency["mod"]]
        remote = target["curseforge"]
        if not remote.get("projectId") or not remote.get("slug"):
            raise ReleaseError(f'Configure the verified CurseForge ID and slug for {dependency["mod"]}.')
        if dependency["type"] == "requiredDependency" and "loader" in project:
            if not any(tag.version == version for tag in history(repo, target, commit)):
                raise ReleaseError(f'Publish {dependency["mod"]} {version} for {project["loader"]} '
                                   f'{project["minecraftTarget"]} first.')
        elif dependency["type"] == "requiredDependency":
            spec = properties(repo / project["directory"] / "gradle.properties")[dependency["rangeProperty"]]
            if not any(in_range(tag.version, spec) for tag in history(repo, target, commit)):
                raise ReleaseError(f'No compatible release tag for {dependency["mod"]} in {spec} is reachable from this commit.')
        result.append({"slug": remote["slug"], "projectID": remote["projectId"], "type": dependency["type"]})
    return result


@contextmanager
def locked(repo, name, version):
    common = Path(git(repo, "rev-parse", "--path-format=absolute", "--git-common-dir"))
    directory = common / "universium-releases" / name
    directory.mkdir(parents=True, exist_ok=True)
    journal = directory / (version + ".json")
    with (directory / (version + ".lock")).open("a+b") as handle:
        handle.seek(0)
        try:
            if os.name == "nt":
                import msvcrt
                msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
            else:
                import fcntl
                fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            raise ReleaseError("This mod and version are already locked by another release process.") from None
        yield journal


def now():
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def ensure_new_tag(repo, project, version):
    existing = tags(repo, project["tagPrefix"])
    if existing and version_key(version) <= version_key(existing[-1].version):
        raise ReleaseError(f'The version must be newer than the existing {existing[-1].name} tag.')


def finalize(repo, journal, record):
    if record.get("status") not in {"uploaded", "tagged"} or not positive_id(record.get("fileId")):
        raise ReleaseError("There is no confirmed file ID. Verify the remote upload before finalizing.")
    commit, tag = record["commit"], record["tag"]
    if not SHA.fullmatch(commit) or not re.fullmatch(r"[a-z0-9][a-z0-9-]*/v[0-9a-z.\-]+", tag):
        raise ReleaseError("The journal contains an invalid tag or Git commit.")
    git(repo, "cat-file", "-e", commit + "^{commit}")
    output = repo / OUTPUT / record["mod"] / record["version"] / commit
    if folder := target_folder(record):
        output /= folder
    receipt = {"mod": record["mod"], "version": record["version"], "commit": commit, "tag": tag,
               "projectId": record["projectId"], "fileId": record["fileId"], "sha256": record["sha256"],
               "manualRelease": record["manualRelease"], "submittedAt": record["submittedAt"]}
    if target := record.get("minecraftTarget"):
        receipt["minecraftTarget"] = target
    if loader := record.get("loader"):
        receipt["loader"] = loader
    write_json(output / "upload-receipt.json", receipt)
    if git(repo, "tag", "--list", tag):
        if git(repo, "rev-parse", f"refs/tags/{tag}^{{commit}}") != commit:
            raise ReleaseError(f"The existing {tag} tag points to another commit. The uploaded file is recorded.")
    else:
        git(repo, "tag", "-a", tag, commit, "-m",
            f'{record["mod"]} {record["version"]}\n\nCurseForge project {record["projectId"]}, file {record["fileId"]}.')
    record["status"] = "tagged"
    write_json(journal, record)
    print(f'CurseForge upload recorded: project {record["projectId"]}, file {record["fileId"]}, version {record["version"]}.')
    print(f"Local tag: {tag}. CurseForge moderation status is separate.")


def submit(repo, journal, client, plan, artifact, metadata):
    if journal.exists() and json_file(journal).get("status") != "rejected":
        raise ReleaseError("An upload attempt is already recorded. Check its journal and use -Finalize.")
    shipped = artifact.read_bytes()
    if hashlib.sha256(shipped).hexdigest() != plan["sha256"]:
        raise ReleaseError("The artifact changed after it was verified.")
    if client.token in json.dumps(metadata, ensure_ascii=False) or client.token.encode() in shipped:
        raise ReleaseError("The upload content contains the upload token.")
    record = {key: plan[key] for key in ("mod", "version", "commit", "tag", "sha256", "projectId", "manualRelease")}
    filename = artifact.name
    if target := plan.get("minecraftTarget"):
        record["minecraftTarget"] = target
        if loader := plan.get("loader"):
            record["loader"] = loader
        else:
            filename = f"{artifact.stem}-mc{target}{artifact.suffix}"
    record.update(status="attempting", attemptedAt=now())
    write_json(journal, record)
    try:
        file_id = client.upload(record["projectId"], filename, shipped, metadata)
    except UploadError as error:
        record["status"] = "indeterminate" if error.indeterminate else "rejected"
        write_json(journal, record)
        raise
    record.update(status="uploaded", fileId=file_id, submittedAt=now())
    write_json(journal, record)
    finalize(repo, journal, record)


def metadata_for(project, plan, changelog, version_ids, dependencies):
    metadata = {
        "displayName": f'{project["name"]} {plan["version"]}',
        "changelog": changelog,
        "changelogType": "markdown",
        "releaseType": plan["releaseType"],
        "gameVersions": version_ids,
    }
    if loader := plan.get("loader"):
        metadata["displayName"] += f' ({release_loaders.LOADERS[loader]}, Minecraft {plan["minecraftTarget"]})'
    elif target := plan.get("minecraftTarget"):
        metadata["displayName"] += f" (Minecraft {target})"
    if plan["manualRelease"]:
        metadata["isMarkedForManualRelease"] = True
    if dependencies:
        metadata["relations"] = {"projects": dependencies}
    return metadata


def target_folder(record):
    target = record.get("minecraftTarget")
    return f'{record["loader"]}-{target}' if record.get("loader") else target


def prepare(repo, args, projects, project, plan, token=None):
    output = repo / OUTPUT / args.mod / plan["version"] / plan["commit"]
    if args.build_only:
        output /= "working-tree"
        if folder := target_folder(plan):
            output /= folder
    elif args.changelog_only:
        output /= "notes-preview"
        if folder := plan.get("loader") and target_folder(plan):
            output /= folder
    elif folder := target_folder(plan):
        output /= folder
    publish = args.publish
    try:
        output.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix=".prepare-", dir=output) as stage:
            return prepare_in(repo, args, projects, project, plan, output, Path(stage), publish, token)
    except (OSError, ValueError, KeyError) as error:
        raise ReleaseError(f"Could not prepare release files ({type(error).__name__}).") from None


def prepare_in(repo, args, projects, project, plan, output, stage, publish, token):
    working_tree = args.build_only
    plan["workingTreeDirty"] = not clean(repo)
    if not working_tree:
        copy = repo / CLIFF_COPY
        cliff = cliff_executable(os.environ.get("UNIVERSIUM_GIT_CLIFF") or (str(copy) if copy.is_file() else None))
        raw = args.approved_changelog.read_text(encoding="utf-8-sig") if args.approved_changelog else notes(
            repo, cliff, project, plan["revisionRange"])
        if not raw.strip() or (token and token in raw):
            raise ReleaseError("Release notes are empty or contain the upload token.")
        changelog = raw if args.approved_changelog else section(plan["version"], raw)
        tracked = repo / project["directory"] / "CHANGELOG.md"
        if project.get("sourceCommit"):
            committed = release_loaders.read_committed(repo, plan["commit"], project["directory"] + "/CHANGELOG.md")
        else:
            committed = tracked.read_text(encoding="utf-8") if tracked.is_file() else None
        existing = committed if committed is not None else f'# {project["name"]} changelog\n'
        history_before = [tag for tag in history(repo, project, plan["commit"])
                          if version_key(tag.version) < version_key(plan["version"])]
        body = cumulative(repo, cliff, project, existing, (plan["version"], section(plan["version"], raw)), history_before)
        if token and token in body:
            raise ReleaseError("The cumulative changelog contains the upload token.")
        write(stage / "changelog.md", changelog)
        write(stage / "CHANGELOG.md", body)
        if args.update_changelog and existing != body:
            write(tracked, body)
    if not args.changelog_only:
        artifact = build_artifact(repo, stage, project, projects, plan["version"], plan["commit"],
                                  working_tree=working_tree, offline=args.offline)
        plan.update(artifact=artifact.name, sha256=digest(artifact), gradleTasks=project["tasks"])
        if platforms := release_loaders.native_platforms(artifact, project):
            plan["nativePlatforms"] = platforms
            print(f'The native library in {artifact.name} is only for: {", ".join(platforms)}.')
        write(stage / (artifact.name + ".sha256"), f'{plan["sha256"]}  {artifact.name}\n')
    if publish:
        client = CurseForge(token)
        deps = relations(repo, project, projects, plan["commit"], plan["version"])
        remote = project["curseforge"]
        version_ids = client.game_versions(project["gameVersions"], remote.get("gameVersionIds", {}))
        metadata = metadata_for(project, plan, changelog, version_ids, deps)
        if token in json.dumps(metadata, ensure_ascii=False):
            raise ReleaseError("The upload metadata contains the upload token.")
        write_json(stage / "upload-metadata.json", metadata)
        plan["uploadMetadataSha256"] = digest(stage / "upload-metadata.json")
    elif not working_tree:
        ids = project["curseforge"].get("gameVersionIds", {})
        if (all(name in ids for name in project["gameVersions"]) and not project["dependencies"]
                and not project.get("external")):
            write_json(stage / "upload-metadata.json",
                       metadata_for(project, plan, changelog, [ids[name] for name in project["gameVersions"]], []))
        else:
            draft = metadata_for(project, plan, changelog, [], [])
            draft["gameVersionNames"] = project["gameVersions"]
            draft["universiumDependencies"] = project["dependencies"]
            write_json(stage / "upload-metadata.preview.json", draft)
    write_json(stage / ("build-manifest.json" if working_tree else "manifest.json"), plan)
    for item in stage.iterdir():
        os.replace(item, output / item.name)
    print(f"Release files: {output}")
    return output


def plan_for(repo, args, projects, project):
    declared = source_properties(repo, project)["modVersion"]
    version = args.version or declared
    kind = release_type(version, args.release_type)
    if not args.finalize and version != declared:
        raise ReleaseError("Set modVersion to the selected version in the mod's gradle.properties first.")
    if "loader" in project:
        for relation in project["dependencies"]:
            needed = projects[relation["mod"]]
            if "loader" not in needed or source_properties(repo, needed)["modVersion"] != version:
                raise ReleaseError(f'{project["name"]} is built against {relation["mod"]} of the same version: '
                                   f'set both to {version}.')
    commit = project.get("sourceCommit") or git(repo, "rev-parse", "HEAD^{commit}")
    earlier = [tag for tag in history(repo, project, commit) if version_key(tag.version) < version_key(version)]
    previous = earlier[-1] if earlier else None
    plan = {
        "mod": args.mod, "version": version, "releaseType": kind, "commit": commit,
        "tag": project["tagPrefix"] + version, "previousTag": previous.name if previous else None,
        "revisionRange": revision_range(repo, commit, previous),
        "expectedArtifact": release_loaders.artifact_name(project, version),
        "gradleProject": project.get("gradleProject"),
        "gameVersionNames": project["gameVersions"], "projectId": project["curseforge"].get("projectId"),
        "dependencies": project["dependencies"], "manualRelease": args.manual_release,
        "license": project.get("license"), "minecraftTarget": project.get("minecraftTarget"),
    }
    if "loader" in project:
        plan["loader"] = project["loader"]
    return plan


def execute(repo, args, token_from_env):
    projects = load_projects(repo)
    if args.mod not in projects:
        raise ReleaseError("Select a mod from releases/mods.json.")
    selected = projects[args.mod]
    if "loaders" in selected:
        versions = {minecraft for _, minecraft in release_loaders.targets(selected)}
        if "gradleProject" not in selected or args.loader or args.minecraft_version in versions:
            return execute_targets(repo, args, token_from_env, projects)
    # The root Gradle builds; their registry entries are read without the per-loader part.
    projects = {name: {key: value for key, value in project.items() if key != "loaders"}
                if "gradleProject" in project else project for name, project in projects.items()}
    if args.loader or args.ref:
        raise ReleaseError("-Loader and -Ref apply to mods released per loader.")
    if args.minecraft_version and args.minecraft_version != "1.21.1":
        selected = projects[args.mod]
        needed = [selected, *(projects[relation["mod"]] for relation in selected["dependencies"])]
        if any(args.minecraft_version not in project.get("buildVariants", {}) for project in needed):
            raise ReleaseError("The Minecraft target is unavailable for this mod.")
        if args.update_changelog:
            raise ReleaseError("Use the generated changelog preview for this Minecraft target.")
        projects = {name: {**project, **project["buildVariants"][args.minecraft_version],
                           "minecraftTarget": args.minecraft_version}
                    if args.minecraft_version in project.get("buildVariants", {}) else project
                    for name, project in projects.items()}
    execute_target(repo, args, token_from_env, projects, projects[args.mod])


def execute_targets(repo, args, token_from_env, projects):
    """One release of a mod is one file for every loader and Minecraft version it has."""
    project = projects[args.mod]
    selected = [(loader, minecraft) for loader, minecraft in release_loaders.targets(project)
                if args.loader in (None, loader) and args.minecraft_version in (None, minecraft)]
    if not selected:
        raise ReleaseError(f'{project["name"]} has no build for this loader and Minecraft version.')
    if args.finalize and len(selected) != 1:
        raise ReleaseError("Select one target with -Loader and -MinecraftVersion to finalize.")
    if args.update_changelog:
        raise ReleaseError("Commit the changelog on the mod's branch; preview it with -ChangelogOnly.")
    if not args.build_only:
        ref = args.ref or project.get("ref") or "HEAD"
        commit = git(repo, "rev-parse", "--verify", ref + "^{commit}")
        projects = {name: {**item, "sourceCommit": commit} if "loaders" in item else item
                    for name, item in projects.items()}
    views = [release_loaders.specialize(projects, *target) for target in selected]
    if args.publish:
        # Everything that can be checked is checked for all files before the first one is sent.
        pending = []
        for view in views:
            item = view[args.mod]
            plan = plan_for(repo, args, view, item)
            if any(tag.version == plan["version"] for tag in tags(repo, item["tagPrefix"])):
                print(f'Already published: {plan["tag"]}.')
                continue
            if not positive_id(plan["projectId"]):
                raise ReleaseError("Set a verified CurseForge projectId before publishing.")
            relations(repo, item, view, plan["commit"], plan["version"])
            ensure_new_tag(repo, item, plan["version"])
            pending.append(view)
        views = pending
    for view in views:
        execute_target(repo, args, token_from_env, view, view[args.mod])


def execute_target(repo, args, token_from_env, projects, project):
    branch_build = "loaders" in project
    scope = project["tagPrefix"].split("/", 1)[0]
    if args.finalize:
        if not args.version:
            raise ReleaseError("Specify the version recorded in the upload journal.")
        version_key(args.version)
        with locked(repo, scope, args.version) as journal:
            if not journal.is_file():
                raise ReleaseError("There is no release journal for this mod and version.")
            record = json_file(journal)
            identity = (record.get("mod"), record.get("version"), record.get("minecraftTarget"), record.get("loader"))
            if identity != (args.mod, args.version, project.get("minecraftTarget"), project.get("loader")):
                raise ReleaseError("The journal does not match the selected release.")
            if args.confirm_no_upload:
                if record.get("status") not in {"attempting", "indeterminate"}:
                    raise ReleaseError("Only an indeterminate attempt can be cleared after remote verification.")
                record.update(status="rejected", verifiedAbsentAt=now())
                write_json(journal, record)
                print("Verified remote absence recorded. A new explicit -Publish is now allowed.")
                return
            if args.recover_file_id is not None:
                if record.get("status") not in {"attempting", "indeterminate"} or not positive_id(args.recover_file_id):
                    raise ReleaseError("Supply a manually verified positive file ID for an indeterminate attempt only.")
                record.update(status="uploaded", fileId=args.recover_file_id, submittedAt=now(), recovered=True)
                write_json(journal, record)
            finalize(repo, journal, record)
        return
    plan = plan_for(repo, args, projects, project)
    if args.dry_run:
        plan["workingTreeDirty"] = not clean(repo)
        print(json.dumps(plan, ensure_ascii=False, indent=2))
        return
    if not args.publish:
        if not branch_build and not args.changelog_only and not args.build_only and not clean(repo):
            raise ReleaseError("Prepare release artifacts from a clean commit, or use -BuildOnly for a working-tree build.")
        with locked(repo, scope, plan["version"]) as journal:
            if not args.build_only and not args.changelog_only and journal.exists():
                if json_file(journal).get("status") != "rejected":
                    raise ReleaseError("Existing submission evidence is preserved. Use -ChangelogOnly for a preview.")
            prepare(repo, args, projects, project, plan)
        return
    if git(repo, "ls-files", "release.local.json", "release.local.properties"):
        raise ReleaseError("Local release configuration must be untracked.")
    if not positive_id(plan["projectId"]):
        raise ReleaseError("Set a verified CurseForge projectId before publishing.")
    token = secret(repo, token_from_env)
    with locked(repo, scope, plan["version"]) as journal:
        if journal.exists() and json_file(journal).get("status") != "rejected":
            raise ReleaseError("An upload attempt is already recorded. Check its journal and use -Finalize.")
        if not branch_build and not clean(repo):
            raise ReleaseError("Publishing requires a clean working tree.")
        ensure_new_tag(repo, project, plan["version"])
        relations(repo, project, projects, plan["commit"], plan["version"])
        output = prepare(repo, args, projects, project, plan, token)
        if not branch_build and (not clean(repo) or git(repo, "rev-parse", "HEAD^{commit}") != plan["commit"]):
            raise ReleaseError("The checkout changed during preparation. No upload was attempted.")
        ensure_new_tag(repo, project, plan["version"])
        upload_metadata = (output / "upload-metadata.json").read_bytes()
        if hashlib.sha256(upload_metadata).hexdigest() != plan["uploadMetadataSha256"]:
            raise ReleaseError("The upload metadata changed after preparation.")
        submit(repo, journal, CurseForge(token), plan, output / plan["artifact"], json.loads(upload_metadata))


def parse_arguments():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mod", required=True)
    parser.add_argument("--version")
    parser.add_argument("--minecraft-version", choices=("1.21.1", "26.1.2", "26.3", "26.4.1"))
    parser.add_argument("--loader", choices=tuple(release_loaders.LOADERS))
    parser.add_argument("--ref")
    parser.add_argument("--release-type", choices=("alpha", "beta", "release"))
    parser.add_argument("--approved-changelog", type=Path)
    parser.add_argument("--recover-file-id", type=int)
    parser.add_argument("--confirm-no-upload", action="store_true")
    parser.add_argument("--manual-release", action="store_true")
    parser.add_argument("--update-changelog", action="store_true")
    parser.add_argument("--offline", action="store_true")
    modes = parser.add_mutually_exclusive_group()
    for mode in ("dry-run", "build-only", "changelog-only", "publish", "finalize"):
        modes.add_argument("--" + mode, action="store_true")
    args = parser.parse_args()
    if (args.recover_file_id is not None or args.confirm_no_upload) and not args.finalize:
        parser.error("Remote reconciliation requires --finalize.")
    if args.recover_file_id is not None and args.confirm_no_upload:
        parser.error("Choose either the verified file ID or verified remote absence.")
    if args.update_changelog and not args.changelog_only:
        parser.error("--update-changelog requires --changelog-only.")
    if args.manual_release and (args.build_only or args.changelog_only or args.finalize):
        parser.error("--manual-release applies to upload metadata and its preview.")
    if args.approved_changelog and (args.build_only or args.dry_run or args.finalize):
        parser.error("--approved-changelog requires a release preparation or changelog run.")
    return args


def main():
    token_from_env = os.environ.pop(TOKEN_NAME, None)
    try:
        execute(ROOT, parse_arguments(), token_from_env)
    except (ReleaseError, KeyError, TypeError, OSError) as error:
        print(f"Release stopped: {error if isinstance(error, ReleaseError) else type(error).__name__}",
              file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        print("Release interrupted. Check the local journal before making another publication attempt.", file=sys.stderr)
        return 130
    return 0


if __name__ == "__main__":
    sys.exit(main())
