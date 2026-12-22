package dev.zeneto.docassistant.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.zeneto.docassistant.api.dto.ChatSourceResponse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_conversation")
public class ChatConversation {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, length = 2000)
	private String title;

	@OneToMany(mappedBy = "conversation", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("createdAt ASC, id ASC")
	private List<ChatMessage> messages = new ArrayList<>();

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected ChatConversation() {
	}

	public ChatConversation(String title) {
		this.title = title;
	}

	public void appendTurn(
			String question,
			String answer,
			UUID documentId,
			List<ChatSourceResponse> sources) {
		addMessage(new ChatMessage(ChatMessageRole.USER, question, documentId, List.of()));
		addMessage(new ChatMessage(ChatMessageRole.ASSISTANT, answer, null, sources));
		touch();
	}

	private void addMessage(ChatMessage message) {
		message.setConversation(this);
		messages.add(message);
	}

	private void touch() {
		updatedAt = Instant.now();
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public List<ChatMessage> getMessages() {
		return List.copyOf(messages);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
