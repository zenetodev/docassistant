CREATE TABLE chat_conversation (
    id UUID PRIMARY KEY,
    title VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX chat_conversation_updated_at_idx
    ON chat_conversation (updated_at DESC);

CREATE TABLE chat_message (
    id UUID PRIMARY KEY,
    conversation_id UUID NOT NULL REFERENCES chat_conversation (id) ON DELETE CASCADE,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content TEXT NOT NULL,
    document_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX chat_message_conversation_created_at_idx
    ON chat_message (conversation_id, created_at, id);

CREATE TABLE chat_message_source (
    message_id UUID NOT NULL REFERENCES chat_message (id) ON DELETE CASCADE,
    source_order INTEGER NOT NULL,
    document_name VARCHAR(255) NOT NULL,
    page_number INTEGER NOT NULL CHECK (page_number > 0),
    PRIMARY KEY (message_id, source_order)
);
