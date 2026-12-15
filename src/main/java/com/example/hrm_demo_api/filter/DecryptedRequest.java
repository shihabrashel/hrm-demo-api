package com.example.hrm_demo_api.filter;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class DecryptedRequest extends HttpServletRequestWrapper {
    private final byte[] body;
    private final String uri;
    private final Map<String, String[]> parameters;
    DecryptedRequest(HttpServletRequest original, String uri, byte[] body, Map<String, String[]> parameters) {
        super(original); this.uri = uri; this.body = body;
        this.parameters = Collections.unmodifiableMap(parameters);
    }
    @Override public String getRequestURI() { return uri; }
    @Override public String getServletPath() { return uri.substring(getContextPath().length()); }
    @Override public String getPathInfo() { return null; }
    @Override public StringBuffer getRequestURL() {
        String original = super.getRequestURL().toString();
        return new StringBuffer(original.substring(0, original.length() - super.getRequestURI().length()) + uri);
    }
    @Override public String getParameter(String name) { var values = parameters.get(name); return values == null || values.length == 0 ? null : values[0]; }
    @Override public String[] getParameterValues(String name) { var values = parameters.get(name); return values == null ? null : values.clone(); }
    @Override public Enumeration<String> getParameterNames() { return Collections.enumeration(parameters.keySet()); }
    @Override public Map<String, String[]> getParameterMap() {
        var copy = new LinkedHashMap<String, String[]>();
        parameters.forEach((key, value) -> copy.put(key, value.clone()));
        return Collections.unmodifiableMap(copy);
    }
    @Override public int getContentLength() { return body.length; }
    @Override public long getContentLengthLong() { return body.length; }
    @Override public String getContentType() { return body.length == 0 ? null : "application/json"; }
    @Override public String getHeader(String name) {
        if ("Content-Length".equalsIgnoreCase(name)) return String.valueOf(body.length);
        if ("Content-Type".equalsIgnoreCase(name)) return getContentType();
        return super.getHeader(name);
    }
    @Override public Enumeration<String> getHeaders(String name) {
        if ("Content-Length".equalsIgnoreCase(name) || "Content-Type".equalsIgnoreCase(name)) {
            var value = getHeader(name); return Collections.enumeration(value == null ? List.of() : List.of(value));
        }
        return super.getHeaders(name);
    }
    @Override public BufferedReader getReader() { return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8)); }
    @Override public ServletInputStream getInputStream() {
        var input = new ByteArrayInputStream(body);
        return new ServletInputStream() {
            @Override public int read() { return input.read(); }
            @Override public boolean isFinished() { return input.available() == 0; }
            @Override public boolean isReady() { return true; }
            @Override public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException("Synchronous JSON transport only"); }
        };
    }
}
