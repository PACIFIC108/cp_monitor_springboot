package com.cpsubmission.monitor.service;

import com.cpsubmission.monitor.exception.UpstreamException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.util.Base64;

@Service
public class OpenIdService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String issuer;
    private final String clientId;
    private final String clientSecret;

    private JsonNode metadataCache;
    private JsonNode jwksCache;

    public OpenIdService(WebClient.Builder webClientBuilder,
                         ObjectMapper objectMapper,
                         @Value("${codeforces.issuer}") String issuer,
                         @Value("${codeforces.clientId}") String clientId,
                         @Value("${codeforces.clientSecret}") String clientSecret) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
        this.issuer = issuer;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    private JsonNode fetchJson(String url) {
        try {
            return webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .timeout(Duration.ofSeconds(10))
                    .block();
        } catch (Exception e) {
            throw new UpstreamException("Could not load Codeforces OpenID resource from: " + url, 502);
        }
    }

    public synchronized JsonNode getMetadata() {
        if (metadataCache == null) {
            try {
                metadataCache = fetchJson(issuer + "/.well-known/openid-configuration");
            } catch (Exception e) {
                metadataCache = null;
                throw e;
            }
        }
        return metadataCache;
    }

    private synchronized JsonNode getJwks(String jwksUri) {
        if (jwksCache == null) {
            try {
                jwksCache = fetchJson(jwksUri);
            } catch (Exception e) {
                jwksCache = null;
                throw e;
            }
        }
        return jwksCache;
    }

    private boolean verifyHmacSignature(String signingInput, String encodedSignature) {
        if (clientSecret == null || clientSecret.isEmpty()) {
            throw new UpstreamException("Codeforces client secret is not configured", 503);
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(clientSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);
            byte[] expected = mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII));
            byte[] received = Base64.getUrlDecoder().decode(encodedSignature);
            return MessageDigest.isEqual(expected, received);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean verifyRsaSignature(JsonNode header, String signingInput, String encodedSignature, JsonNode metadata) {
        String kid = header.path("kid").asText();
        String jwksUri = metadata.path("jwks_uri").asText();
        if (kid.isEmpty() || jwksUri.isEmpty()) return false;

        JsonNode jwks = getJwks(jwksUri);
        JsonNode matchingKey = null;
        if (jwks.has("keys") && jwks.get("keys").isArray()) {
            for (JsonNode key : jwks.get("keys")) {
                if (kid.equals(key.path("kid").asText()) && "RSA".equals(key.path("kty").asText())) {
                    matchingKey = key;
                    break;
                }
            }
        }

        if (matchingKey == null) {
            // Invalidate JWKS cache to try reloading key next time
            jwksCache = null;
            throw new UpstreamException("No matching Codeforces signing key", 502);
        }

        try {
            byte[] modulusBytes = Base64.getUrlDecoder().decode(matchingKey.get("n").asText());
            byte[] exponentBytes = Base64.getUrlDecoder().decode(matchingKey.get("e").asText());
            BigInteger modulus = new BigInteger(1, modulusBytes);
            BigInteger exponent = new BigInteger(1, exponentBytes);
            RSAPublicKeySpec spec = new RSAPublicKeySpec(modulus, exponent);
            KeyFactory factory = KeyFactory.getInstance("RSA");
            PublicKey publicKey = factory.generatePublic(spec);

            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initVerify(publicKey);
            signature.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            byte[] receivedSignature = Base64.getUrlDecoder().decode(encodedSignature);
            return signature.verify(receivedSignature);
        } catch (Exception e) {
            return false;
        }
    }

    public JsonNode verifyIdToken(String idToken, String expectedNonce) {
        String[] parts = idToken.split("\\.");
        if (parts.length != 3) {
            throw new UpstreamException("Malformed Codeforces ID token", 400);
        }

        String encodedHeader = parts[0];
        String encodedPayload = parts[1];
        String encodedSignature = parts[2];

        JsonNode header;
        JsonNode payload;
        try {
            header = objectMapper.readTree(Base64.getUrlDecoder().decode(encodedHeader));
            payload = objectMapper.readTree(Base64.getUrlDecoder().decode(encodedPayload));
        } catch (Exception e) {
            throw new UpstreamException("Failed to parse Codeforces ID token parts", 400);
        }

        JsonNode metadata = getMetadata();
        String signingInput = encodedHeader + "." + encodedPayload;
        String alg = header.path("alg").asText();
        boolean verified;

        if ("HS256".equals(alg)) {
            verified = verifyHmacSignature(signingInput, encodedSignature);
        } else if ("RS256".equals(alg)) {
            verified = verifyRsaSignature(header, signingInput, encodedSignature, metadata);
        } else {
            throw new UpstreamException("Unsupported ID token signature algorithm: " + (alg.isEmpty() ? "missing" : alg), 400);
        }

        if (!verified) {
            throw new UpstreamException("Invalid Codeforces ID token signature", 400);
        }

        long now = System.currentTimeMillis() / 1000L;
        String iss = payload.path("iss").asText();
        String aud = payload.path("aud").asText();
        // Aud can be an array in generic OIDC, but here it is checked against clientId
        boolean audMatch = false;
        if (payload.has("aud")) {
            JsonNode audNode = payload.get("aud");
            if (audNode.isArray()) {
                for (JsonNode node : audNode) {
                    if (clientId.equals(node.asText())) {
                        audMatch = true;
                        break;
                    }
                }
            } else {
                audMatch = clientId.equals(audNode.asText());
            }
        }

        if (!iss.equals(metadata.path("issuer").asText())) {
            throw new UpstreamException("Invalid ID token issuer", 400);
        }
        if (!audMatch) {
            throw new UpstreamException("Invalid ID token audience", 400);
        }

        long exp = payload.path("exp").asLong();
        if (exp <= now) {
            throw new UpstreamException("Expired ID token", 400);
        }

        if (payload.has("nbf")) {
            long nbf = payload.get("nbf").asLong();
            if (nbf > now + 30) {
                throw new UpstreamException("ID token is not active", 400);
            }
        }

        if (payload.has("iat")) {
            long iat = payload.get("iat").asLong();
            if (iat > now + 30) {
                throw new UpstreamException("ID token was issued in the future", 400);
            }
        }

        String nonce = payload.path("nonce").asText();
        if (!nonce.equals(expectedNonce)) {
            throw new UpstreamException("Invalid OAuth nonce", 400);
        }

        return payload;
    }
}
