"""Verify captures from the English 0.3 drawer test on a dedicated Pixel emulator."""
from pathlib import Path
import argparse
from xml.etree import ElementTree


def entries(path, capture):
    nodes = ElementTree.parse(path / (capture + ".xml")).getroot().iter("node")
    return [(n.get("text") or n.get("content-desc"), n.get("content-desc")) for n in nodes
            if n.get("text") or n.get("content-desc")]


def verify(directory):
    first = "Amazon Alexa"
    second = "Badge Test"
    if not __debug__:
        raise RuntimeError("Run without -O so layout assertions are enabled")

    def labels(tag):
        return [name for name, _ in entries(directory, tag)]

    def icons(tag):
        return [name for name in labels(tag) if name not in ("+", "Folder color", "New folder")]

    def description(tag):
        return next(desc for name, desc in entries(directory, tag) if name == second)

    def folder_count(tag):
        return sum(name.startswith("Folder: ") for name in labels(tag))

    assert all(name in labels("pairInitial") for name in (first, second))
    assert icons("pairOpen") == [first, second], "Folder should open with both apps sorted"
    assert folder_count("pairClosed") == folder_count("pairInitial") + 1
    assert not {first, second}.intersection(labels("pairClosed"))
    assert description("withBadge") == "Badge Test has 1 notification"
    assert description("withoutBadge") == "Badge Test"
    assert description("badgeLive") == description("withBadge")
    assert description("afterLive") == description("withBadge")
    assert icons("orderNewfolder") == [first, second, "Camera/Pics/Video"]
    assert [name for name in labels("orderOtherutilities")
            if name not in ("Other utilities", "+", "Folder color")] == [
        "Calendar", "Camera", "Chrome", "Clock", "Contacts", "Drive", "Files",
        "Maps", "Photos", "Settings",
    ]
    assert folder_count("beforeInvalid") == folder_count("afterGap") == folder_count("afterCancel")
    for name in ("Google", "Gemini"):
        assert all(name in labels(tag) for tag in ("beforeInvalid", "afterGap", "afterCancel"))
    assert {"Test 55", "Test 59"} <= set(labels("page2Before"))
    assert [name for name in labels("page2Grouped") if name not in ("+", "Folder color")] == [
        "New folder 2", "Test 55", "Test 59",
    ]
    print("Passed pairing on two pages, live badges, alphabetical order and ignored drops.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
