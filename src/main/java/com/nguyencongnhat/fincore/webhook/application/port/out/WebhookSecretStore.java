package com.nguyencongnhat.fincore.webhook.application.port.out;

public interface WebhookSecretStore {
    EncryptedSecret encrypt(String secret);

    String decrypt(byte[] encrypted, byte[] iv);

    String hash(String secret);

    record EncryptedSecret(byte[] encrypted, byte[] iv) {}
}
