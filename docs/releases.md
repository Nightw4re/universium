# Local mod releases

The [release registry](../releases/mods.json) lists the Gradle project, production archive, Minecraft and loader support, Git history paths, and CurseForge settings for each distribution. WebCraft and Essentials each have their own `gradle.properties`, changelog and tag stream. Client exporter changes are included in WebCraft releases.

## Mods with several loaders

Astra Fabrica, Astra Navis, Astra Porta, Astra Mundis and Additum use the same entry point. One release is one JAR for every Minecraft version and loader the registry lists; `-Loader` and `-MinecraftVersion` narrow it. They are built from a commit of their own branch (`ref` in the registry, or `-Ref`), so nothing has to be merged or checked out, and local edits are not part of a release. `-BuildOnly` alone builds the checkout.

```powershell
.\scripts\release.ps1 -Mod astra-fabrica -DryRun
.\scripts\release.ps1 -Mod astra-navis -Loader fabric -MinecraftVersion 26.3
.\scripts\release.ps1 -Mod astra-porta -Ref feat/astra-porta-1.1 -ChangelogOnly
.\scripts\release.ps1 -Mod astra-fabrica -Publish
.\scripts\release.ps1 -Mod astra-navis -Publish
```

The rules of versions, release types, notes, journals and tags below apply unchanged. To release an alpha, commit `modVersion=0.1.0-alpha.1` on the mod's branch; `-alpha.N` selects `alpha`, `-beta.N` and `-rc.N` select `beta`, and a plain version is a `release`. Each loader and version has its own tags, such as `astra-navis-fabric-mc26-3/v0.1.0-alpha.1`. A publish that stopped part way skips the files already tagged when run again.

- Publish Astra Fabrica before Astra Navis and Astra Porta, with the same `modVersion`: both are built against it and require it.
- Fabric files are listed as requiring Fabric API.
- Astra Mundis has to be committed to a branch first. Additum needs a CurseForge project ID in the registry and `MCGLTF_JAR` set to an MCglTF NeoForge 26.3 JAR.

## Windows setup

Use PowerShell, Git, Python 3.9 or later and the JDK for your Minecraft target (21 for 1.21.1 or 25 for 26.1.2). The committed Gradle Wrapper pins Gradle 9.2.1 and verifies the distribution against its SHA-256. The first build may download Gradle and build dependencies. Use `-Offline` after populating the Gradle cache.

Install the pinned git-cliff 2.14.2 for changelog and publish modes.

```powershell
winget install --id orhun.git-cliff --exact --version 2.14.2
git-cliff --version
```

You can also use the official release archive for your Windows architecture and compare its SHA-256 with the publisher's asset digest before extracting and running it. Set `UNIVERSIUM_GIT_CLIFF` to the verified executable if it is outside PATH. The pipeline uses local Git history, disables external git-cliff commands and enables its offline mode. [Official git-cliff release assets](https://github.com/orhun/git-cliff/releases/expanded_assets/v2.14.2) · [Gradle checksums](https://gradle.org/release-checksums/)

## Configure CurseForge

1. Copy [local.example.json](../releases/local.example.json) to `release.local.json` in the repository root. Remove the former `webcraft-exporter` entry from existing local configurations. Set each selected project's verified numeric `projectId` and its CurseForge slug. Check them in the author dashboard. Leaving a project ID unset keeps builds and changelogs available for that mod.
2. Create an Author Upload API token in the CurseForge author dashboard. Set `CURSEFORGE_UPLOAD_TOKEN` in the PowerShell process environment, or copy [token.example.properties](../releases/token.example.properties) to `release.local.properties` and fill in the value. The environment value takes precedence, including an explicitly empty value. Use the same token for every project the author account can upload to. Restrict file access to your Windows account and revoke and replace the token if it is exposed. [Author API token setup](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-upload-api)
3. The registry lists the exact game-version names to resolve. Publish resolves them through the Author API catalog, including the environment labels. If a name is missing or ambiguous, verify its ID in the catalog and add a name-to-ID mapping under `gameVersionIds`. A complete manually verified map skips the catalog request. Select the Minecraft target explicitly when publishing 26.1.2. The default is 1.21.1. Both targets use NeoForge and maintain separate local tags and upload journals.
4. Publish WebCraft before Essentials. Essentials requires the verified WebCraft project ID and slug and a compatible WebCraft release tag reachable from the Essentials release commit. Its NeoForge compatibility range is `[1.0.0,1.1.0-alpha.0)`. The upper endpoint keeps 1.1 prereleases outside the range under NeoForge's Maven version ordering. FTB Quests remains optional.

## Build, review and publish

Run the entry point from the repository root. The following commands show each mode. Publish commands require a clean, prepared commit and valid local upload configuration.

```powershell
.\scripts\release.ps1 -Mod webcraft -Version 1.0.0 -ReleaseType release -DryRun
.\scripts\release.ps1 -Mod webcraft-essentials -BuildOnly -Offline
.\scripts\release.ps1 -Mod webcraft -MinecraftVersion 26.1.2 -BuildOnly
.\scripts\release.ps1 -Mod webcraft -ChangelogOnly
.\scripts\release.ps1 -Mod webcraft

.\scripts\release.ps1 -Mod webcraft -Version 1.0.0 -Publish
.\scripts\release.ps1 -Mod webcraft-essentials -Version 1.0.0 -Publish
.\scripts\release.ps1 -Mod webcraft -MinecraftVersion 26.1.2 -Version 1.0.0 -Publish
.\scripts\release.ps1 -Mod webcraft-essentials -MinecraftVersion 26.1.2 -Version 1.0.0 -Publish
```

- `-DryRun` prints the plan from the exact current commit. It never writes a release, tag or changelog.
- `-BuildOnly` tests and builds the working tree, including local edits. It puts the verified JAR, SHA-256 and build manifest under a separate `working-tree` directory. This is a local build preview.
- `-ChangelogOnly` generates `changelog.md` and cumulative `CHANGELOG.md` under `notes-preview`, without running Gradle. Add `-UpdateChangelog` to copy the cumulative notes into the tracked module changelog. Commit reviewed tracked changes before publishing.
- With no mode switch, the script tests and builds a temporary archive of the exact clean commit and prepares release notes, JAR, SHA-256, metadata and manifest under `releases/output/<mod>/<version>/<commit>/`. Metadata previews identify unresolved CurseForge IDs.
- `-Publish` runs the commit build, then submits the verified JAR. Add `-ApprovedChangelog <file>` to use reviewed release text, or `-ManualRelease` to have CurseForge hold the file for manual publication after moderation.

Set the selected mod's `modVersion` before committing a version change. Any explicit `-Version` must match that value. A stable version selects `release`, `-alpha.N` selects `alpha`, and `-beta.N` or `-rc.N` selects `beta`. An explicit conflicting release type stops preparation. After changing one mod, build and publish that mod using its ID. Change another mod's version only when preparing its own release.

For example, after setting the corresponding module version for each release:

```powershell
.\scripts\release.ps1 -Mod webcraft -Version 1.1.0-alpha.1 -ReleaseType alpha -DryRun
.\scripts\release.ps1 -Mod webcraft -Version 1.1.0-beta.1 -ReleaseType beta -DryRun
.\scripts\release.ps1 -Mod webcraft -Version 1.1.0 -ReleaseType release -DryRun
```

For the first release, the first-parent root commit is the exclusive baseline. Subsequent ranges begin after the newest reachable, lower-version tag with the mod's own prefix. Prerelease tags count in that stream. The pipeline needs complete Git history. Notes use commit subjects and highlight conventional breaking changes. Review the release-specific Markdown before publication for internal information. Regeneration preserves existing version sections and manually maintained text.

## Recovery and Git tags

The publisher locks the mod and version in the Git common directory, records the attempt, and sends one POST over HTTPS to the fixed Author API host. After a response with a valid file ID, it records that ID and creates a local annotated tag on the built commit. The tag records submission and moderation remains with CurseForge. Publish takes its uploaded bytes from the verified artifact and keeps receipts under the release output. The durable journal is under `<git-common-dir>/universium-releases/` and is shared by local worktrees.

- If setup or Gradle fails, fix the reported error. The upload stage starts after the build and metadata checks pass.
- If the service explicitly rejects the request, such as with 401, 403, 404 or 429, correct the token, permissions, project or rate-limit issue before starting another explicit publish.
- If the upload timed out or the outcome is uncertain, check the project file list in CurseForge, including files still in moderation. Match the file to the journal's project, version, commit artifact and SHA-256. Ask CurseForge support if the outcome remains unclear.
- When a successful response was recorded but creating the tag or local receipt failed, rerun `-Finalize`. If a response was lost but you verified the remote file, use `-RecoverFileId` with that file's ID. Use `-ConfirmNoUpload` only after confirming that CurseForge never accepted the attempt. The finalized recovery commands make no HTTP requests.

```powershell
.\scripts\release.ps1 -Mod webcraft -Version 1.0.0-beta.1 -Finalize
.\scripts\release.ps1 -Mod webcraft -Version 1.0.0-beta.1 -Finalize -RecoverFileId <verified-file-id>
.\scripts\release.ps1 -Mod webcraft -Version 1.0.0-beta.1 -Finalize -ConfirmNoUpload
```

The base workflow keeps tags local. When authorized to share a reviewed tag, run `git push origin refs/tags/webcraft/v1.0.0-beta.1` for that exact tag after verifying the remote. Namespaced mod tags are outside the frontend's GitHub Release trigger. The manual GitHub Actions build produces a verified JAR for each registered mod and Minecraft target at the selected ref. It uploads workflow artifacts to GitHub. CurseForge publication is a separate local action.

Use one publishing checkout per project. Import verified prior release tags before moving to a new publishing clone, and reconcile uploads made outside this pipeline in the author dashboard. Local locks cover worktrees of one clone.

If moderation rejects a file, keep the receipt and tag history. Resolve the issue in CurseForge or release a corrected, higher version. For manual hold, publish the approved file from the author dashboard.

## Add a mod

Add a registry entry with a unique tag prefix and an existing Java Gradle project that produces its shipping archive from `jar`. Include its own source paths and shared inputs affecting that archive. Set the expected Minecraft range, required and excluded JAR entries, and any dependencies. Create its module-local version and changelog files. The metadata validator understands NeoForge array-of-table metadata with quoted values. Match the existing mod descriptors and add a local fixture if the new mod uses different metadata conventions.

Verify a new entry with `-DryRun`, `-BuildOnly` and `-ChangelogOnly`. Run the tooling tests with `python -B -m unittest discover -s scripts/tests`. The real changelog test runs when the verified git-cliff executable is available. The HTTP tests use an in-process mock.

Use the [MIT License](../licenses/WebCraft-MIT.txt) for the Minecraft 26.1.2 WebCraft and Essentials distributions. Minecraft 1.21.1 retains the [existing JAR license notice](../LICENSE). Bundled third-party notices carry their own terms. Pass the original Minecraft target to `-Finalize` when recovering a 26.1.2 upload.
