package dev.zeneto.docassistant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class DocassistantApplicationTests {

	private final WebApplicationContext webApplicationContext;

	@Autowired
	DocassistantApplicationTests(WebApplicationContext webApplicationContext) {
		this.webApplicationContext = webApplicationContext;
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

}
