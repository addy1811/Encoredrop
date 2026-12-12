package com.encoredrop.inventory.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** HMAC-SHA256 over the event's fields. Proves an event came from a service that knows the shared secret. */
public class EventSigner {

    private final byte[] key;

    public EventSigner(String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Event signing secret must be at least 32 characters");
        }
        this.key = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(Object... parts) {
        StringBuilder data = new StringBuilder();
        for (Object part : parts) {
            data.append(part).append('|');
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean verify(String signature, Object... parts) {
        return signature != null && MessageDigest.isEqual(
                sign(parts).getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
    }
}
