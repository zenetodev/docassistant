package dev.zeneto.docassistant.domain.service;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;
import dev.zeneto.docassistant.domain.model.DocumentStatus;
import dev.zeneto.docassistant.exception.InvalidDocumentException;
import dev.zeneto.docassistant.infrastructure.repository.DocumentMetadataRepository;

@Service
public class DocumentIngestionService {

	private static final Logger logger = LoggerFactory.getLogger(DocumentIngestionService.class);
	private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "md", "txt");
	private static final Set<String> GENERIC_CONTENT_TYPES = Set.of("", "application/octet-stream");
	private static final Set<String> TEXT_CONTENT_TYPES = Set.of(
			"", "text/plain", "text/markdown", "text/x-markdown", "application/octet-stream");
	private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

	private final DocumentMetadataRepository documentMetadataRepository;
	private final VectorStore vectorStore;
	private final DataSize maxFileSize;
	private final TokenTextSplitter textSplitter = TokenTextSplitter.builder().build();

	public DocumentIngestionService(
			DocumentMetadataRepository documentMetadataRepository,
			VectorStore vectorStore,
			@Value("${spring.servlet.multipart.max-file-size}") DataSize maxFileSize) {
		this.documentMetadataRepository = documentMetadataRepository;
		this.vectorStore = vectorStore;
		this.maxFileSize = maxFileSize;
	}

	public DocumentMetadata ingest(MultipartFile file) {
		String documentName = getSafeFileName(file.getOriginalFilename());
		String extension = getExtension(documentName);
		validateUpload(file, documentName, extension);

		String contentType = contentTypeFor(extension);
		DocumentMetadata metadata = documentMetadataRepository.save(
				new DocumentMetadata(documentName, contentType, file.getSize()));

		try {
			byte[] content = file.getBytes();
			List<Document> sourceDocuments = readDocuments(content, documentName, extension);
			List<Document> chunks = textSplitter.split(sourceDocuments);
			if (chunks.isEmpty()) {
				throw new InvalidDocumentException("O arquivo não contém texto para indexação.");
			}

			List<Document> normalizedChunks = normalizeChunkMetadata(chunks, metadata);
			vectorStore.add(normalizedChunks);

			metadata.setChunkCount(normalizedChunks.size());
			metadata.setStatus(DocumentStatus.INDEXED);
			return documentMetadataRepository.save(metadata);
		}
		catch (IOException exception) {
			InvalidDocumentException failure =
					new InvalidDocumentException("Não foi possível ler o arquivo enviado.");
			markAsFailed(metadata, failure);
			throw failure;
		}
		catch (RuntimeException exception) {
			markAsFailed(metadata, exception);
			throw exception;
		}
	}

	private void validateUpload(MultipartFile file, String documentName, String extension) {
		if (file.isEmpty()) {
			throw new InvalidDocumentException("O arquivo enviado está vazio.");
		}
		if (file.getSize() > maxFileSize.toBytes()) {
			throw new InvalidDocumentException("O arquivo excede o limite máximo permitido.");
		}
		if (documentName.isBlank() || documentName.length() > 255) {
			throw new InvalidDocumentException("O nome do arquivo deve ter entre 1 e 255 caracteres.");
		}
		if (!ALLOWED_EXTENSIONS.contains(extension)) {
			throw new InvalidDocumentException("Tipo de arquivo não permitido. Envie PDF, Markdown ou TXT.");
		}

		String declaredContentType = file.getContentType() == null
				? ""
				: file.getContentType().split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
		if (extension.equals("pdf")) {
			if (!GENERIC_CONTENT_TYPES.contains(declaredContentType)
					&& !declaredContentType.equals("application/pdf")) {
				throw new InvalidDocumentException("O tipo de conteúdo não corresponde a um arquivo PDF.");
			}
		}
		else if (!TEXT_CONTENT_TYPES.contains(declaredContentType)) {
			throw new InvalidDocumentException("O tipo de conteúdo não corresponde a um arquivo de texto.");
		}
	}

	private List<Document> readDocuments(byte[] content, String documentName, String extension) {
		if (extension.equals("pdf")) {
			if (!hasPdfSignature(content)) {
				throw new InvalidDocumentException("O conteúdo enviado não é um PDF válido.");
			}
			try {
				ByteArrayResource resource = new ByteArrayResource(content) {
					@Override
					public String getFilename() {
						return documentName;
					}
				};
				return new PagePdfDocumentReader(resource).get();
			}
			catch (RuntimeException exception) {
				throw new InvalidDocumentException("Não foi possível ler o conteúdo do PDF.");
			}
		}

		String text = decodeUtf8(content);
		if (text.isBlank()) {
			throw new InvalidDocumentException("O arquivo não contém texto para indexação.");
		}
		return List.of(new Document(text, Map.of(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER, 1)));
	}

	private String decodeUtf8(byte[] content) {
		try {
			return StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(content))
					.toString();
		}
		catch (CharacterCodingException exception) {
			throw new InvalidDocumentException("O arquivo de texto deve estar codificado em UTF-8.");
		}
	}

	private List<Document> normalizeChunkMetadata(List<Document> chunks, DocumentMetadata metadata) {
		List<Document> normalizedChunks = new ArrayList<>(chunks.size());
		for (Document chunk : chunks) {
			Map<String, Object> chunkMetadata = new HashMap<>(chunk.getMetadata());
			Object pageNumber = chunkMetadata.get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
			chunkMetadata.put("documentId", metadata.getId().toString());
			chunkMetadata.put("documentName", metadata.getDocumentName());
			chunkMetadata.put("pageNumber", parsePageNumber(pageNumber));
			normalizedChunks.add(new Document(chunk.getId(), chunk.getText(), chunkMetadata));
		}
		return normalizedChunks;
	}

	private int parsePageNumber(Object pageNumber) {
		if (pageNumber instanceof Number number) {
			int value = number.intValue();
			if (value > 0) {
				return value;
			}
		}
		if (pageNumber instanceof String value) {
			try {
				int parsed = Integer.parseInt(value);
				if (parsed > 0) {
					return parsed;
				}
			}
			catch (NumberFormatException exception) {
				throw new IllegalStateException("Número de página inválido nos metadados do documento.", exception);
			}
		}
		throw new IllegalStateException("Número de página ausente ou inválido nos metadados do documento.");
	}

	private void markAsFailed(DocumentMetadata metadata, RuntimeException originalFailure) {
		metadata.setStatus(DocumentStatus.FAILED);
		try {
			documentMetadataRepository.save(metadata);
		}
		catch (DataAccessException persistenceFailure) {
			originalFailure.addSuppressed(persistenceFailure);
			logger.error("Não foi possível persistir o status FAILED do documento {}", metadata.getId(),
					persistenceFailure);
		}
	}

	private boolean hasPdfSignature(byte[] content) {
		int searchLimit = Math.min(content.length, 1024);
		for (int offset = 0; offset <= searchLimit - PDF_SIGNATURE.length; offset++) {
			boolean matches = true;
			for (int index = 0; index < PDF_SIGNATURE.length; index++) {
				if (content[offset + index] != PDF_SIGNATURE[index]) {
					matches = false;
					break;
				}
			}
			if (matches) {
				return true;
			}
		}
		return false;
	}

	private String getSafeFileName(String originalFilename) {
		if (originalFilename == null) {
			return "";
		}
		String normalized = originalFilename.replace('\\', '/');
		return normalized.substring(normalized.lastIndexOf('/') + 1);
	}

	private String getExtension(String documentName) {
		int dotIndex = documentName.lastIndexOf('.');
		if (dotIndex < 0 || dotIndex == documentName.length() - 1) {
			return "";
		}
		return documentName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
	}

	private String contentTypeFor(String extension) {
		return switch (extension) {
			case "pdf" -> "application/pdf";
			case "md" -> "text/markdown";
			case "txt" -> "text/plain";
			default -> throw new IllegalStateException("Extensão não validada: " + extension);
		};
	}
}
