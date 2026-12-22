package dev.zeneto.docassistant.domain.service;

import java.util.List;
import java.util.UUID;

import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.exception.DocumentNotFoundException;
import dev.zeneto.docassistant.infrastructure.repository.DocumentMetadataRepository;

@Service
public class DocumentManagementService {

	private final DocumentMetadataRepository documentMetadataRepository;
	private final VectorStore vectorStore;

	public DocumentManagementService(
			DocumentMetadataRepository documentMetadataRepository,
			VectorStore vectorStore) {
		this.documentMetadataRepository = documentMetadataRepository;
		this.vectorStore = vectorStore;
	}

	public List<DocumentMetadata> listDocuments() {
		return documentMetadataRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	public DocumentMetadata getDocument(UUID id) {
		return documentMetadataRepository.findById(id)
				.orElseThrow(() -> new DocumentNotFoundException("Documento não encontrado: " + id));
	}

	@Transactional
	public void deleteDocument(UUID id) {
		DocumentMetadata metadata = getDocument(id);
		var filter = new FilterExpressionBuilder()
				.eq("documentId", metadata.getId().toString())
				.build();
		vectorStore.delete(filter);
		documentMetadataRepository.delete(metadata);
	}
}
