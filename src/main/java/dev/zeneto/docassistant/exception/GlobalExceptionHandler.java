package dev.zeneto.docassistant.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import dev.zeneto.docassistant.api.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(DocumentNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleDocumentNotFound(
			DocumentNotFoundException exception, HttpServletRequest request) {
		return errorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request);
	}

	@ExceptionHandler(ConversationNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleConversationNotFound(
			ConversationNotFoundException exception, HttpServletRequest request) {
		return errorResponse(HttpStatus.NOT_FOUND, exception.getMessage(), request);
	}

	@ExceptionHandler(InvalidDocumentException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidDocument(
			InvalidDocumentException exception, HttpServletRequest request) {
		return errorResponse(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiErrorResponse> handleMaxUploadSizeExceeded(HttpServletRequest request) {
		return errorResponse(
				HttpStatus.PAYLOAD_TOO_LARGE,
				"O arquivo excede o limite máximo permitido.",
				request);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleValidation(
			MethodArgumentNotValidException exception, HttpServletRequest request) {
		Map<String, String> details = new LinkedHashMap<>();
		for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
			String message = fieldError.getDefaultMessage() == null
					? "Valor inválido."
					: fieldError.getDefaultMessage();
			details.putIfAbsent(fieldError.getField(), message);
		}
		return errorResponse(HttpStatus.BAD_REQUEST, "Um ou mais campos são inválidos.", request, details);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
			ConstraintViolationException exception, HttpServletRequest request) {
		Map<String, String> details = new LinkedHashMap<>();
		exception.getConstraintViolations().forEach(violation ->
				details.put(violation.getPropertyPath().toString(), violation.getMessage()));
		return errorResponse(HttpStatus.BAD_REQUEST, "Um ou mais campos são inválidos.", request, details);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiErrorResponse> handleUnreadableRequest(HttpServletRequest request) {
		return errorResponse(HttpStatus.BAD_REQUEST, "O corpo da requisição é inválido.", request);
	}

	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(HttpServletRequest request) {
		return errorResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "O tipo de conteúdo da requisição não é suportado.", request);
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpServletRequest request) {
		return errorResponse(HttpStatus.METHOD_NOT_ALLOWED, "O método HTTP não é suportado para este recurso.", request);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiErrorResponse> handleArgumentTypeMismatch(
			MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
		return errorResponse(
				HttpStatus.BAD_REQUEST,
				"Valor inválido para o parâmetro " + exception.getName() + ".",
				request);
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ApiErrorResponse> handleResponseStatus(
			ResponseStatusException exception, HttpServletRequest request) {
		HttpStatusCode status = exception.getStatusCode();
		HttpStatus knownStatus = HttpStatus.resolve(status.value());
		String error = knownStatus == null ? "HTTP " + status.value() : knownStatus.getReasonPhrase();
		String message = exception.getReason() == null ? error : exception.getReason();
		ApiErrorResponse body = new ApiErrorResponse(
				Instant.now(),
				status.value(),
				error,
				message,
				request.getRequestURI(),
				Map.of());
		return ResponseEntity.status(status).body(body);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpected(
			Exception exception, HttpServletRequest request) {
		logger.error("Erro não tratado ao processar {} {}", request.getMethod(), request.getRequestURI(), exception);
		return errorResponse(
				HttpStatus.INTERNAL_SERVER_ERROR,
				"Ocorreu um erro interno ao processar a requisição.",
				request);
	}

	private ResponseEntity<ApiErrorResponse> errorResponse(
			HttpStatus status, String message, HttpServletRequest request) {
		return errorResponse(status, message, request, Map.of());
	}

	private ResponseEntity<ApiErrorResponse> errorResponse(
			HttpStatus status, String message, HttpServletRequest request, Map<String, String> details) {
		ApiErrorResponse body = new ApiErrorResponse(
				Instant.now(),
				status.value(),
				status.getReasonPhrase(),
				message,
				request.getRequestURI(),
				details);
		return ResponseEntity.status(status).body(body);
	}
}
