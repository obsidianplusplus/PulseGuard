import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipFile;
import org.objectweb.asm.*;

/** Inspect the named runtime archive without loading it. First-hop evidence only.
 * Includes symbolic owners, supertypes and invokedynamic method handles. Method names
 * are grouped across descriptors. Neither reachability nor runtime frequency follows
 * from the presence of a reference. Reflection and third-party callers are absent.
 */
public final class Callers {
    private record Target(String owner, String name, String id) {}
    private final Map<String, List<Target>> targets = new TreeMap<>();
    private final Map<String, List<String>> parents = new HashMap<>();
    private final Map<Target, Set<String>> calls = new LinkedHashMap<>();

    private boolean inherits(String type, String ancestor) {
        if (type.equals(ancestor)) return true;
        for (String parent : parents.getOrDefault(type, List.of()))
            if (inherits(parent, ancestor)) return true;
        return false;
    }

    private void inspect(ClassReader reader) {
        String source = reader.getClassName();
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String method, String descriptor,
                                                       String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    private void call(String owner, String name) {
                        List<Target> candidates = targets.get(name);
                        if (candidates == null) return;
                        for (Target target : candidates) {
                            if (name.startsWith("<") ? !owner.equals(target.owner)
                                    : !(inherits(owner, target.owner) || inherits(target.owner, owner))) continue;
                            calls.get(target).add(source + "." + method + " -> " + owner + "." + name);
                        }
                    }
                    @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
                        call(owner, name);
                    }
                    @Override public void visitInvokeDynamicInsn(String name, String desc, Handle bootstrap, Object... args) {
                        for (Object argument : args)
                            if (argument instanceof Handle handle) call(handle.getOwner(), handle.getName());
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private void scan(String jar, String sites) throws Exception {
        for (String line : Files.readAllLines(Path.of(sites))) {
            String[] fields = line.split(" ");
            if (!Set.of("network","mob","world","foundation").contains(fields[1])) continue;
            Target target = new Target(fields[0], fields[2], fields[3].substring(0, 3));
            if (calls.putIfAbsent(target, new TreeSet<>()) == null)
                targets.computeIfAbsent(target.name, k -> new ArrayList<>()).add(target);
        }
        try (ZipFile zip = new ZipFile(jar)) {
            var classes = zip.stream().filter(entry -> entry.getName().endsWith(".class")).toList();
            for (var entry : classes) {
                try (var stream = zip.getInputStream(entry)) {
                    var reader = new ClassReader(stream);
                    var supers = new ArrayList<>(Arrays.asList(reader.getInterfaces()));
                    if (reader.getSuperName() != null) supers.add(reader.getSuperName());
                    parents.put(reader.getClassName(), supers);
                }
            }
            for (var entry : classes)
                try (var stream = zip.getInputStream(entry)) { inspect(new ClassReader(stream)); }
        }
        System.out.println("ID\ttarget\tpossible callers by name\tfirst external example or local fallback");
        calls.forEach((target, names) -> {
            String example = names.stream().filter(s -> !s.startsWith(target.owner + ".")).findFirst()
                    .orElse(names.isEmpty() ? "-" : names.iterator().next());
            System.out.println(target.id + "\t" + target.owner + "." + target.name + "\t" + names.size() + "\t" + example);
        });
    }

    public static void main(String[] args) throws Exception {
        new Callers().scan(args[0], args[1]);
    }
}
