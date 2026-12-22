package dev.zeneto.docassistant.api.dto;

import java.time.Instant;
import java.util.UUID;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.domain.model.DocumentStatus;

public record DocumentUploadResponse(
		UUID id,
		String documentName,
		String contentType,
		long fileSize,
		DocumentStatus status,
		int chunkCount,
		Instant createdAt,
		Instant updatedAt) {

	public static DocumentUploadResponse from(DocumentMetadata metadata) {
		return new DocumentUploadResponse(
				metadata.getId(),
				metadata.getDocumentName(),
				metadata.getContentType(),
				metadata.getFileSize(),
				metadata.getStatus(),
				metadata.getChunkCount(),
				metadata.getCreatedAt(),
				metadata.getUpdatedAt());
	}
}
