package io.pulseguard.lab;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/**
 * An opt-in receipt links offline conformance results to this exact artifact, Java
 * feature release and set of requested operations. It detects stale configuration.
 * Not an authentication mechanism. Only load plugins from trusted sources.
 */
final class ComputeGate {
    private final Set<String> selected;
    private volatile boolean open = true;

    private ComputeGate(Set<String> selected) { this.selected = selected; }

    static Set<String> parse(String names) {
        Set<String> ids = new TreeSet<>();
        if (names.equals("all")) {
            for (char g : "EMNW".toCharArray())
                for (int i = 1; i <= 50; i++) ids.add(g + (i < 10 ? "00" : "0") + i);
        } else {
            if (names.length() > 1000) throw new IllegalArgumentException("Selection too long");
            for (String id : names.split(",", -1)) {
                if (!id.matches("[EMNW]0(0[1-9]|[1-4][0-9]|50)") || !ids.add(id))
                    throw new IllegalArgumentException("Invalid selection");
            }
        }
        return Collections.unmodifiableSet(ids);
    }

    static String receipt(Path plugin, String names) throws IOException {
        parse(names);
        if (!Files.isRegularFile(plugin)) throw new IOException("A plugin JAR is required");
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        digest.update(("pg-compute-v1\n" + Runtime.version().feature() + "\n" + names + "\n")
                .getBytes(StandardCharsets.UTF_8));
        try (InputStream data = Files.newInputStream(plugin)) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = data.read(buffer)) >= 0) digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest()) + "." + names;
    }

    static ComputeGate open(Path plugin, String receipt) throws IOException {
        if (receipt == null || receipt.length() > 1065 || receipt.indexOf('.') != 64)
            throw new IllegalArgumentException("Missing verification");
        String names = receipt.substring(65);
        if (!receipt(plugin, names).equals(receipt)) throw new IllegalArgumentException("Stale verification");
        return new ComputeGate(parse(names));
    }

    boolean available(String id) { return open && id != null && selected.contains(id); }
    Set<String> enabled() { return open ? selected : Set.of(); }
    void close() { open = false; }
    void require(String id) {
        if (!available(id)) throw new IllegalStateException("Compute operation disabled: " + id);
    }
}
