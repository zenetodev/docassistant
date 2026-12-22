package dev.zeneto.docassistant.api.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
		@NotBlank(message = "A pergunta é obrigatória.")
		@Size(max = 2000, message = "A pergunta deve ter no máximo 2000 caracteres.")
		String question,
		UUID documentId,
		UUID conversationId) {

	public ChatRequest(String question, UUID documentId) {
		this(question, documentId, null);
	}
}
