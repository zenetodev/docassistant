package dev.zeneto.docassistant.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import dev.zeneto.docassistant.domain.model.ChatMessage;
import dev.zeneto.docassistant.domain.model.ChatMessageRole;

public record ChatMessageResponse(
		UUID id,
		ChatMessageRole role,
		String content,
		UUID documentId,
		List<ChatSourceResponse> sources,
		Instant createdAt) {

	public ChatMessageResponse {
		sources = List.copyOf(sources);
	}

	public static ChatMessageResponse from(ChatMessage message) {
		List<ChatSourceResponse> sources = message.getSources().stream()
				.map(source -> new ChatSourceResponse(source.getDocumentName(), source.getPageNumber()))
				.toList();
		return new ChatMessageResponse(
				message.getId(),
				message.getRole(),
				message.getContent(),
				message.getDocumentId(),
				sources,
				message.getCreatedAt());
	}
}
