package com.example.hrm_demo_api.exception;

import com.example.hrm_demo_api.config.RequestLogContextConfig;
import com.example.hrm_demo_api.filter.RequestLoggingFilter;
import com.example.hrm_demo_api.service.ApplicationLogService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.security.NoSuchAlgorithmException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private final ApplicationLogService applicationLogService;
    public GlobalExceptionHandler(ApplicationLogService applicationLogService){
        this.applicationLogService=applicationLogService;
    }

    @ExceptionHandler({
            org.springframework.web.bind.MethodArgumentNotValidException.class,
            org.springframework.web.method.annotation.HandlerMethodValidationException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            jakarta.validation.ConstraintViolationException.class
    })
    public ProblemDetail handleInvalidRequest(
            Exception exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.BAD_REQUEST;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, "Request validation failed.");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(
            BadCredentialsException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.UNAUTHORIZED;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, "Invalid username or password");
    }

    @ExceptionHandler(NoSuchAlgorithmException.class)
    public ProblemDetail handleHashingFailure(
            NoSuchAlgorithmException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.INTERNAL_SERVER_ERROR;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, "Unable to issue a refresh token");
    }

    @ExceptionHandler(LoginRateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> handleLoginRateLimit(
            LoginRateLimitExceededException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.TOO_MANY_REQUESTS;
        logHandledException(request, exception, status);

        var problem = ProblemDetail.forStatusAndDetail(
                status, "Too many login requests. Try again shortly."
        );

        return ResponseEntity.status(status)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(DuplicateEmployeeCodeException.class)
    public ProblemDetail handleDuplicateEmployeeCode(
            DuplicateEmployeeCodeException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.CONFLICT;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, "Employee code already exists.");
    }

    @ExceptionHandler(EmployeeNotFoundException.class)
    public ProblemDetail handleEmployeeNotFound(
            EmployeeNotFoundException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.NOT_FOUND;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }

    @ExceptionHandler(UserAccountConflictException.class)
    public ProblemDetail handleUserAccountConflict(
            UserAccountConflictException exception,
            HttpServletRequest request
    ) {
        var status = HttpStatus.CONFLICT;
        logHandledException(request, exception, status);
        return ProblemDetail.forStatusAndDetail(status, exception.getMessage());
    }
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {
        String requestId = (String) request.getAttribute(
                RequestLoggingFilter.REQUEST_ID_ATTRIBUTE
        );

        Long userId = (Long) request.getAttribute(
                RequestLogContextConfig.USER_ID_ATTRIBUTE
        );

        applicationLogService.log(
                ApplicationLogService.Severity.ERROR,
                "HTTP_REQUEST_FAILED",
                "requestId=%s method=%s exception=%s".formatted(
                        requestId,
                        request.getMethod(),
                        exception.getClass().getName()
                ),
                userId
        );

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred."
        );

        if (requestId != null) {
            problem.setProperty("requestId", requestId);
        }

        return problem;
    }

    private void logHandledException(
            HttpServletRequest request,
            Exception exception,
            HttpStatus status
    ) {
        Object requestId = request.getAttribute(
                RequestLoggingFilter.REQUEST_ID_ATTRIBUTE
        );

        Long userId = (Long) request.getAttribute(
                RequestLogContextConfig.USER_ID_ATTRIBUTE
        );

        applicationLogService.log(
                status.is5xxServerError() ? ApplicationLogService.Severity.ERROR : ApplicationLogService.Severity.WARN,
                "HTTP_REQUEST_FAILED",
                "requestId=%s method=%s status=%d exception=%s".formatted(
                        requestId,
                        request.getMethod(),
                        status.value(),
                        exception.getClass().getSimpleName()
                ),
                userId
        );
    }
}
