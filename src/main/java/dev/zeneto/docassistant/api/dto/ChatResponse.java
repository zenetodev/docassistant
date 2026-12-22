package dev.zeneto.docassistant.api.dto;

import java.util.List;

public record ChatResponse(String answer, List<ChatSourceResponse> sources) {

	public ChatResponse {
		sources = List.copyOf(sources);
	}
}
