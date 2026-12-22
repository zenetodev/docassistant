package dev.zeneto.docassistant.infrastructure.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import dev.zeneto.docassistant.domain.model.DocumentMetadata;

public interface DocumentMetadataRepository extends JpaRepository<DocumentMetadata, UUID> {
}
