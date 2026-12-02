#!/usr/bin/env python3
from __future__ import annotations

import hashlib
import json
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[2]
manifest_path = root / "database" / "migrations" / "live_ledger_sha256.json"
manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
errors: list[str] = []

if manifest.get("hash_algorithm") != "SHA-256":
    errors.append("unsupported migration ledger hash algorithm")

entries = manifest.get("migrations", [])
seen: set[str] = set()
for entry in entries:
    version = entry["version"]
    name = entry["name"]
    filename = f"{version}_{name}.sql"
    if version in seen:
        errors.append(f"duplicate migration version in manifest: {version}")
        continue
    seen.add(version)

    path = root / "database" / "migrations" / filename
    if not path.is_file():
        errors.append(f"missing applied migration source: {filename}")
        continue

    source_bytes = path.read_bytes()
    # Git stores text files with a conventional final LF; the ledger stores
    # the exact statement bytes without that file-format terminator.
    if source_bytes.endswith(b"\\n"):
        source_bytes = source_bytes[:-1]
    actual = hashlib.sha256(source_bytes).hexdigest()
    expected = entry["sha256"]
    if actual != expected:
        errors.append(
            f"ledger mismatch: {filename} "
            f"(expected {expected}, got {actual})"
        )

if len(entries) != 23:
    errors.append(f"expected 23 applied ledger entries, found {len(entries)}")

if errors:
    print("Applied migration source integrity FAILED:")
    for error in errors:
        print(f"- {error}")
    sys.exit(1)

print(f"Applied migration source integrity passed ({len(entries)} exact ledger matches).")
