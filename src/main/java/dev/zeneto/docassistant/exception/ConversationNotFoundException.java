package dev.zeneto.docassistant.exception;

import java.util.UUID;

public class ConversationNotFoundException extends RuntimeException {

	public ConversationNotFoundException(UUID id) {
		super("A conversa " + id + " não foi encontrada.");
	}
}
