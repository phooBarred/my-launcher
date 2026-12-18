package com.mylauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Personal drawer slots in reading order. Empty cells have no adapter item or accessibility node. */
final class DrawerOrder {
    private final List<String> slots = new ArrayList<>();

    // Component keys and numeric folder IDs cannot contain a newline. A missing app leaves a gap.
    DrawerOrder(String saved, List<String> visible) {
        Set<String> remaining = new LinkedHashSet<>(visible);
        if (!saved.isEmpty()) {
            for (String key : saved.split("\\n", -1)) {
                slots.add(remaining.remove(key) ? key : "");
            }
        }
        trim();
        slots.addAll(remaining);
    }

    private void trim() {
        while (!slots.isEmpty() && slots.get(size() - 1).isEmpty()) slots.remove(size() - 1);
    }

    int size() { return slots.size(); }
    String at(int slot) { return slot < size() ? slots.get(slot) : ""; }
    String encode() { return String.join("\n", slots); }

    boolean move(String key, int target, int limit) {
        int from = slots.indexOf(key);
        if (key.isEmpty() || from < 0 || target < 0 || target >= limit || from == target) return false;
        while (slots.size() <= target) slots.add("");
        Collections.swap(slots, from, target);
        trim();
        return true;
    }

    void clean() {
        slots.removeAll(Collections.singleton(""));
    }
}
