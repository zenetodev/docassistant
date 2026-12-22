package dev.zeneto.docassistant.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dev.zeneto.docassistant.api.dto.DocumentUploadResponse;
import dev.zeneto.docassistant.domain.service.DocumentIngestionService;

@RestController
@RequestMapping("/api/v1/documents")
public class DocumentController {

	private final DocumentIngestionService documentIngestionService;

	public DocumentController(DocumentIngestionService documentIngestionService) {
		this.documentIngestionService = documentIngestionService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<DocumentUploadResponse> upload(@RequestPart("file") MultipartFile file) {
		DocumentUploadResponse response = DocumentUploadResponse.from(documentIngestionService.ingest(file));
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}
}
