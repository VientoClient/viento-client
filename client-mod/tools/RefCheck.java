import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Lists every game field and method a HUD jar uses that the installed game does not have. Arguments: HUD jar, game jars... */
public final class RefCheck {
    private static final List<ZipFile> GAME = new ArrayList<>();
    private static final java.util.Map<String, ClassNode> CLASSES = new java.util.HashMap<>();

    private static ClassNode read(String name) throws Exception {
        if (CLASSES.containsKey(name)) return CLASSES.get(name);
        ClassNode n = null;
        for (ZipFile z : GAME) {
            ZipEntry e = z.getEntry(name + ".class");
            if (e == null) continue;
            n = new ClassNode();
            new ClassReader(z.getInputStream(e).readAllBytes()).accept(n, ClassReader.SKIP_CODE);
            break;
        }
        CLASSES.put(name, n);
        return n;
    }

    /** Null: a parent outside the game jars (a library or Java), so nothing can be said. */
    private static Boolean has(String owner, String name, String desc, boolean field) throws Exception {
        Deque<String> todo = new ArrayDeque<>(List.of(owner));
        boolean outside = false;
        while (!todo.isEmpty()) {
            String o = todo.pop();
            ClassNode n = read(o);
            if (n == null) {
                if (!o.equals("java/lang/Object") && !o.equals("java/lang/Record") && !o.equals("java/lang/Enum")) outside = true;
                continue;
            }
            if (field ? n.fields.stream().anyMatch(f -> f.name.equals(name) && f.desc.equals(desc))
                    : n.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(desc))) return true;
            if (n.superName != null) todo.add(n.superName);
            todo.addAll(n.interfaces);
        }
        return outside ? null : false;
    }

    public static void main(String[] a) throws Exception {
        for (int i = 1; i < a.length; i++) GAME.add(new ZipFile(new File(a[i])));
        TreeSet<String> missing = new TreeSet<>();
        int seen = 0;
        try (ZipFile hud = new ZipFile(a[0])) {
            for (ZipEntry e : Collections.list(hud.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                ClassNode c = new ClassNode();
                new ClassReader(hud.getInputStream(e).readAllBytes()).accept(c, 0);
                for (MethodNode m : c.methods) {
                    for (AbstractInsnNode in : m.instructions) {
                        boolean field = in instanceof FieldInsnNode;
                        if (!field && !(in instanceof MethodInsnNode)) continue;
                        String owner = field ? ((FieldInsnNode) in).owner : ((MethodInsnNode) in).owner;
                        String name = field ? ((FieldInsnNode) in).name : ((MethodInsnNode) in).name;
                        String desc = field ? ((FieldInsnNode) in).desc : ((MethodInsnNode) in).desc;
                        if (!owner.startsWith("net/minecraft/") && !owner.startsWith("com/mojang/blaze3d/")) continue;
                        if (List.of("values", "valueOf", "ordinal", "name", "equals", "hashCode", "toString", "getClass").contains(name)) continue;
                        seen++;
                        if (read(owner) == null) missing.add("no class " + owner + " in " + c.name);
                        else if (Boolean.FALSE.equals(has(owner, name, desc, field))) missing.add(owner + "." + name + " " + desc + " in " + c.name + "." + m.name);
                    }
                }
            }
        }
        System.out.println(seen + " references, " + missing.size() + " missing");
        missing.forEach(x -> System.out.println("  " + x));
        if (!missing.isEmpty()) System.exit(1);
    }
}
