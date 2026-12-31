package com.unbora.api.common.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        log.warn("[ApiException] Status {}: {}", ex.getStatus(), ex.getMessage());
        Map<String, Object> body = new HashMap<>();
        body.put("statusCode", ex.getStatus().value());
        body.put("message", ex.getMessage());
        body.put("error", ex.getStatus().getReasonPhrase());
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        Map<String, Object> body = new HashMap<>();
        body.put("statusCode", HttpStatus.BAD_REQUEST.value());
        body.put("message", message.isBlank() ? "Dados inválidos" : message);
        body.put("error", "Bad Request");
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler({CompletionException.class, ExecutionException.class})
    public ResponseEntity<Map<String, Object>> handleAsyncException(Exception ex) {
        Throwable root = ex;
        while ((root instanceof CompletionException || root instanceof ExecutionException) && root.getCause() != null) {
            root = root.getCause();
        }
        if (root instanceof ApiException apiEx) {
            return handleApiException(apiEx);
        }
        if (root instanceof MethodArgumentNotValidException valEx) {
            return handleValidationException(valEx);
        }
        if (root instanceof Exception rootEx) {
            return handleGenericException(rootEx);
        }
        return handleGenericException(ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        Throwable root = ex;
        while ((root instanceof CompletionException || root instanceof ExecutionException) && root.getCause() != null) {
            root = root.getCause();
        }
        if (root instanceof ApiException apiEx) {
            return handleApiException(apiEx);
        }
        if (root instanceof MethodArgumentNotValidException valEx) {
            return handleValidationException(valEx);
        }

        // regra do Spring Security: quem responde 401 ou 403 e ele
        if (root instanceof AccessDeniedException denied) throw denied;
        if (root instanceof AuthenticationException unauthenticated) throw unauthenticated;

        // pedido errado de quem chamou (rota, metodo, parametro ou corpo) nao e falha do servidor
        if (root instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
            return clientError(HttpStatus.valueOf(known.getStatusCode().value()));
        }
        if (root instanceof HttpMessageNotReadableException || root instanceof TypeMismatchException) {
            return clientError(HttpStatus.BAD_REQUEST);
        }

        // o detalhe fica so no log: a mensagem interna pode citar servidor, consulta ou arquivo
        log.error("[GlobalExceptionHandler] Erro inesperado capturado: {}", root.getMessage(), root);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno do servidor ao processar a requisição");
    }

    private static ResponseEntity<Map<String, Object>> clientError(HttpStatus status) {
        return respond(status, switch (status) {
            case NOT_FOUND -> "Endereço não encontrado";
            case METHOD_NOT_ALLOWED -> "Método não permitido neste endereço";
            default -> "Requisição inválida";
        });
    }

    private static ResponseEntity<Map<String, Object>> respond(HttpStatus status, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("statusCode", status.value());
        body.put("message", message);
        body.put("error", status.getReasonPhrase());
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).body(body);
    }
}

