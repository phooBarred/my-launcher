"""Read-only check of a local layout export. Only aggregate counts go to stdout."""
import argparse
import re
import sqlite3
import xml.etree.ElementTree as ET
import zipfile
from contextlib import closing


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def database(archive, filename, version):
    data = bytearray(archive.read(filename))
    require(data.startswith(b"SQLite format 3\x00"), "Invalid SQLite header")
    # In-memory deserialization cannot open a WAL. Use rollback mode only on this copy.
    data[18:20] = b"\x01\x01"
    db = sqlite3.connect(":memory:")
    db.deserialize(bytes(data))
    db.execute("PRAGMA trusted_schema=off")
    db.execute("PRAGMA query_only=on")
    require(db.execute("PRAGMA integrity_check").fetchall() == [("ok",)], "Integrity failure")
    require(db.execute("PRAGMA foreign_key_check").fetchone() is None, "Broken reference")
    require(db.execute("PRAGMA user_version").fetchone()[0] == version, "Unsupported schema")
    return db


def inspect(path):
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        require(len(names) == len(set(names)), "Repeated ZIP entry")
        required = {"info.pb", "preferences", "preferences.preferences_pb",
                    "launcher.db", "com.android.launcher3.prefs.xml"}
        require(required <= set(names), "Missing layout files")
        require(all(archive.getinfo(n).file_size <= 64 * 1024 * 1024 for n in required),
                "Oversize layout")
        require(archive.testzip() is None, "Bad ZIP checksum")
        prefs = ET.fromstring(archive.read("com.android.launcher3.prefs.xml"))
        require(prefs.tag == "map", "Invalid shared preferences")
        with closing(database(archive, "preferences", 3)) as folders:
            rows = folders.execute("SELECT folderId, rank, item_info FROM FolderItems").fetchall()
            require(all(re.fullmatch(r"[^/\s#]+/[^/\s#]+#\d+", row[2] or "") for row in rows),
                    "Malformed launcher component")
            require(len({(folder, key) for folder, _, key in rows}) == len(rows),
                    "Duplicate app within one folder")
            count = folders.execute("SELECT COUNT(*) FROM Folders").fetchone()[0]
            print(f"{count} drawer folders, {len(rows)} entries, {len(set(r[2] for r in rows))} distinct components")
        with closing(database(archive, "launcher.db", 32)) as home:
            count = home.execute("SELECT COUNT(*) FROM favorites").fetchone()[0]
            print(f"{count} Home records. Layout checks passed.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("backup", help="Local .lawnchairbackup from a trusted source")
    inspect(parser.parse_args().backup)
