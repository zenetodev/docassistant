package dev.zeneto.docassistant.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import dev.zeneto.docassistant.domain.model.ChatConversation;

public record ConversationResponse(
		UUID id,
		String title,
		Instant createdAt,
		Instant updatedAt,
		List<ChatMessageResponse> messages) {

	public ConversationResponse {
		messages = List.copyOf(messages);
	}

	public static ConversationResponse from(ChatConversation conversation) {
		return new ConversationResponse(
				conversation.getId(),
				conversation.getTitle(),
				conversation.getCreatedAt(),
				conversation.getUpdatedAt(),
				conversation.getMessages().stream()
						.map(ChatMessageResponse::from)
						.toList());
	}
}
