package dev.senses.bootstrap;

import java.nio.file.*;
import java.util.List;

/** Only run against a newly allocated test game directory. */
public final class CheckBundle {
    public static void main(String[] args) throws Exception {
        Path game=Files.createTempDirectory(Path.of(args[0]),"test-game-");
        String loader=args[1];
        List<String> targets;
        try (var in=Bundle.class.getResourceAsStream("/META-INF/senses/targets.txt")) {
            targets=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.US_ASCII).lines().toList();
        }
        if (targets.size()!=args.length-2) throw new AssertionError("Unexpected target count");
        if (loader.equals("neoforge") && !targets.containsAll(List.of("26.1","26.1.1","26.1.2")))
            throw new AssertionError("Missing a supported 26.1 release");
        for (int i=2;i<args.length;i++) {
            String target=targets.get(i-2);
            Path expected=Path.of(args[i]);
            Path first=Bundle.select(game,loader,target);
            if (Files.mismatch(expected,first)!=-1) throw new AssertionError("Mismatch for "+target);
            var time=Files.getLastModifiedTime(first);
            Path second=Bundle.select(game,loader,target);
            if (!first.equals(second) || !time.equals(Files.getLastModifiedTime(second)))
                throw new AssertionError("Rebuilt a valid cache entry");
            if (i==2) {
                byte[] broken=Files.readAllBytes(first);
                broken[broken.length/2]^=1;
                Files.write(first,broken);
                if (Files.mismatch(expected,Bundle.select(game,loader,target))!=-1)
                    throw new AssertionError("Corrupt cache survived validation");
            }
        }
        try {
            Bundle.select(game,loader,"unknown");
            throw new AssertionError("Accepted unsupported version");
        } catch (IllegalArgumentException expected) {}
        if (Files.exists(game.resolve("mods"))) throw new AssertionError("Wrote to mods");
        System.out.println(loader+" verified "+targets.size()+" bundles, warm reuse and cache recovery");
    }
}
