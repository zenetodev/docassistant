package dev.zeneto.docassistant.api.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.zeneto.docassistant.api.dto.ChatRequest;
import dev.zeneto.docassistant.api.dto.ChatResponse;
import dev.zeneto.docassistant.domain.service.RagChatService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

	private final RagChatService ragChatService;

	public ChatController(RagChatService ragChatService) {
		this.ragChatService = ragChatService;
	}

	@PostMapping
	public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
		return ragChatService.chat(request);
	}
}
