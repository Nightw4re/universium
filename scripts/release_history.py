"""Git version selection and deterministic English notes rendered with git-cliff."""

import os
import re
import shutil
import subprocess
from dataclasses import dataclass
from pathlib import Path

CLIFF_VERSION = "2.14.2"
NUMBER = r"(?:0|[1-9][0-9]*)"
VERSION = re.compile(rf"({NUMBER})\.({NUMBER})\.({NUMBER})(?:-(alpha|beta|rc)\.({NUMBER}))?")


class ReleaseError(Exception):
    """A safe, actionable operator error."""


def version_key(version):
    match = VERSION.fullmatch(version)
    if not match:
        raise ReleaseError("Use X.Y.Z or X.Y.Z-alpha.N, -beta.N, or -rc.N.")
    major, minor, patch, channel, number = match.groups()
    return int(major), int(minor), int(patch), ("alpha", "beta", "rc", None).index(channel), int(number or 0)


def release_type(version, requested=None):
    inferred = ("alpha", "beta", "beta", "release")[version_key(version)[3]]
    if requested is not None and requested != inferred:
        raise ReleaseError(f"{version} requires releaseType {inferred}.")
    return inferred


def run(repo, args, *, capture=True, git_cliff=False):
    environment = {key: value for key, value in os.environ.items()
                   if key.upper() != "CURSEFORGE_UPLOAD_TOKEN"
                   and not (git_cliff and key.upper().startswith("GIT_CLIFF_"))}
    result = subprocess.run(args, cwd=repo, env=environment, check=False,
                            stdout=subprocess.PIPE if capture else None,
                            encoding="utf-8", errors="replace")
    if result.returncode:
        raise ReleaseError(f"{Path(args[0]).name} failed with exit code {result.returncode}.")
    return result.stdout or ""


def git(repo, *args):
    return run(repo, ["git", *args]).strip()


def clean(repo):
    return not git(repo, "status", "--porcelain=v1", "--untracked-files=all")


@dataclass(frozen=True)
class Tag:
    version: str
    name: str
    commit: str


def tags(repo, prefix):
    result = []
    for name in git(repo, "tag", "--list", prefix + "*").splitlines():
        version = name[len(prefix):]
        if VERSION.fullmatch(version):
            result.append(Tag(version, name, git(repo, "rev-parse", f"refs/tags/{name}^{{commit}}")))
    return sorted(result, key=lambda tag: version_key(tag.version))


def history(repo, project, commit):
    ancestors = set(git(repo, "rev-list", commit).splitlines())
    return [tag for tag in tags(repo, project["tagPrefix"]) if tag.commit in ancestors]


def revision_range(repo, commit, prior):
    if git(repo, "rev-parse", "--is-shallow-repository") != "false":
        raise ReleaseError("Release notes require complete Git history.")
    if prior:
        return f"{prior.commit}..{commit}"
    root = git(repo, "rev-list", "--first-parent", "--max-parents=0", commit)
    return f"{root}..{commit}"


def cliff_executable(configured):
    path = shutil.which(configured or "git-cliff")
    if not path:
        raise ReleaseError(f"Install git-cliff {CLIFF_VERSION} or set UNIVERSIUM_GIT_CLIFF to its executable.")
    if run(Path.cwd(), [path, "--version"], git_cliff=True).strip() != f"git-cliff {CLIFF_VERSION}":
        raise ReleaseError(f"Release notes require git-cliff {CLIFF_VERSION}.")
    return path


def notes(repo, cliff, project, revision):
    arguments = [cliff, "--offline", "--no-exec", "--config", str(repo / "releases/cliff.toml")]
    for path in project["historyPaths"]:
        arguments.extend(("--include-path", path))
    return run(repo, [*arguments, revision], git_cliff=True).strip() or "No changes in the selected paths."


def section(version, body):
    heading, _, remainder = body.lstrip().partition("\n")
    if re.match(r"^#{1,2}\s+\[?v?" + re.escape(version) + r"\]?(?=\s|$|\()", heading):
        body = remainder
    return f"## {version}\n\n{body.strip()}\n"


def merge_sections(existing, sections):
    """Keep authored text. Add only versions without a Markdown version heading."""
    present = set(re.findall(r"^##\s+\[?v?([0-9][0-9A-Za-z.\-]*)\]?(?=\s|$|\()", existing, flags=re.MULTILINE))
    added = [text for version, text in sections if version not in present]
    if not added:
        return existing
    heading, separator, old = existing.partition("\n")
    if not heading.startswith("# ") or not separator:
        return "\n".join(added) + "\n" + existing
    return heading + "\n\n" + "\n".join(added) + "\n" + old.lstrip("\n")


def cumulative(repo, cliff, project, existing, current, previous):
    historical = []
    for index, tag in enumerate(previous):
        baseline = previous[index - 1] if index else None
        if merge_sections(existing, [(tag.version, "new")]) != existing:
            revision = revision_range(repo, tag.commit, baseline)
            historical.append((tag.version, section(tag.version, notes(repo, cliff, project, revision))))
    return merge_sections(existing, [current, *reversed(historical)])
