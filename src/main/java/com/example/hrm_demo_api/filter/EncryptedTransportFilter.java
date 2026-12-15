package com.example.hrm_demo_api.filter;

import com.example.hrm_demo_api.dto.transport.TransportContext;
import com.example.hrm_demo_api.exception.InvalidTransportException;
import com.example.hrm_demo_api.exception.UnknownTransportKeyException;
import com.example.hrm_demo_api.service.TransportCrypto;
import com.example.hrm_demo_api.service.TransportReplayGuard;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.springframework.web.util.ServletRequestPathUtils;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class EncryptedTransportFilter extends OncePerRequestFilter {
    public static final String ENCRYPTED_ATTRIBUTE = EncryptedTransportFilter.class.getName();
    private static final int MAX_BODY = 1_048_576;
    private static final Pattern ID_ROUTE = Pattern.compile("^(.*/(?:employees|users))/([^/]+)$");
    private final TransportCrypto crypto;
    private final TransportReplayGuard replay;
    private final JsonMapper json;
    private final String basePath;
    public EncryptedTransportFilter(TransportCrypto crypto, TransportReplayGuard replay, JsonMapper json,
                                    @Value("${app.api.base-path}") String basePath) {
        this.crypto = crypto; this.replay = replay; this.json = json; this.basePath = basePath;
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "OPTIONS".equals(request.getMethod()) || !path.startsWith(basePath + "/")
                || ("GET".equals(request.getMethod()) && path.equals(basePath + "/transport/key"));
    }
    @Override protected void doFilterInternal(HttpServletRequest request
            , HttpServletResponse response
            , FilterChain chain) throws IOException, ServletException {
        TransportContext context = null;
        try {
            var matcher = ID_ROUTE.matcher(request.getRequestURI());
            boolean idRoute = matcher.matches();
            String route = idRoute ? matcher.group(1) + "/{id}" : request.getRequestURI();
            context = crypto.open(request.getHeader("X-Transport"), request.getMethod(), route);
            if (!replay.claim(context.id())) throw new InvalidTransportException();
            String decodedUri = request.getRequestURI();
            if (idRoute) {
                String id = new String(crypto.decrypt(context, matcher.group(2), "path:id"), StandardCharsets.UTF_8);
                if (!id.matches("[1-9][0-9]{0,18}")) throw new InvalidTransportException();
                try { Long.parseLong(id); } catch (NumberFormatException failure) { throw new InvalidTransportException(); }
                decodedUri = matcher.group(1) + "/" + id;
            }
            var parameters = new LinkedHashMap<String, String[]>();
            if (context.query() != (request.getQueryString() != null && !request.getQueryString().isEmpty())) throw new InvalidTransportException();
            if (request.getQueryString() != null && !request.getQueryString().isEmpty()) {
                if (request.getParameterMap().size() != 1 || request.getParameterValues("data") == null
                        || request.getParameterValues("data").length != 1) throw new InvalidTransportException();
                var query = json.readTree(crypto.decrypt(context, request.getParameter("data"), "query"));
                if (!query.isObject() || query.size() > 100) throw new InvalidTransportException();
                for (var entry : query.properties()) {
                    if (!entry.getValue().isArray() || entry.getValue().size() > 100) throw new InvalidTransportException();
                    var values = new ArrayList<String>();
                    for (var value : entry.getValue()) {
                        if (!value.isString()) throw new InvalidTransportException();
                        values.add(value.asText());
                    }
                    parameters.put(entry.getKey(), values.toArray(String[]::new));
                }
            }
            byte[] incoming = request.getInputStream().readNBytes(MAX_BODY + 1);
            if (incoming.length > MAX_BODY) { writeError(response, context, 413, "Request too large"); return; }
            if (context.body() != (incoming.length > 0)) throw new InvalidTransportException();
            byte[] body = new byte[0];
            if (incoming.length > 0) {
                var envelope = json.readTree(incoming);
                if (!envelope.isObject() || envelope.size() != 1 || !envelope.path("data").isString()) throw new InvalidTransportException();
                body = crypto.decrypt(context, envelope.path("data").asText(), "body");
                json.readTree(body); // Only JSON payloads are accepted by this transport.
            }
            var wrapped = new DecryptedRequest(request, decodedUri, body, parameters);
            wrapped.setAttribute(ENCRYPTED_ATTRIBUTE, true);
            wrapped.removeAttribute(ServletRequestPathUtils.PATH_ATTRIBUTE);
            var capture = new ContentCachingResponseWrapper(response) {
                @Override public void sendError(int status) throws IOException { setStatus(status); resetBuffer(); }
                @Override public void sendError(int status, String message) throws IOException { sendError(status); }
            };
            try { chain.doFilter(wrapped, capture); }
            catch (Exception failure) {
                capture.resetBuffer(); capture.setStatus(500); capture.setContentType("application/json");
                capture.getOutputStream().write(json.writeValueAsBytes(Map.of("detail", "Unable to process request")));
            }
            int status = capture.getStatus();
            response.setHeader("Cache-Control", "no-store");
            if (status == 204 || status == 205 || status == 304 || "HEAD".equals(request.getMethod())) return;
            byte[] encrypted = crypto.encryptResponse(context, status, capture.getContentType(), capture.getContentAsByteArray()).getBytes(StandardCharsets.UTF_8);
            response.setHeader("Content-Encoding", null);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setContentLength(encrypted.length);
            response.getOutputStream().write(encrypted);
        } catch (UnknownTransportKeyException failure) {
            // No action has run. Client may fetch the current public key and retry once.
            response.setHeader("X-Transport-Error", "key-expired");
            writeError(response, null, 400, "Encryption key is unavailable");
        } catch (InvalidTransportException failure) {
            writeError(response, context, 400, "Invalid encrypted request");
        } catch (DataAccessException failure) {
            writeError(response, context, 503, "Encrypted transport is temporarily unavailable");
        } catch (Exception failure) {
            writeError(response, context, 400, "Invalid encrypted request");
        }
    }
    private void writeError(HttpServletResponse response, TransportContext context, int status, String detail) throws IOException {
        response.resetBuffer(); response.setStatus(status); response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        byte[] plain = json.writeValueAsBytes(Map.of("detail", detail));
        byte[] output = context == null ? json.writeValueAsBytes(Map.of("code", "TRANSPORT_INVALID"))
                : crypto.encryptResponse(context, status, "application/json", plain).getBytes(StandardCharsets.UTF_8);
        response.setContentLength(output.length); response.getOutputStream().write(output);
    }
}
