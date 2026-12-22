package dev.zeneto.docassistant;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import dev.zeneto.docassistant.api.dto.ChatSourceResponse;
import dev.zeneto.docassistant.api.dto.ConversationSummaryResponse;
import dev.zeneto.docassistant.domain.model.ChatMessageRole;
import dev.zeneto.docassistant.domain.service.ChatHistoryService;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class DocassistantApplicationTests {

	private final WebApplicationContext webApplicationContext;
	private final ChatHistoryService chatHistoryService;

	@Autowired
	DocassistantApplicationTests(
			WebApplicationContext webApplicationContext,
			ChatHistoryService chatHistoryService) {
		this.webApplicationContext = webApplicationContext;
		this.chatHistoryService = chatHistoryService;
	}

	@Test
	void contextLoads() {
	}

	@Test
	void servesWebInterfaceAndAssets() throws Exception {
		MockMvc mockMvc = webAppContextSetup(webApplicationContext).build();

		mockMvc.perform(get("/"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/app.js"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("/api/v1/chat")));

		mockMvc.perform(get("/styles.css"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("--accent")));

		mockMvc.perform(get("/favicon.svg"))
				.andExpect(status().isOk());
	}

	@Test
	@Transactional
	void persistsListsLoadsAndDeletesConversationWithSources() throws Exception {
		MockMvc mockMvc = webAppContextSetup(webApplicationContext).build();
		UUID documentId = UUID.randomUUID();
		ChatSourceResponse source = new ChatSourceResponse("manual.txt", 2);
		UUID conversationId = chatHistoryService.appendTurn(
				null,
				"Qual é a configuração?",
				"A configuração é 42.",
				List.of(source),
				documentId);
		chatHistoryService.appendTurn(
				conversationId,
				"E o detalhe?",
				"A continuação é 24.",
				List.of(),
				null);

		List<ConversationSummaryResponse> summaries = chatHistoryService.listConversations();
		assertTrue(summaries.stream().anyMatch(summary -> summary.id().equals(conversationId)));

		mockMvc.perform(get("/api/v1/conversations"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString(conversationId.toString())));

		mockMvc.perform(get("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(conversationId.toString()))
				.andExpect(jsonPath("$.title").value("Qual é a configuração?"))
				.andExpect(jsonPath("$.messages.length()").value(4))
				.andExpect(jsonPath("$.messages[0].role").value(ChatMessageRole.USER.name()))
				.andExpect(jsonPath("$.messages[0].documentId").value(documentId.toString()))
				.andExpect(jsonPath("$.messages[1].role").value(ChatMessageRole.ASSISTANT.name()))
				.andExpect(jsonPath("$.messages[1].sources[0].documentName").value("manual.txt"))
				.andExpect(jsonPath("$.messages[1].sources[0].pageNumber").value(2))
				.andExpect(jsonPath("$.messages[2].content").value("E o detalhe?"))
				.andExpect(jsonPath("$.messages[3].content").value("A continuação é 24."));

		mockMvc.perform(delete("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/conversations/{id}", conversationId))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

}
