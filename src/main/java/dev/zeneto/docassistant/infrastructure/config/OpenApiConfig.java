package dev.zeneto.docassistant.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {

	@Bean
	OpenAPI docAssistantOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Assistente de Documentação Técnica")
						.version("v1")
						.description("API para indexação de documentos técnicos e consulta com RAG."));
	}
}
