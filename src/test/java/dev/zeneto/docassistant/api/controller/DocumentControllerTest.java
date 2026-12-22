package dev.zeneto.docassistant.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.domain.model.DocumentStatus;
import dev.zeneto.docassistant.domain.service.DocumentIngestionService;
import dev.zeneto.docassistant.domain.service.DocumentManagementService;

class DocumentControllerTest {

	private final DocumentIngestionService ingestionService = mock(DocumentIngestionService.class);
	private final DocumentManagementService managementService = mock(DocumentManagementService.class);
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(
				new DocumentController(ingestionService, managementService)).build();
	}

	@Test
	void uploadReturnsCreatedAndIndexedDocumentMetadata() throws Exception {
		UUID id = UUID.fromString("39ef32a5-27fc-4dcf-aeec-5fe44971cc3f");
		DocumentMetadata metadata = new DocumentMetadata("guia.md", "text/markdown", 42);
		ReflectionTestUtils.setField(metadata, "id", id);
		ReflectionTestUtils.setField(metadata, "createdAt", Instant.parse("2026-01-01T10:00:00Z"));
		ReflectionTestUtils.setField(metadata, "updatedAt", Instant.parse("2026-01-01T10:00:00Z"));
		metadata.setStatus(DocumentStatus.INDEXED);
		metadata.setChunkCount(2);
		when(ingestionService.ingest(any())).thenReturn(metadata);
		MockMultipartFile file = new MockMultipartFile("file", "guia.md", "text/markdown", "conteúdo".getBytes());

		mockMvc.perform(multipart("/api/v1/documents").file(file))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(id.toString()))
				.andExpect(jsonPath("$.documentName").value("guia.md"))
				.andExpect(jsonPath("$.status").value("INDEXED"))
				.andExpect(jsonPath("$.chunkCount").value(2));
	}
}
