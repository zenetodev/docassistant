package dev.zeneto.docassistant;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@Transactional
class ChatHistoryFlowIntegrationTest {

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper = new ObjectMapper();

	@MockitoBean
	private VectorStore vectorStore;

	@MockitoBean
	private ChatClient chatClient;

	@Autowired
	ChatHistoryFlowIntegrationTest(WebApplicationContext webApplicationContext) {
		this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
	}

	@Test
	void uploadsDocumentAnswersContinuesPersistsAndDeletesConversationOverHttp() throws Exception {
		MockMultipartFile upload = new MockMultipartFile(
				"file",
				"manual-teste.txt",
				"text/plain",
				("A configuração de teste é 42. ").repeat(20).getBytes(StandardCharsets.UTF_8));
		MvcResult uploadResponse = mockMvc.perform(multipart("/api/v1/documents").file(upload))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.documentName").value("manual-teste.txt"))
				.andExpect(jsonPath("$.status").value("INDEXED"))
				.andReturn();
		String uploadedDocument = uploadResponse.getResponse().getContentAsString();
		UUID documentId = UUID.fromString(objectMapper.readTree(uploadedDocument).get("id").asText());
		assertTrue(objectMapper.readTree(uploadedDocument).get("chunkCount").asInt() > 0);
		verify(vectorStore).add(any());

		mockMvc.perform(get("/api/v1/documents/{id}", documentId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INDEXED"));

		Document sourceChunk = new Document(
				"A configuração de teste é 42.",
				Map.of("documentId", documentId.toString(), "documentName", "manual-teste.txt", "pageNumber", 1));
		when(vectorStore.similaritySearch(any(SearchRequest.class)))
				.thenReturn(List.of(sourceChunk))
				.thenReturn(List.of());
		stubChatAnswer("A configuração de teste é 42.");

		MvcResult firstResponse = mockMvc.perform(post("/api/v1/chat")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"question":"Qual é a configuração?","documentId":"%s"}
								""".formatted(documentId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.answer").value("A configuração de teste é 42."))
				.andExpect(jsonPath("$.sources[0].documentName").value("manual-teste.txt"))
				.andExpect(jsonPath("$.sources[0].pageNumber").value(1))
				.andReturn();
		UUID conversationId = UUID.fromString(objectMapper.readTree(
				firstResponse.getResponse().getContentAsString()).get("conversationId").asText());

		mockMvc.perform(post("/api/v1/chat")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"question":"E a continuação?","documentId":"%s","conversationId":"%s"}
								""".formatted(documentId, conversationId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conversationId").value(conversationId.toString()))
				.andExpect(jsonPath("$.sources").isEmpty());

		mockMvc.perform(get("/api/v1/conversations"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(conversationId.toString())));

		mockMvc.perform(get("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Qual é a configuração?"))
				.andExpect(jsonPath("$.messages.length()").value(4))
				.andExpect(jsonPath("$.messages[0].content").value("Qual é a configuração?"))
				.andExpect(jsonPath("$.messages[0].documentId").value(documentId.toString()))
				.andExpect(jsonPath("$.messages[1].sources[0].documentName").value("manual-teste.txt"))
				.andExpect(jsonPath("$.messages[2].content").value("E a continuação?"))
				.andExpect(jsonPath("$.messages[3].content").value(
						"A documentação fornecida não contém informação suficiente para responder à pergunta."));

		mockMvc.perform(delete("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isNotFound());

		mockMvc.perform(delete("/api/v1/documents/{id}", documentId))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/documents/{id}", documentId))
				.andExpect(status().isNotFound());
	}

	private void stubChatAnswer(String answer) {
		ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
		ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
		when(chatClient.prompt()).thenReturn(request);
		when(request.system(anyString())).thenReturn(request);
		when(request.user(anyString())).thenReturn(request);
		when(request.call()).thenReturn(response);
		when(response.content()).thenReturn(answer);
	}
}
