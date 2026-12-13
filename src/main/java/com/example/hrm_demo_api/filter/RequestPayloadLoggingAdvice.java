package com.example.hrm_demo_api.filter;

import java.lang.reflect.Type;

import com.example.hrm_demo_api.dto.employee.CreateEmployeeRequest;
import com.example.hrm_demo_api.service.ApplicationLogService;
import com.example.hrm_demo_api.service.ApplicationLogService.Severity;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

@ControllerAdvice
public class RequestPayloadLoggingAdvice extends RequestBodyAdviceAdapter {

    private final ApplicationLogService applicationLogService;

    public RequestPayloadLoggingAdvice(ApplicationLogService applicationLogService) {
        this.applicationLogService = applicationLogService;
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
        if (body instanceof CreateEmployeeRequest employee) {
            String code = employee.employeeCode();
            if (code != null && code.matches("[A-Za-z0-9_-]{1,50}")) {
                return "{employeeCode=" + code + "}";
            }
        }

        return "[omitted]";
    }
}