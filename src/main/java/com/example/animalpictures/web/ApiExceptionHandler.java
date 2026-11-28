package com.example.animalpictures.web;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.service.AllSourcesFailedException;
import com.example.animalpictures.service.PictureNotFoundException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

/** Turns errors into RFC 9457 problem details ({@code application/problem+json}). */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(PictureNotFoundException.class)
    ProblemDetail handleNotFound(PictureNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** The failure is in the external APIs, not in this service: 502 Bad Gateway. */
    @ExceptionHandler(AllSourcesFailedException.class)
    ProblemDetail handleAllSourcesFailed(AllSourcesFailedException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
        problem.setTitle("Picture sources unavailable");
        return problem;
    }

    /** Unknown animal in the path, e.g. /api/animals/unicorn/pictures. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        if (ex.getRequiredType() != AnimalType.class) {
            return super.handleTypeMismatch(ex, headers, status, request);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                "Unknown animal '" + ex.getValue() + "'. Supported values: cat, dog, bear");
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /** Invalid request parameter, e.g. count=10. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
                                                                            HttpHeaders headers,
                                                                            HttpStatusCode status,
                                                                            WebRequest request) {
        String detail = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> result.getMethodParameter().getParameterName() + ": " + error.getDefaultMessage()))
                .collect(Collectors.joining("; "));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }
}
