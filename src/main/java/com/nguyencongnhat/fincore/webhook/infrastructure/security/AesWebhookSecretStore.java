package com.nguyencongnhat.fincore.webhook.infrastructure.security;

import com.nguyencongnhat.fincore.webhook.application.WebhookProperties;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookSecretStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
class AesWebhookSecretStore implements WebhookSecretStore {
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    AesWebhookSecretStore(WebhookProperties properties) {
        try {
            key =
                    new SecretKeySpec(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(
                                            properties
                                                    .encryptionKey()
                                                    .getBytes(StandardCharsets.UTF_8)),
                            "AES");
        } catch (Exception e) {
            throw new IllegalStateException("webhook encryption unavailable", e);
        }
    }

    @Override
    public EncryptedSecret encrypt(String secret) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new EncryptedSecret(cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8)), iv);
        } catch (Exception e) {
            throw new IllegalStateException("webhook secret encryption failed", e);
        }
    }

    @Override
    public String decrypt(byte[] encrypted, byte[] iv) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("webhook secret decryption failed", e);
        }
    }

    @Override
    public String hash(String secret) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("webhook secret hashing failed", e);
        }
    }
}
