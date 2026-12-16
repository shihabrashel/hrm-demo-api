package com.example.hrm_demo_api.filter;

import java.lang.reflect.Type;
import java.util.Locale;

import com.example.hrm_demo_api.service.ApplicationLogService;
import com.example.hrm_demo_api.service.ApplicationLogService.Severity;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@ControllerAdvice
public class RequestPayloadLoggingAdvice extends RequestBodyAdviceAdapter {

    private final ApplicationLogService applicationLogService;
    private final ObjectMapper objectMapper;

    public RequestPayloadLoggingAdvice(ApplicationLogService applicationLogService
    ,ObjectMapper objectMapper) {
        this.applicationLogService = applicationLogService;
        this.objectMapper=objectMapper;
    }

    @Override
    public boolean supports(
            MethodParameter parameter,
            Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType
    ) {
        return true;
    }

    @Override
    public Object afterBodyRead(
            Object body,
            HttpInputMessage inputMessage,
            MethodParameter parameter,
            Type targetType,
            Class<? extends HttpMessageConverter<?>> converterType
    ) {
        String requestId = MDC.get("requestId");
        if (requestId != null) {
            applicationLogService.log(
                    Severity.INFO,
                    "HTTP_REQUEST_PAYLOAD",
                    "requestId=%s bodyType=%s payload=%s"
                            .formatted(requestId, body.getClass().getSimpleName(), safePayload(body)),
                    null
            );
        }

        return body;
    }

    private String safePayload(Object body) {
        if (body == null) {
            return "null";
        }

        try {
            JsonNode payload = objectMapper.valueToTree(body);
            JsonNode logPayload = payload.deepCopy();

            redactPasswordFields(logPayload);

            return objectMapper.writeValueAsString(logPayload);
        } catch (RuntimeException exception) {
            return "[payload unavailable]";
        }
    }

    private void redactPasswordFields(JsonNode node) {
        if (node instanceof ObjectNode object) {
            for (var field : object.properties()) {
                String fieldName = field.getKey();
                String normalizedName = fieldName.toLowerCase(Locale.ROOT);

                if (normalizedName.contains("password")) {
                    object.put(fieldName, "[omitted]");
                } else {
                    redactPasswordFields(field.getValue());
                }
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                redactPasswordFields(item);
            }
        }
    }
}
