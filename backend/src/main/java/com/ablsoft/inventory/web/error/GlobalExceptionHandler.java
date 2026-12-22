package com.ablsoft.inventory.web.error;

import com.ablsoft.inventory.exception.ApplicationException;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Objects;

/**
 * Uniform error handling: every exception leaving a controller is translated to an
 * {@link ApiErrorResponse}. Business exceptions carry their own {@link ErrorCode}, so this
 * class only needs to know about framework exceptions.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ApiErrorResponseFactory factory;

    public GlobalExceptionHandler(ApiErrorResponseFactory factory) {
        this.factory = factory;
    }

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ApiErrorResponse> handleApplication(ApplicationException ex, HttpServletRequest request) {
        log.warn("{} on {}: {} ({} detail(s))", ex.getErrorCode(), request.getRequestURI(), ex.getMessage(),
                ex.getDetails().size());
        return factory.build(ex.getErrorCode(), ex.getMessage(), ex.getDetails(), request);
    }

    @ExceptionHandler(BindException.class) // includes MethodArgumentNotValidException
    public ResponseEntity<ApiErrorResponse> handleBind(BindException ex, HttpServletRequest request) {
        List<ErrorDetail> details = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toDetail)
                .toList();
        return factory.build(ErrorCode.VALIDATION_FAILED, null, details, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodValidation(HandlerMethodValidationException ex,
                                                                   HttpServletRequest request) {
        List<ErrorDetail> details = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> ErrorDetail.forField(
                                result.getMethodParameter().getParameterName(),
                                Objects.toString(result.getArgument(), null),
                                "INVALID_VALUE",
                                error.getDefaultMessage())))
                .toList();
        return factory.build(ErrorCode.VALIDATION_FAILED, null, details, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(ConstraintViolationException ex,
                                                                      HttpServletRequest request) {
        List<ErrorDetail> details = ex.getConstraintViolations().stream()
                .map(v -> ErrorDetail.forField(v.getPropertyPath().toString(),
                        Objects.toString(v.getInvalidValue(), null), "INVALID_VALUE", v.getMessage()))
                .toList();
        return factory.build(ErrorCode.VALIDATION_FAILED, null, details, request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                               HttpServletRequest request) {
        ErrorDetail detail = ErrorDetail.forField(ex.getName(), Objects.toString(ex.getValue(), null),
                "TYPE_MISMATCH", "Value has an invalid type or format.");
        return factory.build(ErrorCode.VALIDATION_FAILED, null, List.of(detail), request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParam(MissingServletRequestParameterException ex,
                                                               HttpServletRequest request) {
        ErrorDetail detail = ErrorDetail.forField(ex.getParameterName(), null, "REQUIRED", "Parameter is required.");
        return factory.build(ErrorCode.VALIDATION_FAILED, null, List.of(detail), request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingPart(MissingServletRequestPartException ex,
                                                              HttpServletRequest request) {
        return factory.build(ErrorCode.FILE_REQUIRED,
                "Request part '%s' is required.".formatted(ex.getRequestPartName()), List.of(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUpload(MaxUploadSizeExceededException ex,
                                                            HttpServletRequest request) {
        return factory.build(ErrorCode.FILE_TOO_LARGE, request);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiErrorResponse> handleMultipart(MultipartException ex, HttpServletRequest request) {
        return factory.build(ErrorCode.FILE_REQUIRED, "A multipart/form-data request with a file is required.",
                List.of(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        return factory.build(ErrorCode.BAD_REQUEST, "Malformed request body.", List.of(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException ex,
                                                            HttpServletRequest request) {
        return factory.build(ErrorCode.UNSUPPORTED_MEDIA_TYPE, request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex,
                                                         HttpServletRequest request) {
        return factory.build(ErrorCode.METHOD_NOT_ALLOWED, request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException ex,
                                                             HttpServletRequest request) {
        return factory.build(ErrorCode.RESOURCE_NOT_FOUND, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex,
                                                                HttpServletRequest request) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return factory.build(ErrorCode.DATA_INTEGRITY_VIOLATION, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return factory.build(ErrorCode.INTERNAL_ERROR, request);
    }

    private static ErrorDetail toDetail(FieldError error) {
        return ErrorDetail.forField(error.getField(), Objects.toString(error.getRejectedValue(), null),
                error.getCode() == null ? "INVALID_VALUE" : error.getCode().toUpperCase(), error.getDefaultMessage());
    }
}
