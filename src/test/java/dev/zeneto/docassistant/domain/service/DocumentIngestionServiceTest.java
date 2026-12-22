package dev.zeneto.docassistant.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.unit.DataSize;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.domain.model.DocumentStatus;
import dev.zeneto.docassistant.exception.InvalidDocumentException;
import dev.zeneto.docassistant.infrastructure.repository.DocumentMetadataRepository;

@ExtendWith(MockitoExtension.class)
class DocumentIngestionServiceTest {

	private static final UUID DOCUMENT_ID = UUID.fromString("78dcc48e-1a97-4fc6-a635-7f155e99c2cb");

	@Mock
	private DocumentMetadataRepository documentMetadataRepository;

	@Mock
	private VectorStore vectorStore;

	private DocumentIngestionService service;

	@BeforeEach
	void setUp() {
		service = new DocumentIngestionService(documentMetadataRepository, vectorStore, DataSize.ofMegabytes(20));
	}

	private void stubMetadataSave() {
		when(documentMetadataRepository.save(any(DocumentMetadata.class))).thenAnswer(invocation -> {
			DocumentMetadata metadata = invocation.getArgument(0);
			ReflectionTestUtils.setField(metadata, "id", DOCUMENT_ID);
			return metadata;
		});
	}

	@Test
	void ingestsUtf8MarkdownAndAppliesRequiredMetadataToEveryChunk() {
		stubMetadataSave();
		String text = """
				# Guia técnico
				O dispositivo utiliza um microcontrolador para controlar a entrada digital e acionar a saída.
				%s
				""".formatted("Descrição detalhada do funcionamento e dos componentes. ".repeat(30));
		MockMultipartFile file = new MockMultipartFile(
				"file", "guia.md", "text/markdown", text.getBytes(StandardCharsets.UTF_8));

		DocumentMetadata result = service.ingest(file);

		assertEquals(DocumentStatus.INDEXED, result.getStatus());
		assertTrue(result.getChunkCount() > 0);

		ArgumentCaptor<List<Document>> chunksCaptor = ArgumentCaptor.forClass(List.class);
		verify(vectorStore).add(chunksCaptor.capture());
		List<Document> chunks = chunksCaptor.getValue();
		assertEquals(result.getChunkCount(), chunks.size());
		for (Document chunk : chunks) {
			assertEquals(DOCUMENT_ID.toString(), chunk.getMetadata().get("documentId"));
			assertEquals("guia.md", chunk.getMetadata().get("documentName"));
			assertEquals(1, chunk.getMetadata().get("pageNumber"));
		}
		verify(documentMetadataRepository, times(2)).save(result);
	}

	@Test
	void rejectsUnsupportedFileTypeBeforePersistingMetadata() {
		MockMultipartFile file = new MockMultipartFile(
				"file", "guia.docx", "application/octet-stream", "conteúdo".getBytes(StandardCharsets.UTF_8));

		assertThrows(InvalidDocumentException.class, () -> service.ingest(file));

		verifyNoInteractions(documentMetadataRepository, vectorStore);
	}

	@Test
	void marksDocumentAsFailedWhenVectorIndexingFails() {
		stubMetadataSave();
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"guia.txt",
				"text/plain",
				("Conteúdo técnico para indexação. ").repeat(30).getBytes(StandardCharsets.UTF_8));
		doThrow(new IllegalStateException("Embedding indisponível"))
				.when(vectorStore)
				.add(any());

		assertThrows(IllegalStateException.class, () -> service.ingest(file));

		ArgumentCaptor<DocumentMetadata> metadataCaptor = ArgumentCaptor.forClass(DocumentMetadata.class);
		verify(documentMetadataRepository, times(2)).save(metadataCaptor.capture());
		assertEquals(DocumentStatus.FAILED, metadataCaptor.getAllValues().get(1).getStatus());
	}
}
