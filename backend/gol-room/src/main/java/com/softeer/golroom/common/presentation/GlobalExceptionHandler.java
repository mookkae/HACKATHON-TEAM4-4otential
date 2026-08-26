package com.softeer.golroom.common.presentation;

import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.common.exception.CommonErrorCode;
import com.softeer.golroom.common.exception.ErrorCode;
import com.softeer.golroom.common.presentation.dto.response.ValidationErrorResponse;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

// 모든 실패 응답을 ProblemDetail(RFC 9457)로 통일한다.
// @NullMarked는 재정의하는 스프링 메서드의 널 계약을 맞추기 위한 것이다.
@NullMarked
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String CODE = "code";
    private static final String ERRORS = "errors";

    @ExceptionHandler(BusinessException.class)
    public @Nullable ResponseEntity<Object> handleBusinessException(
            BusinessException exception, WebRequest request) {

        ErrorCode errorCode = exception.errorCode();
        log.warn("비즈니스 예외: {} - {} [{}]",
                errorCode.code(), exception.getMessage(), request.getDescription(false));

        ProblemDetail body = createProblemDetail(
                exception, errorCode.status(), exception.getMessage(), null, null, request);
        body.setProperty(CODE, errorCode.code());

        return handleExceptionInternal(exception, body, new HttpHeaders(), errorCode.status(), request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        List<ValidationErrorResponse> errors = exception.getBindingResult().getAllErrors()
                .stream()
                .map(GlobalExceptionHandler::toValidationError)
                .toList();

        return handleExceptionInternal(
                exception, invalidRequest(exception, errors, request), headers, status, request);
    }

    // 역직렬화 단계에서 막혀 필드별 사유를 알 수 없으므로 errors는 비운다
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        return handleExceptionInternal(
                exception, invalidRequest(exception, List.of(), request), headers, status, request);
    }

    // MethodArgumentNotValidException과 별개 경로라 둘 다 재정의해야 한다
    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        List<ValidationErrorResponse> errors = exception.getParameterValidationResults().stream()
                .flatMap(GlobalExceptionHandler::toValidationErrors)
                .toList();

        return handleExceptionInternal(
                exception, invalidRequest(exception, errors, request), headers, status, request);
    }

    // 쿼리 파라미터를 enum 이나 시각으로 바꾸지 못하면 여기로 온다.
    // 재정의하지 않으면 이 저장소의 다른 모든 실패와 달리 code 없는 응답이 나간다
    @Override
    protected @Nullable ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        String field = exception instanceof MethodArgumentTypeMismatchException mismatch
                ? mismatch.getName()
                : Objects.requireNonNullElse(exception.getPropertyName(), "unknown");
        List<ValidationErrorResponse> errors =
                List.of(new ValidationErrorResponse(field, "값을 해석할 수 없습니다."));

        return handleExceptionInternal(
                exception, invalidRequest(exception, errors, request), headers, status, request);
    }

    // 여기까지 온 것은 잠금이 없는 쓰기 경로라는 뜻이다. 어느 제약이었는지 알아야 그 경로를 찾는다
    @ExceptionHandler(DataIntegrityViolationException.class)
    public @Nullable ResponseEntity<Object> handleDataIntegrityViolation(
            DataIntegrityViolationException exception, WebRequest request) {

        return conflict(CommonErrorCode.DATA_CONFLICT, exception, request);
    }

    // CannotAcquireLockException 도 이 형의 하위라 함께 잡힌다
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public @Nullable ResponseEntity<Object> handleConcurrencyFailure(
            PessimisticLockingFailureException exception, WebRequest request) {

        return conflict(CommonErrorCode.CONCURRENT_REQUEST, exception, request);
    }

    private @Nullable ResponseEntity<Object> conflict(
            ErrorCode errorCode, Exception exception, WebRequest request) {

        log.warn("동시 요청 충돌: {} [{}]",
                errorCode.code(), request.getDescription(false), exception);

        ProblemDetail body = createProblemDetail(
                exception, errorCode.status(), errorCode.message(), null, null, request);
        body.setProperty(CODE, errorCode.code());

        return handleExceptionInternal(exception, body, new HttpHeaders(), errorCode.status(), request);
    }

    @ExceptionHandler(Exception.class)
    public @Nullable ResponseEntity<Object> handleUnexpectedException(
            Exception exception, WebRequest request) {

        log.error("처리되지 않은 예외 [{}]", request.getDescription(false), exception);

        ErrorCode errorCode = CommonErrorCode.INTERNAL_ERROR;
        ProblemDetail body = createProblemDetail(
                exception, errorCode.status(), errorCode.message(), null, null, request);
        body.setProperty(CODE, errorCode.code());

        return handleExceptionInternal(exception, body, new HttpHeaders(), errorCode.status(), request);
    }

    private ProblemDetail invalidRequest(
            Exception exception, List<ValidationErrorResponse> errors, WebRequest request) {

        log.warn("요청 검증 실패: {} [{}]", errors, request.getDescription(false));

        ErrorCode errorCode = CommonErrorCode.INVALID_REQUEST;
        ProblemDetail body = createProblemDetail(
                exception, errorCode.status(), errorCode.message(), null, null, request);
        body.setProperty(CODE, errorCode.code());
        body.setProperty(ERRORS, errors);
        return body;
    }

    // @Valid 객체 파라미터만 필드명을 알 수 있고, 단순 파라미터는 파라미터명뿐이다
    private static Stream<ValidationErrorResponse> toValidationErrors(
            ParameterValidationResult result) {

        if (result instanceof ParameterErrors parameterErrors) {
            return parameterErrors.getAllErrors().stream()
                    .map(GlobalExceptionHandler::toValidationError);
        }
        String field = Objects.requireNonNullElse(
                result.getMethodParameter().getParameterName(), "unknown");
        return result.getResolvableErrors().stream()
                .map(error -> new ValidationErrorResponse(field, error.getDefaultMessage()));
    }

    // 클래스 레벨 검증은 FieldError가 아니라 ObjectError로 온다
    private static ValidationErrorResponse toValidationError(ObjectError error) {
        String field = error instanceof FieldError fieldError
                ? fieldError.getField()
                : error.getObjectName();
        return new ValidationErrorResponse(field, error.getDefaultMessage());
    }
}
