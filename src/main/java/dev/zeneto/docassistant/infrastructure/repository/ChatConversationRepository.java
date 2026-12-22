package dev.zeneto.docassistant.infrastructure.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import dev.zeneto.docassistant.domain.model.ChatConversation;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, UUID> {

	List<ChatConversation> findAllByOrderByUpdatedAtDesc();
}
