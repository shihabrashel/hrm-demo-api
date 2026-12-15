package com.example.hrm_demo_api.filter;

import com.example.hrm_demo_api.config.*;
import com.example.hrm_demo_api.controller.TransportKeyController;
import com.example.hrm_demo_api.service.TransportCrypto;
import com.example.hrm_demo_api.service.TransportReplayGuard;
import com.example.hrm_demo_api.service.ApplicationLogService;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {EncryptedTransportTests.Endpoints.class, TransportKeyController.class}, properties = {
    "app.api.auth-path=/api/v1/auth", "app.api.base-path=/api/v1", "app.cors.allowed-origin=http://localhost:5173"
})
@Import({SecurityConfig.class, CorsConfig.class, TransportConfig.class, TransportCrypto.class,
    EncryptedTransportFilter.class, EncryptedTransportTests.TestSecurity.class, EncryptedTransportTests.Endpoints.class})
class EncryptedTransportTests {
    @TestConfiguration @EnableWebSecurity static class TestSecurity {}
    @RestController @RequestMapping("/api/v1") static class Endpoints {
        static final AtomicInteger writes = new AtomicInteger();
        record Input(@NotBlank String fullName) {}
        @PostMapping("/employees") @RolesAllowed("HR_ADMIN")
        Map<String, Object> create(@Valid @RequestBody Input input) { writes.incrementAndGet(); return Map.of("fullName", input.fullName(), "id", 7); }
        @GetMapping("/employees/{id}") @RolesAllowed("HR_ADMIN")
        Map<String, Object> get(@PathVariable("id") Long id) { return Map.of("id", id); }
        @GetMapping("/logs/audit") @RolesAllowed("HR_ADMIN")
        Map<String, Object> query(@RequestParam("size") int size, @RequestParam("entityType") String type) { return Map.of("size", size, "entityType", type); }
        @DeleteMapping("/users/{id}") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
        void delete(@PathVariable("id") Long id) {}
        @GetMapping("/failure") void fail() { throw new IllegalStateException("private exception data"); }
        @PostMapping("/auth/login") Map<String, Object> login(@RequestBody Map<String, Object> data) { return Map.of("challengeId", "challenge"); }
    }
    @Autowired MockMvc mvc;
    @Autowired TransportCrypto crypto;
    @Autowired JsonMapper json;
    @MockitoBean TransportReplayGuard replay;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean ApplicationLogService logging;
    @BeforeEach void setup() {
        var ids = ConcurrentHashMap.<String>newKeySet();
        when(replay.claim(anyString())).thenAnswer(call -> ids.add(call.getArgument(0)));
        when(decoder.decode("admin")).thenReturn(Jwt.withTokenValue("admin").header("alg", "HS256").subject("1").claim("roles", List.of("HR_ADMIN")).build());
        when(decoder.decode("employee")).thenReturn(Jwt.withTokenValue("employee").header("alg", "HS256").subject("2").claim("roles", List.of("EMPLOYEE")).build());
        Endpoints.writes.set(0);
    }
    class Request {
        final byte[] secret = new byte[32];
        final String id = UUID.randomUUID().toString();
        final String method, route, path;
        boolean hasBody, hasQuery;
        long issued = Instant.now().getEpochSecond();
        Request(String method, String path) {
            this.method = method; this.path = path;
            this.route = path.replaceFirst("(/(?:employees|users))/[0-9]+$", "$1/{id}");
            new SecureRandom().nextBytes(secret);
        }
        String part(String data, String part) throws Exception {
            var header = new JWEHeader.Builder(JWEAlgorithm.DIR, EncryptionMethod.A256GCM)
                .customParam("rid", id).customParam("method", method).customParam("route", route).customParam("part", part).build();
            var jwe = new JWEObject(header, new Payload(data)); jwe.encrypt(new DirectEncrypter(secret)); return jwe.serialize();
        }
        String context() throws Exception {
            var published = crypto.publicKey();
            var header = new JWEHeader.Builder(JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A256GCM).keyID((String) published.get("kid")).type(new JOSEObjectType("HRM-CTX")).build();
            var data = Map.of("v", 1, "id", id, "iat", issued, "method", method, "route", route, "key", Base64URL.encode(secret).toString(), "body", hasBody, "query", hasQuery);
            var jwe = new JWEObject(header, new Payload(json.writeValueAsBytes(data)));
            jwe.encrypt(new RSAEncrypter(RSAKey.parse((Map<String, Object>) published.get("jwk"))));
            return jwe.serialize();
        }
        MockHttpServletRequestBuilder build(String body, Map<String, Object> query, String token) throws Exception {
            hasBody = body != null; hasQuery = query != null;
            String wirePath = path;
            if (!path.equals(route)) {
                String value = path.substring(path.lastIndexOf('/') + 1);
                wirePath = path.substring(0, path.lastIndexOf('/') + 1) + part(value, "path:id");
            }
            var builder = request(org.springframework.http.HttpMethod.valueOf(method), wirePath).header("X-Transport", context());
            if (token != null) builder.header("Authorization", "Bearer " + token);
            if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("data", part(body, "body"))));
            if (query != null) builder.queryParam("data", part(json.writeValueAsString(query), "query"));
            return builder;
        }
        String decode(String response, int status) throws Exception {
            var value = JWEObject.parse(json.readTree(response).path("data").asText());
            assertEquals(id, value.getHeader().getCustomParam("rid"));
            assertEquals(status, ((Number) value.getHeader().getCustomParam("status")).intValue());
            value.decrypt(new DirectDecrypter(secret));
            return json.readTree(value.getPayload().toBytes()).path("body").asText();
        }
    }
    @Test void bodyQueryAndPathRoundTrip() throws Exception {
        var create = new Request("POST", "/api/v1/employees");
        var result = mvc.perform(create.build("{\"fullName\":\"Alex বাংলা\"}", null, "admin")).andExpect(status().isOk()).andReturn();
        assertFalse(result.getResponse().getContentAsString().contains("Alex"));
        assertTrue(create.decode(result.getResponse().getContentAsString(), 200).contains("Alex বাংলা"));
        assertEquals(1, Endpoints.writes.get());
        var get = new Request("GET", "/api/v1/employees/7");
        var fetched = mvc.perform(get.build(null, null, "admin")).andExpect(status().isOk()).andReturn();
        assertEquals(7, json.readTree(get.decode(fetched.getResponse().getContentAsString(), 200)).path("id").asInt());
        var query = new Request("GET", "/api/v1/logs/audit");
        var filtered = mvc.perform(query.build(null, Map.of("size", List.of("20"), "entityType", List.of("EMPLOYEE")), "admin")).andExpect(status().isOk()).andReturn();
        assertEquals("EMPLOYEE", json.readTree(query.decode(filtered.getResponse().getContentAsString(), 200)).path("entityType").asText());
    }
    @Test void securityAndValidationErrorsAreEncrypted() throws Exception {
        var unauthorized = new Request("GET", "/api/v1/employees/7");
        var first = mvc.perform(unauthorized.build(null, null, null)).andExpect(status().isUnauthorized()).andReturn();
        unauthorized.decode(first.getResponse().getContentAsString(), 401);
        var forbidden = new Request("POST", "/api/v1/employees");
        var second = mvc.perform(forbidden.build("{\"fullName\":\"Alex\"}", null, "employee")).andExpect(status().isForbidden()).andReturn();
        forbidden.decode(second.getResponse().getContentAsString(), 403);
        var invalid = new Request("POST", "/api/v1/employees");
        var third = mvc.perform(invalid.build("{\"fullName\":\"\"}", null, "admin")).andExpect(status().isBadRequest()).andReturn();
        invalid.decode(third.getResponse().getContentAsString(), 400);
        var failed = new Request("GET", "/api/v1/failure");
        var fourth = mvc.perform(failed.build(null, null, "admin")).andExpect(status().isInternalServerError()).andReturn();
        assertFalse(failed.decode(fourth.getResponse().getContentAsString(), 500).contains("private exception"));
    }
    @Test void plaintextTamperingReplayAndExpiredRequestsAreRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"secret\"}")).andExpect(status().isBadRequest());
        var request = new Request("POST", "/api/v1/employees");
        var wire = request.build("{\"fullName\":\"Alex\"}", null, "admin");
        mvc.perform(wire).andExpect(status().isOk());
        var duplicate = mvc.perform(request.build("{\"fullName\":\"Alex\"}", null, "admin")).andExpect(status().isBadRequest()).andReturn();
        request.decode(duplicate.getResponse().getContentAsString(), 400);
        assertEquals(1, Endpoints.writes.get());
        var tampered = new Request("POST", "/api/v1/employees");
        var bad = tampered.build("{\"fullName\":\"Alex\"}", null, "admin").content("{\"fullName\":\"plaintext\"}");
        var rejected = mvc.perform(bad).andExpect(status().isBadRequest()).andReturn();
        tampered.decode(rejected.getResponse().getContentAsString(), 400);
        var expired = new Request("GET", "/api/v1/employees/7"); expired.issued -= 600;
        mvc.perform(expired.build(null, null, "admin")).andExpect(status().isBadRequest());
        assertEquals(1, Endpoints.writes.get());
    }
    @Test void ciphertextBindingsAndParameterPresenceCannotBeChanged() throws Exception {
        var tampered = new Request("POST", "/api/v1/employees");
        var builder = tampered.build("{\"fullName\":\"Alex\"}", null, "admin");
        String[] pieces = tampered.part("{\"fullName\":\"Alex\"}", "body").split("\\.", -1);
        pieces[3] = (pieces[3].startsWith("A") ? "B" : "A") + pieces[3].substring(1);
        builder.content(json.writeValueAsBytes(Map.of("data", String.join(".", pieces))));
        var result = mvc.perform(builder).andExpect(status().isBadRequest()).andReturn();
        tampered.decode(result.getResponse().getContentAsString(), 400);
        var wrongPart = new Request("POST", "/api/v1/employees");
        var substituted = wrongPart.build("{\"fullName\":\"Alex\"}", null, "admin")
                .content(json.writeValueAsBytes(Map.of("data", wrongPart.part("{}", "query"))));
        mvc.perform(substituted).andExpect(status().isBadRequest());
        var missing = new Request("GET", "/api/v1/logs/audit");
        missing.hasQuery = true;
        mvc.perform(get(missing.path).header("X-Transport", missing.context()).header("Authorization", "Bearer admin"))
                .andExpect(status().isBadRequest());
        var plaintext = new Request("GET", "/api/v1/logs/audit");
        mvc.perform(plaintext.build(null, null, "admin").queryParam("size", "20")).andExpect(status().isBadRequest());
        assertEquals(0, Endpoints.writes.get());
    }
    @Test void replayStoreFailureIsEncryptedAndFailsClosed() throws Exception {
        when(replay.claim(anyString())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("unavailable"));
        var request = new Request("POST", "/api/v1/employees");
        var result = mvc.perform(request.build("{\"fullName\":\"Alex\"}", null, "admin"))
                .andExpect(status().isServiceUnavailable()).andReturn();
        assertTrue(request.decode(result.getResponse().getContentAsString(), 503).contains("temporarily unavailable"));
        assertEquals(0, Endpoints.writes.get());
    }
    @Test void bootstrapCorsPublicLoginAndEmptyResponsesWork() throws Exception {
        mvc.perform(get("/api/v1/transport/key")).andExpect(status().isOk()).andExpect(jsonPath("$.jwk.kty").value("RSA")).andExpect(jsonPath("$.jwk.d").doesNotExist());
        mvc.perform(options("/api/v1/employees").header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "X-Transport,Content-Type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        var login = new Request("POST", "/api/v1/auth/login");
        var logged = mvc.perform(login.build("{\"password\":\"secret\"}", null, null)).andExpect(status().isOk()).andReturn();
        assertTrue(login.decode(logged.getResponse().getContentAsString(), 200).contains("challengeId"));
        var deletion = new Request("DELETE", "/api/v1/users/7");
        mvc.perform(deletion.build(null, null, "admin")).andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test void realFrontendJoseInteroperatesWithJavaSecurityChain() throws Exception {
        var frontend = java.nio.file.Path.of("..", "hrm-demo-web").toAbsolutePath().normalize();
        org.junit.jupiter.api.Assumptions.assumeTrue(java.nio.file.Files.exists(frontend.resolve("node_modules/jose")));
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/api/", exchange -> {
            try {
                var uri = exchange.getRequestURI();
                var builder = request(org.springframework.http.HttpMethod.valueOf(exchange.getRequestMethod()), uri.getPath());
                exchange.getRequestHeaders().forEach((name, values) -> builder.header(name, values.toArray()));
                if (uri.getRawQuery() != null) {
                    for (String entry : uri.getRawQuery().split("&")) {
                        String[] pair = entry.split("=", 2);
                        builder.queryParam(java.net.URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                                pair.length == 2 ? java.net.URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "");
                    }
                }
                builder.content(exchange.getRequestBody().readAllBytes());
                var result = mvc.perform(builder).andReturn().getResponse();
                for (String name : result.getHeaderNames()) {
                    if (!name.equalsIgnoreCase("Content-Length") && !name.equalsIgnoreCase("Transfer-Encoding")) {
                        exchange.getResponseHeaders().put(name, new ArrayList<>(result.getHeaders(name)));
                    }
                }
                byte[] body = result.getContentAsByteArray();
                exchange.sendResponseHeaders(result.getStatus(), result.getStatus() == 204 ? -1 : body.length);
                exchange.getResponseBody().write(body);
            } catch (Exception failure) {
                exchange.sendResponseHeaders(500, -1);
            } finally { exchange.close(); }
        });
        server.start();
        try {
            var output = java.nio.file.Path.of("target", "node-transport-interop.log").toAbsolutePath();
            var process = new ProcessBuilder("node", "tests/transport-interop.mjs", "http://127.0.0.1:" + server.getAddress().getPort())
                    .directory(frontend.toFile()).redirectErrorStream(true).redirectOutput(output.toFile()).start();
            boolean finished = process.waitFor(45, java.util.concurrent.TimeUnit.SECONDS);
            if (!finished) process.destroyForcibly();
            assertTrue(finished, "Frontend interoperability test timed out");
            assertEquals(0, process.exitValue(), java.nio.file.Files.readString(output));
        } finally { server.stop(0); executor.shutdownNow(); }
    }
}
