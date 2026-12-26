package me.mykindos.betterpvp.buildmod;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import lombok.Value;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/** What the Build mod workflow says about the newest version, signed with its key. */
@Value
class ModRelease {

    int build;
    /** Which servers it works with, see {@link me.mykindos.betterpvp.buildmod.protocol.Hello}. */
    int protocol;
    /** The versions of the game, the loader and other mods that it needs, by their id. */
    Map<String, String> depends;
    /** Of the jar. */
    String sha256;

    /**
     * @param file the signature on the first line, and what it is of below that
     * @throws GeneralSecurityException when it isn't ours
     */
    static ModRelease read(byte[] file, PublicKey key) throws GeneralSecurityException {
        final int end = new String(file, StandardCharsets.ISO_8859_1).indexOf('\n');
        if (end < 0) {
            throw new SignatureException("There is no signature");
        }
        final byte[] signed = Arrays.copyOfRange(file, end + 1, file.length);
        final Signature signature = Signature.getInstance("Ed25519");
        signature.initVerify(key);
        signature.update(signed);
        try {
            if (signature.verify(Base64.getDecoder().decode(new String(file, 0, end, StandardCharsets.ISO_8859_1).strip()))) {
                return new Gson().fromJson(new String(signed, StandardCharsets.UTF_8), ModRelease.class);
            }
        } catch (IllegalArgumentException | JsonParseException e) {
            throw new SignatureException("It can't be read", e);
        }
        throw new SignatureException("The signature isn't ours");
    }

    /** Whether the loader would start it. Otherwise it goes on with the old one. */
    boolean canStart() {
        return depends.entrySet().stream().allMatch(needed -> {
            try {
                final VersionPredicate version = VersionPredicate.parse(needed.getValue());
                return FabricLoader.getInstance().getModContainer(needed.getKey()).filter(mod -> version.test(mod.getMetadata().getVersion())).isPresent();
            } catch (VersionParsingException e) {
                return false;
            }
        });
    }

    void check(byte[] jar) throws GeneralSecurityException {
        if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar)).equals(sha256)) {
            throw new SignatureException("The jar isn't the one that was signed");
        }
    }
}
