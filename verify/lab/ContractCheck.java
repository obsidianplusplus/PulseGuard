package io.pulseguard.lab;

import java.lang.reflect.Modifier;
import java.util.*;
import java.nio.file.Path;

/** Runs offline, without starting Bukkit or an agent. */
public final class ContractCheck {
    private static final Set<String> covered = new TreeSet<>();
    private static ComputeEngine engine;

    static ComputeEngine forCase(String id) {
        if (engine == null) {
            try {
                var source = ComputeEngine.class.getProtectionDomain().getCodeSource().getLocation();
                Path testArtifact = Path.of(source.toURI());
                if (java.nio.file.Files.isDirectory(testArtifact))
                    testArtifact = testArtifact.resolve("io/pulseguard/lab/ComputeEngine.class");
                engine = ComputeEngine.open(testArtifact, ComputeGate.receipt(testArtifact,"all"));
            } catch (Exception failure) { throw new AssertionError(failure); }
        }
        if (!engine.available(id)) throw new AssertionError(id);
        covered.add(id);
        return engine;
    }

    public static void main(String[] args) throws Exception {
        if (!ContractCheck.class.desiredAssertionStatus()) throw new IllegalStateException("Enable -ea");
        if (args.length == 2) ComputeGate.parse(args[1]);
        var operations = new TreeSet<String>();
        for (var type : List.of(EntityKernels.class, MechanicsKernels.class, NetworkKernels.class, WorldKernels.class)) {
            int count = 0;
            for (var m : type.getDeclaredMethods()) {
                if (m.isSynthetic() || !Modifier.isStatic(m.getModifiers()) || Modifier.isPrivate(m.getModifiers())) continue;
                if (Modifier.isPublic(m.getModifiers()) || !operations.add(m.getName())) throw new AssertionError(m);
                var entry = ComputeEngine.class.getMethod(m.getName(),m.getParameterTypes());
                if (Modifier.isStatic(entry.getModifiers()) || entry.getReturnType()!=m.getReturnType()) throw new AssertionError(m);
                count++;
            }
            if (count != 50) throw new AssertionError(type + " count " + count);
        }
        if (operations.size() != 200 || ComputeGate.parse("all").size() != 200) throw new AssertionError();
        EntityCheck.main(new String[0]);
        MechanicsCheck.main(new String[0]);
        NetworkCheck.main(new String[0]);
        WorldCheck.main(new String[0]);
        if (!covered.equals(ComputeGate.parse("all"))) {
            var missing = new TreeSet<>(ComputeGate.parse("all")); missing.removeAll(covered);
            throw new AssertionError("Missing runtime coverage " + missing);
        }
        engine.close();
        if (!engine.enabled().isEmpty()) throw new AssertionError("stale engine");
        System.out.println("PASS 200 distinct callable methods. No server or world was started.");
        if (args.length == 2) {
            Path plugin = Path.of(args[0]);
            String proof = ComputeGate.receipt(plugin, args[1]);
            try (var service = ComputeEngine.open(plugin,proof)) {
                if (!service.enabled().equals(ComputeGate.parse(args[1]))) throw new AssertionError();
            }
            System.out.println("Optional startup argument for this JAR and Java version:");
            System.out.println("-Dpulseguard.compute=" + proof);
        }
    }
}
