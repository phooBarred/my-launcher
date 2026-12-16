"""Check UI Automator captures from the portrait regression fixture, sorted as of 0.3."""
import argparse
from pathlib import Path
from xml.etree import ElementTree
import re


def inspect(capture):
    nodes = ElementTree.parse(capture).getroot().iter("node")
    boxes = {}
    for node in nodes:
        desc = node.get("content-desc")
        label = desc if desc == "Add apps" else (node.get("text") or desc)
        if label:
            boxes[label] = list(map(int, re.findall(r"\d+", node.get("bounds"))))
    return boxes


def verify(directory):
    small, regular, full, end = [inspect(directory / (name + ".xml"))
                                 for name in ("newMusic", "newPanel", "newMany", "newMore")]
    if not __debug__:
        raise RuntimeError("Run without -O so the layout assertions are active")
    for label in ("Add apps", "Folder color"):
        assert all(page[label] == regular[label] for page in (small, full, end)), label
    for label in ("Camera", "Chrome", "Calendar", "Clock", "Drive", "Maps",
                  "Contacts", "Photos", "Files", "Settings"):
        assert label in regular, label
    assert all(f"Test {i}" in full for i in range(11, 27))
    assert "Test 27" in end and "Test 28" in end
    assert full["Test 11"] == end["Test 27"]
    assert full["Test 12"] == end["Test 28"]
    grid = [full[f"Test {i}"] for i in range(11, 27)]
    assert len(set(b[0] for b in grid)) == 4 and len(set(b[1] for b in grid)) == 4
    assert all(grid[i][3] <= grid[i + 4][1] for i in range(12))
    assert all(grid[i][2] <= grid[i + 1][0] for i in range(15) if (i + 1) % 4)
    expected = ["Calendar", "Camera", "Chrome", "Clock", "Contacts", "Drive", "Files",
                "Maps", "Photos", "Settings"]
    assert [regular[label] for label in expected] == grid[:len(expected)]
    assert small["YouTube"] in grid[:2]
    assert small["YT Music"] in grid[:2]
    print("Sorted grid, aligned controls, 4 x 4 cells, no overlap, 16 + 2 across pages.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
