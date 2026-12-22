package dev.zeneto.docassistant.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.zeneto.docassistant.api.dto.ChatSourceResponse;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_message")
public class ChatMessage {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "conversation_id", nullable = false)
	private ChatConversation conversation;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private ChatMessageRole role;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(name = "document_id")
	private UUID documentId;

	@ElementCollection
	@CollectionTable(name = "chat_message_source", joinColumns = @JoinColumn(name = "message_id"))
	@OrderColumn(name = "source_order")
	private List<ChatMessageSource> sources = new ArrayList<>();

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected ChatMessage() {
	}

	public ChatMessage(
			ChatMessageRole role,
			String content,
			UUID documentId,
			List<ChatSourceResponse> sources) {
		this.role = role;
		this.content = content;
		this.documentId = documentId;
		this.sources = new ArrayList<>();
		for (ChatSourceResponse source : sources) {
			this.sources.add(new ChatMessageSource(source.documentName(), source.pageNumber()));
		}
	}

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	void setConversation(ChatConversation conversation) {
		this.conversation = conversation;
	}

	public UUID getId() {
		return id;
	}

	public ChatMessageRole getRole() {
		return role;
	}

	public String getContent() {
		return content;
	}

	public UUID getDocumentId() {
		return documentId;
	}

	public List<ChatMessageSource> getSources() {
		return List.copyOf(sources);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
