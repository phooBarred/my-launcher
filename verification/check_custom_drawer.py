"""Check page order using English UI Automator captures from the synthetic five-column fixture."""
from pathlib import Path
import argparse

from check_home_copy import labels, folders


def verify(root):
    if not __debug__:
        raise RuntimeError("Run with assertions enabled")

    def contents(tag):
        # Ignore the extra text view for the folder label below the accessible folder icon.
        return {p: title for p, title in labels(root, tag).items()
                if p[1] in (441, 729, 1018, 1307, 1595, 1884)}

    first = contents("custom9")
    assert len(first) == 30 and list(folders(root, "custom9").values()) == [
        "Archive", "Communication", "Music", "New folder", "New folder 2", "Other utilities"]
    start, middle, last = (112, 441), (480, 729), (664, 729)
    assert first[last] == "Gemini"
    moved = first.copy()
    moved[start], moved[last] = moved[last], moved[start]
    assert contents("folder9") == moved
    moved[start], moved[middle] = moved[middle], moved[start]
    for tag in ("swap9", "afterSwap9", "backCustom9"):
        assert contents(tag) == moved
    assert contents("backAlpha9") == first == contents("alphaAfterClean9")

    second = contents("afterCross9")
    gap = contents("gapCross9")
    third = contents("page3cross9")
    assert second.pop((480, 1018)) == first[start] == third[(848, 1884)]
    assert second == gap and len(gap) == 29

    def reading_order(page):
        return [page[point] for point in sorted(page, key=lambda p: (p[1], p[0]))]

    full = contents("clean9")
    end = contents("cleanEnd9")
    assert len(full) == 30 and len(end) == 16 and end[(112, 1307)] == first[start]
    assert reading_order(gap) + reading_order(third) == reading_order(full) + reading_order(end)
    print("Folder swap, app swap, restart, both sort modes, page turns and stable cleanup passed.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    verify(parser.parse_args().directory)
