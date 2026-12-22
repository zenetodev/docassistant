package dev.zeneto.docassistant.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ChatMessageSource {

	@Column(name = "document_name", nullable = false, length = 255)
	private String documentName;

	@Column(name = "page_number", nullable = false)
	private int pageNumber;

	protected ChatMessageSource() {
	}

	public ChatMessageSource(String documentName, int pageNumber) {
		this.documentName = documentName;
		this.pageNumber = pageNumber;
	}

	public String getDocumentName() {
		return documentName;
	}

	public int getPageNumber() {
		return pageNumber;
	}
}
