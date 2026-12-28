import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.mappingio.MappingReader;
import net.fabricmc.mappingio.tree.MappingTree;
import net.fabricmc.mappingio.tree.MemoryMappingTree;
import net.fabricmc.tinyremapper.OutputConsumerPath;
import net.fabricmc.tinyremapper.TinyRemapper;
import net.fabricmc.tinyremapper.extension.mixin.MixinExtension;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Turns a jar compiled with Mojang's names into one with the names Forge used until 1.20.4 (SRG).
 * Arguments: input jar, output jar, MCPConfig zip, Loom's tiny mappings, keep class names (true from 1.17), class path...
 */
public final class SrgRemap {
    public static void main(String[] a) throws Exception {
        Path in = Path.of(a[0]);
        Path out = Path.of(a[1]);
        boolean keepClasses = Boolean.parseBoolean(a[4]);
        MemoryMappingTree srg = new MemoryMappingTree();
        try (FileSystem zip = FileSystems.newFileSystem(Path.of(a[2]));
             Reader r = new InputStreamReader(Files.newInputStream(zip.getPath("config/joined.tsrg")), StandardCharsets.UTF_8)) {
            MappingReader.read(r, srg);
        }
        MemoryMappingTree mojang = new MemoryMappingTree();
        MappingReader.read(Path.of(a[3]), mojang);
        int official = mojang.getNamespaceId("official");
        int named = mojang.getNamespaceId("named");

        Map<String, MappingTree.ClassMapping> uncovered = new HashMap<>();
        for (MappingTree.ClassMapping s : srg.getClasses()) {
            MappingTree.ClassMapping c = mojang.getClass(s.getSrcName(), official);
            uncovered.put(c == null || c.getName(named) == null ? s.getSrcName() : c.getName(named), s);
        }
        Set<List<String>> fields = fieldsUsed(in);

        TinyRemapper remapper = TinyRemapper.newRemapper()
                .withMappings(to -> {
                    for (MappingTree.ClassMapping c : mojang.getClasses()) {
                        String from = c.getName(named);
                        MappingTree.ClassMapping s = srg.getClass(c.getName(official));
                        if (from == null || s == null) continue;
                        to.acceptClass(from, keepClasses ? from : s.getDstName(0));
                        for (MappingTree.FieldMapping f : c.getFields()) {
                            MappingTree.FieldMapping sf = s.getField(f.getName(official), null);
                            if (sf != null && sf.getDstName(0) != null && f.getName(named) != null) {
                                to.acceptField(new net.fabricmc.tinyremapper.IMappingProvider.Member(from, f.getName(named), f.getDesc(named)), sf.getDstName(0));
                            }
                        }
                        for (MappingTree.MethodMapping m : c.getMethods()) {
                            MappingTree.MethodMapping sm = s.getMethod(m.getName(official), m.getDesc(official));
                            if (sm != null && sm.getDstName(0) != null && m.getName(named) != null) {
                                to.acceptMethod(new net.fabricmc.tinyremapper.IMappingProvider.Member(from, m.getName(named), m.getDesc(named)), sm.getDstName(0));
                            }
                        }
                    }
                    // Loom's file leaves out what Mojang never obfuscated (RenderSystem...), but Forge renamed that too.
                    for (Map.Entry<String, MappingTree.ClassMapping> e : uncovered.entrySet()) {
                        MappingTree.ClassMapping s = e.getValue();
                        MappingTree.ClassMapping c = mojang.getClass(s.getSrcName(), official);
                        if (c == null) to.acceptClass(e.getKey(), keepClasses ? e.getKey() : s.getDstName(0));
                        for (MappingTree.MethodMapping m : s.getMethods()) {
                            if (m.getDstName(0) == null || m.getDstName(0).equals(m.getSrcName())) continue;
                            if (c != null && c.getMethod(m.getSrcName(), m.getSrcDesc(), official) != null) continue;
                            String desc = mojang.mapDesc(m.getSrcDesc(), official, named);
                            to.acceptMethod(new net.fabricmc.tinyremapper.IMappingProvider.Member(e.getKey(), m.getSrcName(), desc), m.getDstName(0));
                        }
                    }
                    for (List<String> f : fields) { // the SRG file has no field types, so they come from our own code
                        MappingTree.ClassMapping s = uncovered.get(f.get(0));
                        if (s == null) continue;
                        MappingTree.ClassMapping c = mojang.getClass(s.getSrcName(), official);
                        MappingTree.FieldMapping sf = s.getField(f.get(1), null);
                        if (sf == null || sf.getDstName(0) == null || sf.getDstName(0).equals(f.get(1))) continue;
                        if (c != null && c.getField(f.get(1), null, named) != null) continue;
                        to.acceptField(new net.fabricmc.tinyremapper.IMappingProvider.Member(f.get(0), f.get(1), f.get(2)), sf.getDstName(0));
                    }
                })
                .extension(new MixinExtension())
                .renameInvalidLocals(false)
                .build();
        Files.deleteIfExists(out);
        try (OutputConsumerPath consumer = new OutputConsumerPath.Builder(out).build()) {
            consumer.addNonClassFiles(in);
            for (int i = 5; i < a.length; i++) {
                if (Files.exists(Path.of(a[i]))) remapper.readClassPath(Path.of(a[i]));
            }
            remapper.readInputs(in);
            remapper.apply(consumer);
        } finally {
            remapper.finish();
        }
    }

    /** Owner, name and type of every field the jar reads or writes. */
    private static Set<List<String>> fieldsUsed(Path jar) throws Exception {
        Set<List<String>> out = new HashSet<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry e : Collections.list(zip.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                new ClassReader(zip.getInputStream(e).readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitFieldInsn(int opcode, String owner, String field, String type) {
                                out.add(List.of(owner, field, type));
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG);
            }
        }
        return out;
    }
}
