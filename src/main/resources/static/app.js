const documentsEndpoint = "/api/v1/documents";
const chatEndpoint = "/api/v1/chat";
const conversationsEndpoint = "/api/v1/conversations";

const uploadForm = document.querySelector("#upload-form");
const documentFile = document.querySelector("#document-file");
const filePicker = document.querySelector(".file-picker");
const filePickerTitle = document.querySelector("#file-picker-title");
const uploadButton = document.querySelector("#upload-button");
const uploadNotice = document.querySelector("#upload-notice");
const documentList = document.querySelector("#document-list");
const documentCount = document.querySelector("#document-count");
const documentFilter = document.querySelector("#document-filter");
const conversationList = document.querySelector("#conversation-list");
const newConversationButton = document.querySelector("#new-conversation");
const historyNotice = document.querySelector("#history-notice");
const refreshButton = document.querySelector("#refresh-documents");
const questionForm = document.querySelector("#question-form");
const questionInput = document.querySelector("#question");
const sendButton = document.querySelector("#send-button");
const conversation = document.querySelector("#conversation");
const chatTitle = document.querySelector("#chat-title");
const welcomeMessageTemplate = document.querySelector("#welcome-message-template");
const defaultFilePickerTitle = "Clique ou solte um arquivo aqui";
let dragDepth = 0;
let activeConversationId = null;
let isLoadingConversation = false;
let isChatRequestPending = false;

const statusLabels = {
	PROCESSING: "Processando",
	INDEXED: "Indexado",
	FAILED: "Falhou"
};

async function requestJson(url, options) {
	const response = await fetch(url, options);
	const body = await response.json().catch(() => null);

	if (!response.ok) {
		throw new Error(body?.message || `Não foi possível concluir a solicitação (${response.status}).`);
	}

	return body;
}

function showUploadNotice(message, tone = "") {
	uploadNotice.textContent = message;
	uploadNotice.dataset.tone = tone;
}

function formatFileSize(bytes) {
	if (bytes < 1024) {
		return `${bytes} B`;
	}
	if (bytes < 1024 * 1024) {
		return `${(bytes / 1024).toFixed(0)} KB`;
	}
	return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function fileExtension(name) {
	const extension = name.split(".").pop();
	return extension && extension !== name ? extension.slice(0, 4) : "doc";
}

function createListMessage(message, tone = "") {
	const item = document.createElement("li");
	item.className = "list-message";
	item.textContent = message;
	if (tone) {
		item.dataset.tone = tone;
	}
	return item;
}

function renderDocument(documentInfo) {
	const item = document.createElement("li");
	item.className = "document-item";

	const icon = document.createElement("span");
	icon.className = "document-icon";
	icon.setAttribute("aria-hidden", "true");
	icon.textContent = fileExtension(documentInfo.documentName);

	const info = document.createElement("div");
	info.className = "document-info";

	const name = document.createElement("div");
	name.className = "document-name";
	name.title = documentInfo.documentName;
	name.textContent = documentInfo.documentName;

	const meta = document.createElement("div");
	meta.className = "document-meta";
	meta.textContent = `${formatFileSize(documentInfo.fileSize)} · ${documentInfo.chunkCount} chunks`;
	info.append(name, meta);

	const state = document.createElement("span");
	state.className = "document-state";
	state.dataset.status = documentInfo.status;
	state.title = statusLabels[documentInfo.status] || documentInfo.status;

	const stateDot = document.createElement("span");
	stateDot.className = "state-dot";
	stateDot.setAttribute("aria-hidden", "true");
	state.append(stateDot, document.createTextNode(statusLabels[documentInfo.status] || documentInfo.status));

	item.append(icon, info, state);

	const deleteButton = document.createElement("button");
	deleteButton.className = "delete-document";
	deleteButton.type = "button";
	deleteButton.textContent = "Remover";
	deleteButton.setAttribute("aria-label", `Remover ${documentInfo.documentName}`);
	deleteButton.addEventListener("click", () => deleteDocument(documentInfo, deleteButton));
	item.append(deleteButton);

	return item;
}

function renderDocumentFilter(documents, preferredId) {
	const previousId = preferredId || documentFilter.value;
	documentFilter.replaceChildren(new Option("Todos os documentos indexados", ""));

	const indexedDocuments = documents.filter((item) => item.status === "INDEXED");
	for (const item of indexedDocuments) {
		documentFilter.add(new Option(item.documentName, item.id));
	}

	documentFilter.value = indexedDocuments.some((item) => item.id === previousId) ? previousId : "";
	documentFilter.disabled = indexedDocuments.length === 0;
}

async function loadDocuments(preferredId) {
	documentList.replaceChildren(createListMessage("Carregando documentos..."));
	refreshButton.disabled = true;

	try {
		const documents = await requestJson(documentsEndpoint);
		documentCount.textContent = String(documents.length);
		documentList.replaceChildren();

		if (documents.length === 0) {
			documentList.append(createListMessage("Sua biblioteca está vazia. Envie um documento para começar."));
		} else {
			for (const documentInfo of documents) {
				documentList.append(renderDocument(documentInfo));
			}
		}

		renderDocumentFilter(documents, preferredId);
	} catch (error) {
		documentCount.textContent = "!";
		documentList.replaceChildren(createListMessage(error.message, "error"));
		renderDocumentFilter([], "");
	} finally {
		refreshButton.disabled = false;
	}
}

function formatConversationDate(value) {
	const date = new Date(value);
	if (Number.isNaN(date.getTime())) {
		return "";
	}
	return new Intl.DateTimeFormat("pt-BR", {
		day: "2-digit",
		month: "short",
		hour: "2-digit",
		minute: "2-digit"
	}).format(date);
}

function renderConversationSummary(summary) {
	const item = document.createElement("li");
	item.className = "conversation-item";
	if (summary.id === activeConversationId) {
		item.classList.add("is-active");
	}

	const selectButton = document.createElement("button");
	selectButton.className = "conversation-select";
	selectButton.type = "button";
	selectButton.setAttribute("aria-current", summary.id === activeConversationId ? "true" : "false");

	const title = document.createElement("span");
	title.className = "conversation-title";
	title.textContent = summary.title || "Nova conversa";

	const date = document.createElement("span");
	date.className = "conversation-date";
	date.textContent = formatConversationDate(summary.updatedAt);
	selectButton.append(title, date);
	selectButton.addEventListener("click", () => openConversation(summary.id));

	const deleteButton = document.createElement("button");
	deleteButton.className = "conversation-delete";
	deleteButton.type = "button";
	deleteButton.textContent = "×";
	deleteButton.setAttribute("aria-label", `Apagar conversa: ${summary.title}`);
	deleteButton.title = "Apagar conversa";
	deleteButton.addEventListener("click", () => deleteConversation(summary, deleteButton));

	item.append(selectButton, deleteButton);
	return item;
}

function showHistoryNotice(message = "") {
	historyNotice.textContent = message;
	historyNotice.hidden = !message;
}

async function loadConversations() {
	conversationList.replaceChildren(createListMessage("Carregando conversas..."));

	try {
		const conversations = await requestJson(conversationsEndpoint);
		conversationList.replaceChildren();
		showHistoryNotice();

		if (conversations.length === 0) {
			conversationList.append(createListMessage("Suas conversas salvas aparecerão aqui."));
			return;
		}

		for (const summary of conversations) {
			conversationList.append(renderConversationSummary(summary));
		}
	} catch (error) {
		conversationList.replaceChildren(createListMessage(error.message, "error"));
	}
}

function showWelcomeMessage() {
	conversation.replaceChildren(welcomeMessageTemplate.content.cloneNode(true));
}

function resetConversation() {
	activeConversationId = null;
	chatTitle.textContent = "Assistente";
	documentFilter.value = "";
	questionInput.value = "";
	showWelcomeMessage();
}

async function startNewConversation() {
	if (isLoadingConversation || isChatRequestPending) {
		return;
	}
	resetConversation();
	await loadConversations();
	questionInput.focus();
}

async function openConversation(id) {
	if (id === activeConversationId || isLoadingConversation || isChatRequestPending) {
		return;
	}

	isLoadingConversation = true;
	newConversationButton.disabled = true;
	questionInput.disabled = true;
	sendButton.disabled = true;

	try {
		const savedConversation = await requestJson(`${conversationsEndpoint}/${id}`);
		activeConversationId = savedConversation.id;
		chatTitle.textContent = savedConversation.title || "Assistente";
		conversation.replaceChildren();

		let lastDocumentId = null;
		for (const message of savedConversation.messages) {
			const role = message.role === "USER" ? "user" : "assistant";
			conversation.append(createMessage(role, message.content, message.sources));
			if (role === "user") {
				lastDocumentId = message.documentId;
			}
		}

		if (savedConversation.messages.length === 0) {
			showWelcomeMessage();
		}
		documentFilter.value = lastDocumentId || "";
		conversation.scrollTop = conversation.scrollHeight;
		showHistoryNotice();
		await loadConversations();
	} catch (error) {
		showHistoryNotice(error.message);
	} finally {
		isLoadingConversation = false;
		newConversationButton.disabled = false;
		questionInput.disabled = false;
		sendButton.disabled = false;
		questionInput.focus();
	}
}

async function deleteConversation(summary, button) {
	if (isLoadingConversation || isChatRequestPending) {
		return;
	}
	if (!window.confirm(`Apagar a conversa "${summary.title}" e todas as mensagens?`)) {
		return;
	}

	button.disabled = true;
	try {
		await requestJson(`${conversationsEndpoint}/${summary.id}`, { method: "DELETE" });
		if (summary.id === activeConversationId) {
			resetConversation();
		}
		showHistoryNotice();
		await loadConversations();
	} catch (error) {
		button.disabled = false;
		showHistoryNotice(error.message);
	}
}

async function deleteDocument(documentInfo, button) {
	if (!window.confirm(`Remover "${documentInfo.documentName}" e seus chunks indexados?`)) {
		return;
	}

	button.disabled = true;
	try {
		const response = await fetch(`${documentsEndpoint}/${documentInfo.id}`, { method: "DELETE" });
		if (!response.ok) {
			const body = await response.json().catch(() => null);
			throw new Error(body?.message || `Não foi possível remover o documento (${response.status}).`);
		}
		await loadDocuments();
		showUploadNotice("Documento removido da biblioteca.", "success");
	} catch (error) {
		button.disabled = false;
		showUploadNotice(error.message, "error");
	}
}

function appendInlineMarkdown(element, text) {
	const emphasisPattern = /\*\*(.+?)\*\*|__(.+?)__/g;
	let match;
	let lastIndex = 0;

	while ((match = emphasisPattern.exec(text)) !== null) {
		element.append(document.createTextNode(text.slice(lastIndex, match.index)));

		const emphasis = document.createElement("strong");
		emphasis.textContent = match[1] || match[2];
		element.append(emphasis);
		lastIndex = emphasisPattern.lastIndex;
	}

	element.append(document.createTextNode(text.slice(lastIndex)));
}

documentFile.addEventListener("change", () => {
	filePickerTitle.textContent = documentFile.files[0]?.name || defaultFilePickerTitle;
	showUploadNotice();
});

function containsFiles(event) {
	return Array.from(event.dataTransfer?.types || []).includes("Files");
}

function clearDragState() {
	dragDepth = 0;
	filePicker.classList.remove("is-dragging");
}

filePicker.addEventListener("dragenter", (event) => {
	if (!containsFiles(event)) {
		return;
	}
	event.preventDefault();
	dragDepth += 1;
	filePicker.classList.add("is-dragging");
});

filePicker.addEventListener("dragover", (event) => {
	if (!containsFiles(event)) {
		return;
	}
	event.preventDefault();
	event.dataTransfer.dropEffect = "copy";
});

filePicker.addEventListener("dragleave", (event) => {
	if (!containsFiles(event)) {
		return;
	}
	event.preventDefault();
	dragDepth = Math.max(0, dragDepth - 1);
	if (dragDepth === 0) {
		filePicker.classList.remove("is-dragging");
	}
});

filePicker.addEventListener("drop", (event) => {
	if (!containsFiles(event)) {
		return;
	}
	event.preventDefault();
	clearDragState();

	const files = Array.from(event.dataTransfer.files);
	if (files.length !== 1) {
		documentFile.value = "";
		filePickerTitle.textContent = defaultFilePickerTitle;
		showUploadNotice("Solte apenas um arquivo por vez.", "error");
		return;
	}

	const file = files[0];
	const extension = file.name.split(".").pop().toLowerCase();
	if (!["pdf", "md", "txt"].includes(extension)) {
		documentFile.value = "";
		filePickerTitle.textContent = defaultFilePickerTitle;
		showUploadNotice("Formato não suportado. Envie PDF, Markdown ou TXT.", "error");
		return;
	}

	const transfer = new DataTransfer();
	transfer.items.add(file);
	documentFile.files = transfer.files;
	documentFile.dispatchEvent(new Event("change", { bubbles: true }));
});

uploadForm.addEventListener("submit", async (event) => {
	event.preventDefault();
	const file = documentFile.files[0];
	if (!file) {
		showUploadNotice("Selecione um arquivo PDF, Markdown ou TXT.", "error");
		return;
	}

	const formData = new FormData();
	formData.append("file", file);
	uploadButton.disabled = true;
	uploadButton.textContent = "Indexando documento...";
	showUploadNotice("O arquivo está sendo processado e indexado.");

	try {
		const uploadedDocument = await requestJson(documentsEndpoint, {
			method: "POST",
			body: formData
		});
		uploadForm.reset();
		filePickerTitle.textContent = defaultFilePickerTitle;
		await loadDocuments(uploadedDocument.id);
		showUploadNotice(`"${uploadedDocument.documentName}" foi adicionado à biblioteca.`, "success");
	} catch (error) {
		showUploadNotice(error.message, "error");
	} finally {
		uploadButton.disabled = false;
		uploadButton.textContent = "Adicionar documento";
	}
});

function createMessage(role, text, sources = null) {
	const message = document.createElement("article");
	message.className = `message message-${role}`;

	const label = document.createElement("p");
	label.className = "message-label";
	label.textContent = role === "user" ? "VOCÊ" : "DOCASSISTANT";

	const body = document.createElement("p");
	body.className = "message-body";
	if (role === "assistant") {
		appendInlineMarkdown(body, text);
	} else {
		body.textContent = text;
	}
	message.append(label, body);

	if (role === "assistant" && Array.isArray(sources) && sources.length > 0) {
		const sourceList = document.createElement("div");
		sourceList.className = "message-sources";
		for (const source of sources) {
			const chip = document.createElement("span");
			chip.className = "source-chip";
			chip.textContent = `${source.documentName} · pág. ${source.pageNumber}`;
			sourceList.append(chip);
		}
		message.append(sourceList);
	} else if (role === "assistant" && Array.isArray(sources) && sources.length === 0) {
		const noSources = document.createElement("p");
		noSources.className = "message-label";
		noSources.textContent = "Nenhuma fonte foi retornada para esta resposta.";
		message.append(noSources);
	}

	return message;
}

function addMessage(role, text, sources = []) {
	conversation.querySelector(".welcome-message")?.remove();
	const message = createMessage(role, text, sources);
	conversation.append(message);
	conversation.scrollTop = conversation.scrollHeight;
	return message;
}

questionInput.addEventListener("keydown", (event) => {
	if (event.key === "Enter" && !event.shiftKey) {
		event.preventDefault();
		questionForm.requestSubmit();
	}
});

questionForm.addEventListener("submit", async (event) => {
	event.preventDefault();
	if (isLoadingConversation || isChatRequestPending) {
		return;
	}
	const question = questionInput.value.trim();
	if (!question) {
		questionInput.focus();
		return;
	}

	const isNewConversation = activeConversationId === null;
	isChatRequestPending = true;
	addMessage("user", question);
	questionInput.value = "";
	questionInput.disabled = true;
	sendButton.disabled = true;
	newConversationButton.disabled = true;
	const pendingMessage = addMessage("assistant", "Consultando os documentos...");

	try {
		const documentId = documentFilter.value || null;
		const answer = await requestJson(chatEndpoint, {
			method: "POST",
			headers: { "Content-Type": "application/json" },
			body: JSON.stringify({ question, documentId, conversationId: activeConversationId })
		});
		pendingMessage.replaceWith(createMessage("assistant", answer.answer, answer.sources));
		conversation.scrollTop = conversation.scrollHeight;
		if (answer.conversationId) {
			activeConversationId = answer.conversationId;
			if (isNewConversation) {
				chatTitle.textContent = question;
			}
			await loadConversations();
		}
	} catch (error) {
		pendingMessage.replaceWith(createMessage("assistant", `Não foi possível obter uma resposta: ${error.message}`));
		conversation.scrollTop = conversation.scrollHeight;
	} finally {
		isChatRequestPending = false;
		questionInput.disabled = false;
		sendButton.disabled = false;
		newConversationButton.disabled = false;
		questionInput.focus();
	}
});

refreshButton.addEventListener("click", () => loadDocuments());
newConversationButton.addEventListener("click", () => startNewConversation());

showWelcomeMessage();
loadDocuments();
loadConversations();
