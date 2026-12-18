package com.mylauncher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** Runs against the production slot model with only a JDK. */
public final class DrawerOrderTest {
    private static void require(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        var items = List.of("folder:1", "folder:2", "app/a#0", "app/b#0");
        var order = new DrawerOrder("", items);
        require(order.move("folder:1", 2, 30));
        require(order.at(0).equals("app/a#0") && order.at(2).equals("folder:1"));
        require(order.move("app/b#0", 44, 60));
        require(order.size() == 45 && order.at(3).isEmpty());
        String saved = order.encode();
        require(!order.move("folder:2", 60, 60) && !order.move("missing", 4, 60));
        require(!order.move("app/a#0", -1, 60) && order.encode().equals(saved));
        // Rebuilding A–Z leaves the separate layout untouched. Labels may change.
        var renamed = List.of("folder:2", "folder:1", "app/a#0", "app/b#0");
        require(new DrawerOrder("", renamed).at(0).equals("folder:2"));
        require(new DrawerOrder(saved, renamed).encode().equals(saved));
        var changed = new DrawerOrder(saved, List.of("folder:1", "app/b#0", "app/a#0", "new"));
        require(changed.at(1).isEmpty() && changed.at(44).equals("app/b#0"));
        require(changed.at(45).equals("new"));
        changed.clean();
        require(changed.encode().equals("app/a#0\nfolder:1\napp/b#0\nnew"));
        changed.clean();
        require(changed.size() == 4);
        var duplicate = new DrawerOrder("folder:1\nfolder:1\nabsent\nfolder:2", items);
        duplicate.clean();
        require(duplicate.encode().equals(String.join("\n", items)));

        var grouped = DrawerOrder.group(saved, "app/a#0", "app/b#0", 17);
        var after = new DrawerOrder(grouped, List.of("folder:17", "folder:2", "folder:1"));
        require(after.at(0).isEmpty() && after.at(44).equals("folder:17"));
        after.clean();
        require(after.encode().equals("folder:2\nfolder:1\nfolder:17"));

        var many = new ArrayList<String>();
        for (int i = 0; i < 93; i++) many.add("app/" + i);
        var random = new Random(9);
        order = new DrawerOrder("", many);
        for (int i = 0; i < 2000; i++) {
            order.move(many.get(random.nextInt(many.size())), random.nextInt(150), 150);
            Collections.shuffle(many, random);
            order = new DrawerOrder(order.encode(), many);
            var sequence = new ArrayList<String>();
            for (int j = 0; j < order.size(); j++) {
                if (!order.at(j).isEmpty()) sequence.add(order.at(j));
            }
            require(sequence.size() == many.size() && new HashSet<>(sequence).containsAll(many));
            if (i % 13 == 0) {
                order.clean();
                require(String.join("\n", sequence).equals(order.encode()));
            }
        }
        System.out.println("2000 drawer moves, reloads, gaps and stable cleanup passed");
    }
}
