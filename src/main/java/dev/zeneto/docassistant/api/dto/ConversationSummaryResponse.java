package dev.zeneto.docassistant.api.dto;

import java.time.Instant;
import java.util.UUID;

import dev.zeneto.docassistant.domain.model.ChatConversation;

public record ConversationSummaryResponse(
		UUID id,
		String title,
		Instant createdAt,
		Instant updatedAt) {

	public static ConversationSummaryResponse from(ChatConversation conversation) {
		return new ConversationSummaryResponse(
				conversation.getId(),
				conversation.getTitle(),
				conversation.getCreatedAt(),
				conversation.getUpdatedAt());
	}
}
