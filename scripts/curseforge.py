"""Transport for the CurseForge Author Upload API."""

import http.client
import json
import re
import secrets

from release_history import ReleaseError

HOST = "minecraft.curseforge.com"
TOKEN_NAME = "CURSEFORGE_UPLOAD_TOKEN"
TOKEN_FILE = "release.local.properties"
MAX_RESPONSE = 4 * 1024 * 1024


class UploadError(ReleaseError):
    def __init__(self, message, *, indeterminate):
        super().__init__(message)
        self.indeterminate = indeterminate


def positive_id(value):
    return type(value) is int and value > 0


def secret(repo, environment_value):
    value = environment_value
    if value is None:
        path = repo / TOKEN_FILE
        if path.exists():
            lines = [line.strip() for line in path.read_text(encoding="utf-8-sig").splitlines()
                     if line.strip() and not line.lstrip().startswith("#")]
            if len(lines) != 1 or not lines[0].startswith(TOKEN_NAME + "="):
                raise ReleaseError(f"{TOKEN_FILE} must contain one {TOKEN_NAME}= entry.")
            value = lines[0].partition("=")[2].strip()
    if not value:
        raise ReleaseError(f"Set {TOKEN_NAME} or add it to {TOKEN_FILE} to publish.")
    if not re.fullmatch(r"[!-~]{8,512}", value):
        raise ReleaseError("The CurseForge Author token contains invalid characters.")
    return value


def multipart(filename, artifact, metadata):
    if not re.fullmatch(r"[A-Za-z0-9._-]+\.jar", filename):
        raise ReleaseError("Unsafe JAR filename for upload.")
    boundary = "Universium-" + secrets.token_hex(24)
    encoded = json.dumps(metadata, ensure_ascii=False).encode("utf-8")
    head = (f"--{boundary}\r\n"
            "Content-Disposition: form-data; name=\"metadata\"\r\n"
            "Content-Type: application/json; charset=utf-8\r\n\r\n").encode("ascii")
    file_header = (f"\r\n--{boundary}\r\n"
                   f"Content-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\n"
                   "Content-Type: application/java-archive\r\n\r\n").encode("ascii")
    tail = f"\r\n--{boundary}--\r\n".encode("ascii")
    parts = (head, encoded, file_header, artifact, tail)
    return f"multipart/form-data; boundary={boundary}", parts


class CurseForge:
    def __init__(self, token, connection_factory=http.client.HTTPSConnection):
        self.token = token
        self.connect = connection_factory

    def _request(self, method, path, *, content_type=None, body=None):
        headers = {"Accept": "application/json", "X-Api-Token": self.token}
        if body is not None:
            headers.update({"Content-Type": content_type, "Content-Length": str(sum(map(len, body)))})
        connection = self.connect(HOST, timeout=60)
        try:
            connection.request(method, path, body=body, headers=headers)
            response = connection.getresponse()
            status = response.status
            if not 200 <= status < 300:
                details = {
                    400: "The service rejected the upload metadata.",
                    401: "Check the Author Upload API token.",
                    403: "Check the token and project permissions.",
                    404: "Check the project ID or API availability.",
                    429: "The service rate-limited the request.",
                }
                raise UploadError(
                    f"CurseForge returned HTTP {status}. " + details.get(status, "Check the service and project."),
                    indeterminate=method == "POST" and (status < 400 or status in (408, 409) or status >= 500),
                )
            raw = response.read(MAX_RESPONSE + 1)
            if len(raw) > MAX_RESPONSE:
                raise ValueError("unexpected response size")
            return json.loads(raw)
        except UploadError:
            raise
        except (OSError, http.client.HTTPException, ValueError):
            raise UploadError("CurseForge did not return a usable response. Check the connection and remote file list.",
                              indeterminate=method == "POST") from None
        finally:
            connection.close()

    def game_versions(self, names, overrides):
        if all(name in overrides for name in names):
            return [overrides[name] for name in names]
        catalog = self._request("GET", "/api/game/versions")
        if not isinstance(catalog, list):
            raise ReleaseError("CurseForge returned an unexpected game version catalog.")
        values = []
        for name in names:
            candidates = {row["id"] for row in catalog if isinstance(row, dict) and row.get("name") == name
                          and positive_id(row.get("id"))}
            if name in overrides:
                if overrides[name] not in candidates:
                    raise ReleaseError(f"The configured game version ID did not match {name} in the catalog.")
                values.append(overrides[name])
            elif len(candidates) == 1:
                values.append(candidates.pop())
            else:
                raise ReleaseError(f"Verify the exact CurseForge game version ID for {name} and set gameVersionIds.")
        if len(set(values)) != len(values):
            raise ReleaseError("CurseForge game version IDs must be distinct.")
        return values

    def upload(self, project_id, filename, artifact, metadata):
        if not positive_id(project_id):
            raise ReleaseError("A verified, positive CurseForge project ID is required.")
        content_type, body = multipart(filename, artifact, metadata)
        result = self._request("POST", f"/api/projects/{project_id}/upload-file",
                               content_type=content_type, body=body)
        if not isinstance(result, dict) or not positive_id(result.get("id")):
            raise UploadError("CurseForge returned success without a positive file ID. Verify the remote file list.",
                              indeterminate=True)
        return result["id"]
