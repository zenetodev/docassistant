package dev.zeneto.docassistant.api.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.zeneto.docassistant.api.dto.ConversationResponse;
import dev.zeneto.docassistant.api.dto.ConversationSummaryResponse;
import dev.zeneto.docassistant.domain.service.ChatHistoryService;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

	private final ChatHistoryService chatHistoryService;

	public ConversationController(ChatHistoryService chatHistoryService) {
		this.chatHistoryService = chatHistoryService;
	}

	@GetMapping
	public List<ConversationSummaryResponse> list() {
		return chatHistoryService.listConversations();
	}

	@GetMapping("/{id}")
	public ConversationResponse get(@PathVariable UUID id) {
		return chatHistoryService.getConversation(id);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		chatHistoryService.deleteConversation(id);
		return ResponseEntity.noContent().build();
	}
}
