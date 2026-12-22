package dev.zeneto.docassistant.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import dev.zeneto.docassistant.api.dto.ChatRequest;
import dev.zeneto.docassistant.api.dto.ChatResponse;
import dev.zeneto.docassistant.api.dto.ChatSourceResponse;
import dev.zeneto.docassistant.domain.service.RagChatService;
import dev.zeneto.docassistant.exception.GlobalExceptionHandler;

class ChatControllerTest {

	private MockMvc mockMvc;
	private RagChatService ragChatService;

	@BeforeEach
	void setUp() {
		ragChatService = mock(RagChatService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new ChatController(ragChatService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void blankQuestionReturnsStandardValidationError() throws Exception {
		mockMvc.perform(post("/api/v1/chat")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\":\"   \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Um ou mais campos são inválidos."))
				.andExpect(jsonPath("$.details.question").exists());
	}

	@Test
	void chatReturnsConversationIdAndSources() throws Exception {
		UUID conversationId = UUID.fromString("f2c08407-5fe7-4ee2-84d0-92687a55d4c3");
		UUID documentId = UUID.fromString("6d955eb3-4f3d-4c0a-b92d-e0c57ff2664a");
		when(ragChatService.chat(any(ChatRequest.class))).thenReturn(new ChatResponse(
				"Resposta baseada no documento.",
				List.of(new ChatSourceResponse("manual.txt", 1)),
				conversationId));

		mockMvc.perform(post("/api/v1/chat")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"question":"Qual é a informação?","documentId":"%s","conversationId":"%s"}
								""".formatted(documentId, conversationId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.answer").value("Resposta baseada no documento."))
				.andExpect(jsonPath("$.conversationId").value(conversationId.toString()))
				.andExpect(jsonPath("$.sources[0].documentName").value("manual.txt"))
				.andExpect(jsonPath("$.sources[0].pageNumber").value(1));

		verify(ragChatService).chat(new ChatRequest("Qual é a informação?", documentId, conversationId));
	}
}
