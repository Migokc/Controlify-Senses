import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.util.regex.*;

/** Supply the zip and mod-id callbacks used by FML to the real JarJar selectors. */
class CheckSelection {
    static final String YACL = "yet_another_config_lib_v3";
    static final Pattern ID = Pattern.compile("\\s*modId\\s*=\\s*['\"]([^'\"]+)");
    static final class Archive {
        final Map<String, byte[]> files = new HashMap<>();
        final Map<Path,Archive> children = new HashMap<>();
        String id, descriptor;
        Archive(String name, InputStream bytes) {
            id = name;
            try (var in = new ZipInputStream(bytes)) {
                ZipEntry e;
                while ((e=in.getNextEntry()) != null) {
                    String path=e.getName();
                    if (path.startsWith("META-INF/jarjar/") || path.startsWith("META-INF/jars/")) files.put(path,in.readAllBytes());
                    if (path.equals("META-INF/mods.toml") || path.equals("META-INF/neoforge.mods.toml")) {
                        descriptor=new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                        var m=ID.matcher(descriptor.split("\\[\\[mods]]|mods = [\\[]",2)[1]);
                        if (m.find()) id=m.group(1);
                    }
                }
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        Optional<InputStream> read(Path p) {
            return Optional.ofNullable(files.get(p.toString().replace('\\','/'))).map(ByteArrayInputStream::new);
        }
        Optional<Archive> nested(Path p) {
            return read(p).map(in -> children.computeIfAbsent(p, k -> new Archive(k.getFileName().toString(),in)));
        }
        Archive copy(String name) {
            return new Archive("renamed-"+name+".jar",read(Path.of("META-INF/jarjar/"+name+".jar")).orElseThrow());
        }
    }
    static void check(boolean forge, Archive root, Archive... external) {
        List<Archive> mods=new ArrayList<>(List.of(root));
        mods.addAll(Arrays.asList(external));
        var chosen = forge ?
            net.minecraftforge.jarjar.selection.JarSelector.detectAndSelect(mods,Archive::read,Archive::nested,
                a -> a.id, errors -> new AssertionError(errors.toString())) :
            net.neoforged.jarjar.selection.JarSelector.detectAndSelect(mods,Archive::read,Archive::nested,
                a -> a.id, errors -> new AssertionError(errors.toString()));
        mods.addAll(chosen);
        for (String id: List.of("controlify_senses","controlify",YACL)) {
            if (mods.stream().filter(m -> m.id.equals(id)).count()!=1)
                throw new AssertionError(mods.stream().map(m -> m.id).toList());
        }
        for (Archive mod:mods) {
            if (mod.id.equals(YACL) && chosen.contains(mod) && !mod.descriptor.equals(root.copy(YACL).descriptor))
                throw new AssertionError("Selected stale transitive YACL for "+root.id+" "+mod.descriptor.substring(0,400));
        }
        if (chosen.size() <= 2-external.length) throw new AssertionError("Missing transitives");
    }
    public static void main(String[] args) throws IOException {
        int count=0;
        for(String path:args) {
            boolean forge=path.endsWith("-forge.jar");
            Archive root=new Archive(path, Files.newInputStream(Path.of(path)));
            Archive yacl=root.copy(YACL), controlify=root.copy("controlify");
            check(forge,root);
            check(forge,root,yacl);
            check(forge,root,controlify);
            check(forge,root,controlify,yacl);
            count+=4;
            if (path.endsWith("-1.20.1-forge.jar") || path.endsWith("-1.21.1-neoforge.jar")) {
                var other = new Archive("different.jar",Files.newInputStream(Path.of(forge?".work/other-forge.jar":".work/other-neo.jar")));
                if (!other.id.equals(YACL)) throw new AssertionError(other.id);
                check(forge, root, other);
                count++;
            }
        }
        System.out.println(count+" loader selection scenarios passed");
    }
}
