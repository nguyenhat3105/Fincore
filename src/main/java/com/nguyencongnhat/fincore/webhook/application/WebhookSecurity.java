package com.nguyencongnhat.fincore.webhook.application;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class WebhookSecurity {
    private WebhookSecurity() {}

    public static String sign(String secret, long timestamp, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return "v1="
                    + HexFormat.of()
                            .formatHex(
                                    mac.doFinal(
                                            (timestamp + "." + body)
                                                    .getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    public static void validateEndpoint(String endpointUrl, boolean allowPrivate) {
        URI uri;
        try {
            uri = URI.create(endpointUrl);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("invalid webhook endpoint");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("invalid webhook endpoint");
        if (!"https".equalsIgnoreCase(uri.getScheme())
                && !(allowPrivate && "http".equalsIgnoreCase(uri.getScheme())))
            throw new IllegalArgumentException("webhook endpoint must use HTTPS");
        if (!allowPrivate) {
            try {
                for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                    if (address.isAnyLocalAddress()
                            || address.isLoopbackAddress()
                            || address.isLinkLocalAddress()
                            || address.isSiteLocalAddress()
                            || address.isMulticastAddress())
                        throw new IllegalArgumentException("private webhook endpoint is forbidden");
                }
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException("webhook endpoint cannot be resolved");
            }
        }
    }
}
