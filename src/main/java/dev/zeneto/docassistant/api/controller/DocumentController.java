package dev.zeneto.docassistant.api.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dev.zeneto.docassistant.api.dto.DocumentResponse;
import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.domain.service.DocumentIngestionService;
import dev.zeneto.docassistant.domain.service.DocumentManagementService;

@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

	private final DocumentIngestionService documentIngestionService;
	private final DocumentManagementService documentManagementService;

	public DocumentController(
			DocumentIngestionService documentIngestionService,
			DocumentManagementService documentManagementService) {
		this.documentIngestionService = documentIngestionService;
		this.documentManagementService = documentManagementService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<DocumentResponse> upload(@RequestPart("file") MultipartFile file) {
		DocumentResponse response = DocumentResponse.from(documentIngestionService.ingest(file));
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping
	public List<DocumentResponse> list() {
		return documentManagementService.listDocuments().stream()
				.map(DocumentResponse::from)
				.toList();
	}

	@GetMapping("/{id}")
	public DocumentResponse get(@PathVariable UUID id) {
		DocumentMetadata metadata = documentManagementService.getDocument(id);
		return DocumentResponse.from(metadata);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable UUID id) {
		documentManagementService.deleteDocument(id);
		return ResponseEntity.noContent().build();
	}
}
