package dev.zeneto.docassistant.domain.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.zeneto.docassistant.api.dto.ChatSourceResponse;
import dev.zeneto.docassistant.api.dto.ConversationResponse;
import dev.zeneto.docassistant.api.dto.ConversationSummaryResponse;
import dev.zeneto.docassistant.domain.model.ChatConversation;
import dev.zeneto.docassistant.exception.ConversationNotFoundException;
import dev.zeneto.docassistant.infrastructure.repository.ChatConversationRepository;

@Service
public class ChatHistoryService {

	private final ChatConversationRepository conversationRepository;

	public ChatHistoryService(ChatConversationRepository conversationRepository) {
		this.conversationRepository = conversationRepository;
	}

	@Transactional
	public UUID appendTurn(
			UUID conversationId,
			String question,
			String answer,
			List<ChatSourceResponse> sources,
			UUID documentId) {
		ChatConversation conversation = conversationId == null
				? new ChatConversation(question)
				: conversationRepository.findById(conversationId)
						.orElseThrow(() -> new ConversationNotFoundException(conversationId));
		conversation.appendTurn(question, answer, documentId, sources);
		return conversationRepository.save(conversation).getId();
	}

	@Transactional(readOnly = true)
	public List<ConversationSummaryResponse> listConversations() {
		return conversationRepository.findAllByOrderByUpdatedAtDesc().stream()
				.map(ConversationSummaryResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public ConversationResponse getConversation(UUID id) {
		ChatConversation conversation = conversationRepository.findById(id)
				.orElseThrow(() -> new ConversationNotFoundException(id));
		return ConversationResponse.from(conversation);
	}

	@Transactional
	public void deleteConversation(UUID id) {
		ChatConversation conversation = conversationRepository.findById(id)
				.orElseThrow(() -> new ConversationNotFoundException(id));
		conversationRepository.delete(conversation);
	}
}
