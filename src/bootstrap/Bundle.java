package dev.senses.bootstrap;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/** Runs in the loader service layer. No Minecraft, controller or networking dependencies. */
public final class Bundle {
    private final Map<Integer,byte[]> groups=new HashMap<>();
    private final Deflater compressor=new Deflater(6,true);

    private static InputStream resource(String name) throws IOException {
        InputStream input=Bundle.class.getResourceAsStream("/META-INF/senses/"+name);
        if (input==null) throw new FileNotFoundException("Missing Senses resource: "+name);
        return input;
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static boolean valid(Path file,int length,byte[] expected) throws IOException {
        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS) || Files.size(file)!=length) return false;
        MessageDigest hash=sha256();
        try (var in=Files.newInputStream(file)) {
            byte[] buffer=new byte[65536];
            for (int n;(n=in.read(buffer))!=-1;) hash.update(buffer,0,n);
        }
        return Arrays.equals(hash.digest(),expected);
    }

    static Path select(Path game,String loader,String version) {
        try (var list=resource("targets.txt")) {
            String targets=new String(list.readAllBytes(),java.nio.charset.StandardCharsets.US_ASCII);
            if (!targets.lines().anyMatch(version::equals))
                throw new IllegalArgumentException("Controlify Senses has no "+loader+" build for Minecraft "+version+
                        ". Supported versions: "+targets.replace("\n",", "));
            Path dir=game.toAbsolutePath().normalize().resolve(".controlify-senses");
            Files.createDirectories(dir);
            Path file=dir.resolve("controlify-senses-"+version+"-"+loader+".jar");
            try (var recipe=new DataInputStream(new BufferedInputStream(resource("targets/"+version)))) {
                byte[] expected=recipe.readNBytes(32);
                int size=recipe.readInt();
                if (valid(file,size,expected)) return file;
                Bundle bundle=new Bundle();
                byte[] bytes;
                try { bytes=bundle.assemble(recipe); }
                finally { bundle.compressor.end(); }
                if (recipe.read()!=-1 || bytes.length!=size || !Arrays.equals(expected,sha256().digest(bytes)))
                    throw new IOException("Reconstructed bundle does not match the build. No cache update.");
                Path temp=Files.createTempFile(dir,"preparing-", ".tmp");
                try {
                    Files.write(temp,bytes);
                    try { Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException e) {
                        Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally { Files.deleteIfExists(temp); }
                return file;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare Controlify Senses for "+loader+" "+version,e);
        }
    }

    private void deflate(OutputStream out,byte[] input,int offset,int length) throws IOException {
        compressor.reset();
        var encoded=new DeflaterOutputStream(out,compressor,8192);
        encoded.write(input,offset,length);
        encoded.finish();
    }

    // ZIP headers and directory bytes stay in the recipe. File data lives in shared groups.
    private byte[] assemble(DataInputStream recipe) throws IOException {
        var out=new ByteArrayOutputStream();
        while (true) {
            switch (recipe.readUnsignedByte()) {
                case 0 -> out.write(recipe.readNBytes(recipe.readInt()));
                case 1 -> copy(recipe,out,false);
                case 2 -> copy(recipe,out,true);
                case 3 -> {
                    byte[] inner=assemble(recipe);
                    deflate(out,inner,0,inner.length);
                }
                case 4 -> { return out.toByteArray(); }
                default -> throw new IOException("Invalid Senses recipe");
            }
        }
    }

    private void copy(DataInputStream recipe,OutputStream out,boolean compressed) throws IOException {
        int group=recipe.readInt(),offset=recipe.readInt(),length=recipe.readInt();
        byte[] data=groups.get(group);
        if (data==null) {
            try (var source=resource("pool/"+group)) { data=source.readAllBytes(); }
            groups.put(group,data);
        }
        if (compressed) deflate(out,data,offset,length);
        else out.write(data,offset,length);
    }
}
