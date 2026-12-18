"""Check synthetic Pixel UI Automator captures for an in-place 0.3 to 0.4 upgrade."""
import argparse
from pathlib import Path
import re
from xml.etree import ElementTree


def labels(root, name):
    items = {}
    nodes = ElementTree.parse(root / (name + ".xml")).iter("node")
    for node in nodes:
        value = node.get("text") or node.get("content-desc")
        if not value:
            continue
        x1, y1, x2, y2 = map(int, re.findall(r"[0-9]+", node.get("bounds")))
        items[(x1 + x2) // 2, (y1 + y2) // 2] = value
    return items


def folders(root, name):
    return {pos: label.removeprefix("Folder: ").rsplit(", ", 1)[0]
            for pos, label in labels(root, name).items() if label.startswith("Folder: ")}


def verify(root):
    if not __debug__:
        raise RuntimeError("Run without -O so all checks execute")
    before = folders(root, "caimanHome03")
    assert folders(root, "caimanHome04") == before
    original = list(folders(root, "caimanDrawer03").values())
    ordered = sorted(original, key=str.casefold)
    assert len(original) >= 5 and original != ordered
    for capture in ("drawerfirstLeft04", "drawerupperRight04", "drawerAfter04"):
        assert list(folders(root, capture).values()) == ordered, capture

    def delta(old, new, expected, pos):
        difference = new.keys() - old.keys()
        assert len(difference) == 1
        x, y = next(iter(difference))
        assert new[x, y] == expected
        assert abs(x - pos[0]) + abs(y - pos[1]) <= 3

    left = folders(root, "firstLeft04")
    cleared = folders(root, "freeLeft04")
    right = folders(root, "upperRight04")
    moved = folders(root, "movedLeft04")
    assert before.items() <= left.items() and before.items() <= cleared.items()
    assert cleared.items() <= right.items() and cleared.items() <= moved.items()
    assert len(cleared) == len(left) and len(right) == len(moved)
    delta(before, left, "Test pages", (133, 1145))
    delta(cleared, right, "Test pages", (826, 571))
    delta(cleared, moved, "Test pages", (133, 1145))
    assert moved == folders(root, "restartMove04")

    for prefix in ("directFolder04", "movedFolder04", "original04"):
        members = [s for page in ("P1", "P2")
                   for s in labels(root, prefix + page).values() if re.fullmatch(r"Test [0-9]+", s)]
        assert members == [f"Test {i}" for i in range(11, 29)], prefix
    print("Upgrade, folder order, both drops, move, restart and 18 members per copy passed.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
