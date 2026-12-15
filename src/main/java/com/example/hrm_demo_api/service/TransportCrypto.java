package com.example.hrm_demo_api.service;

import com.example.hrm_demo_api.dto.transport.TransportContext;
import com.example.hrm_demo_api.exception.InvalidTransportException;
import com.example.hrm_demo_api.exception.UnknownTransportKeyException;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.util.Base64URL;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.*;

/** Standard compact JWE: RSA-OAEP-256 bootstrap envelope and dir/A256GCM data envelopes. */
@Service
public class TransportCrypto {
    private final RSAKey active;
    private final Map<String, RSAKey> keys = new HashMap<>();
    private final JsonMapper json;

    public TransportCrypto(JsonMapper json,
            @Value("${app.transport.private-key-base64:}") String configured,
            @Value("${app.transport.previous-private-key-base64:}") String previous) throws Exception {
        this.json = json;
        active = configured.isBlank() ? new RSAKeyGenerator(3072).generate() : readKey(configured);
        String kid = active.computeThumbprint().toString();
        keys.put(kid, active);
        if (!previous.isBlank()) {
            var old = readKey(previous);
            keys.put(old.computeThumbprint().toString(), old);
        }
    }
    private RSAKey readKey(String encoded) throws Exception {
        var privateKey = (RSAPrivateCrtKey) KeyFactory.getInstance("RSA").generatePrivate(
                new PKCS8EncodedKeySpec(Base64.getDecoder().decode(encoded.trim())));
        if (privateKey.getModulus().bitLength() < 3072) throw new IllegalArgumentException("Transport RSA key must be at least 3072 bits");
        var publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
        return new RSAKey.Builder(publicKey).privateKey(privateKey).build();
    }
    public Map<String, Object> publicKey() throws JOSEException {
        return Map.of("kid", active.computeThumbprint().toString(), "jwk", active.toPublicJWK().toJSONObject(), "cacheSeconds", 300);
    }
    public TransportContext open(String compact, String method, String route) {
        try {
            if (compact == null || compact.length() > 6000) throw new InvalidTransportException();
            var envelope = JWEObject.parse(compact);
            checkHeader(envelope.getHeader(), JWEAlgorithm.RSA_OAEP_256);
            if (!"HRM-CTX".equals(envelope.getHeader().getType().toString())) throw new InvalidTransportException();
            var key = keys.get(envelope.getHeader().getKeyID());
            if (key == null) throw new UnknownTransportKeyException();
            envelope.decrypt(new RSADecrypter(key));
            var data = json.readTree(envelope.getPayload().toBytes());
            String id = data.path("id").asText();
            long issued = data.path("iat").asLong(0);
            long now = Instant.now().getEpochSecond();
            byte[] secret = Base64URL.from(data.path("key").asText()).decode();
            if (data.path("v").asInt() != 1 || !id.matches("[a-f0-9-]{36}") || secret.length != 32
                    || issued < now - 120 || issued > now + 30
                    || !method.equals(data.path("method").asText()) || !route.equals(data.path("route").asText())) throw new InvalidTransportException();
            if (!data.path("body").isBoolean() || !data.path("query").isBoolean()) throw new InvalidTransportException();
            return new TransportContext(id, method, route, secret, data.path("body").asBoolean(), data.path("query").asBoolean());
        } catch (UnknownTransportKeyException failure) { throw failure; }
        catch (Exception failure) { throw new InvalidTransportException(); }
    }
    private void checkHeader(JWEHeader header, JWEAlgorithm algorithm) {
        if (!algorithm.equals(header.getAlgorithm()) || !EncryptionMethod.A256GCM.equals(header.getEncryptionMethod())
                || header.getCompressionAlgorithm() != null || (header.getCriticalParams() != null && !header.getCriticalParams().isEmpty())) throw new InvalidTransportException();
    }
    public byte[] decrypt(TransportContext context, String compact, String part) {
        try {
            var envelope = JWEObject.parse(compact);
            checkHeader(envelope.getHeader(), JWEAlgorithm.DIR);
            var header = envelope.getHeader();
            if (!context.id().equals(header.getCustomParam("rid")) || !part.equals(header.getCustomParam("part"))
                    || !context.method().equals(header.getCustomParam("method")) || !context.route().equals(header.getCustomParam("route"))) throw new InvalidTransportException();
            envelope.decrypt(new DirectDecrypter(context.key()));
            return envelope.getPayload().toBytes();
        } catch (Exception failure) { throw new InvalidTransportException(); }
    }
    public String encryptResponse(TransportContext context, int status, String contentType, byte[] body) {
        try {
            var header = new JWEHeader.Builder(JWEAlgorithm.DIR, EncryptionMethod.A256GCM)
                    .customParam("rid", context.id()).customParam("part", "response")
                    .customParam("method", context.method()).customParam("route", context.route()).customParam("status", status).build();
            var payload = json.writeValueAsBytes(Map.of("contentType", contentType == null ? "application/json" : contentType,
                    "body", new String(body, StandardCharsets.UTF_8)));
            var envelope = new JWEObject(header, new Payload(payload));
            envelope.encrypt(new DirectEncrypter(context.key()));
            return json.writeValueAsString(Map.of("data", envelope.serialize()));
        } catch (Exception failure) { throw new IllegalStateException("Unable to encrypt response", failure); }
    }
}
