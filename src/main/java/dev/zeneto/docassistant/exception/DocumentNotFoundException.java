package dev.zeneto.docassistant.exception;

public class DocumentNotFoundException extends RuntimeException {

	public DocumentNotFoundException(String message) {
		super(message);
	}
}
