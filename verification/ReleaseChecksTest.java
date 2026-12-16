import com.mylauncher.ReleaseChecks;
import java.net.URL;
import java.util.List;

public class ReleaseChecksTest {
    private static final String HASH = "abcdef12".repeat(8);
    private static final byte[] KEY = {8, 4, 2};
    private static void check(String id, long installed, long feed, long apk, int min, byte[] cert, String hash) {
        ReleaseChecks.check("com.mylauncher", id, installed, feed, apk, 36, min, KEY, cert, HASH, hash);
    }
    private static void reject(String reason, Runnable action) {
        try {
            action.run();
            throw new AssertionError("Unexpected acceptance of " + reason);
        } catch (IllegalArgumentException expected) {
            System.out.println("Rejected " + reason);
        }
    }
    public static void main(String[] args) throws Exception {
        String id = "com.mylauncher";
        check(id, 1, 2, 2, 26, KEY.clone(), HASH);
        reject("package change", () -> check("other", 1, 2, 2, 26, KEY, HASH));
        reject("downgrade", () -> check(id, 3, 2, 2, 26, KEY, HASH));
        reject("same version", () -> check(id, 2, 2, 2, 26, KEY, HASH));
        reject("metadata mismatch", () -> check(id, 1, 3, 2, 26, KEY, HASH));
        reject("newer Android required", () -> check(id, 1, 2, 2, 37, KEY, HASH));
        reject("different signer", () -> check(id, 1, 2, 2, 26, new byte[]{1}, HASH));
        reject("corrupt download", () -> check(id, 1, 2, 2, 26, KEY, "0".repeat(64)));
        ReleaseChecks.https(new URL("https://example.invalid/update"));
        for (String value : List.of("http://example.invalid", "file:///tmp/a", "https://a:b@example.invalid")) {
            URL unsafe = new URL(value);
            reject(value, () -> ReleaseChecks.https(unsafe));
        }
        System.out.println("12 checks passed");
    }
}
