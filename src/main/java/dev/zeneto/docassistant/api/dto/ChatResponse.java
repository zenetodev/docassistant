package dev.zeneto.docassistant.api.dto;

import java.util.List;
import java.util.UUID;

public record ChatResponse(String answer, List<ChatSourceResponse> sources, UUID conversationId) {

	public ChatResponse {
		sources = List.copyOf(sources);
	}

	public ChatResponse(String answer, List<ChatSourceResponse> sources) {
		this(answer, sources, null);
	}
}
