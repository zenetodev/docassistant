package dev.zeneto.docassistant.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import dev.zeneto.docassistant.api.dto.ChatRequest;
import dev.zeneto.docassistant.api.dto.ChatResponse;

class RagChatServiceTest {

	private static final UUID DOCUMENT_ID = UUID.fromString("6d955eb3-4f3d-4c0a-b92d-e0c57ff2664a");

	private final VectorStore vectorStore = mock(VectorStore.class);
	private final ChatClient chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
	private RagChatService service;

	@BeforeEach
	void setUp() {
		service = new RagChatService(vectorStore, chatClient);
	}

	@Test
	void returnsFallbackWithoutCallingChatWhenNoChunksAreRetrieved() {
		when(vectorStore.similaritySearch(org.mockito.ArgumentMatchers.any(SearchRequest.class)))
				.thenReturn(List.of());

		ChatResponse response = service.chat(new ChatRequest("Pergunta sem contexto", null));

		assertTrue(response.answer().contains("não contém informação suficiente"));
		assertTrue(response.sources().isEmpty());
		verify(chatClient, never()).prompt();
	}

	@Test
	void filtersByDocumentAndDeduplicatesSourcesByNameAndPage() {
		Document firstChunk = sourceChunk("Trecho um");
		Document secondChunk = sourceChunk("Trecho dois");
		when(vectorStore.similaritySearch(org.mockito.ArgumentMatchers.any(SearchRequest.class)))
				.thenReturn(List.of(firstChunk, secondChunk));
		when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
				.thenReturn("Resposta baseada nos trechos.");

		ChatResponse response = service.chat(new ChatRequest("Qual é o conteúdo?", DOCUMENT_ID));

		assertEquals("Resposta baseada nos trechos.", response.answer());
		assertEquals(1, response.sources().size());
		assertEquals("manual.txt", response.sources().getFirst().documentName());
		assertEquals(1, response.sources().getFirst().pageNumber());

		org.mockito.ArgumentCaptor<SearchRequest> requestCaptor =
				org.mockito.ArgumentCaptor.forClass(SearchRequest.class);
		verify(vectorStore).similaritySearch(requestCaptor.capture());
		SearchRequest searchRequest = requestCaptor.getValue();
		assertEquals(5, searchRequest.getTopK());
		assertEquals(0.5, searchRequest.getSimilarityThreshold());
		assertTrue(searchRequest.hasFilterExpression());
	}

	private Document sourceChunk(String text) {
		return new Document(text, Map.of(
				"documentId", DOCUMENT_ID.toString(),
				"documentName", "manual.txt",
				"pageNumber", 1));
	}
}
