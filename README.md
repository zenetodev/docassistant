# Assistente de Documentação Técnica com RAG

API REST para indexar documentações técnicas em PDF, Markdown e TXT e responder perguntas usando o conteúdo recuperado desses documentos. O projeto usa Spring Boot, Spring AI, Ollama e PostgreSQL com PGVector.

As respostas são orientadas pelo contexto recuperado: quando os documentos não sustentam uma resposta, a API informa que não encontrou informação suficiente. Cada resposta inclui as fontes recuperadas, com nome do arquivo e página/origem.

## Tecnologias

- Java 21
- Spring Boot 4.2.1 e Spring AI 2.1.1
- Ollama: `llama3.2:3b` para chat e `nomic-embed-text` para embeddings
- PostgreSQL 16 com extensão PGVector
- Flyway para migrations
- Springdoc OpenAPI / Swagger UI

## Fluxos

### Ingestão

```mermaid
flowchart LR
    A[Upload PDF, MD ou TXT] --> B[Validar tipo, tamanho e conteúdo]
    B --> C[Extrair texto e páginas]
    C --> D[Dividir em chunks]
    D --> E[Gerar embeddings com Ollama]
    E --> F[Salvar chunks no PGVector]
    B --> G[Salvar metadados do documento]
    F --> H[Atualizar status e quantidade de chunks]
```

### Consulta RAG

```mermaid
flowchart LR
    A[Pergunta e documentId opcional] --> B[Gerar embedding da pergunta]
    B --> C[Buscar chunks similares no PGVector]
    C --> D[Montar prompt com contexto recuperado]
    D --> E[Gerar resposta com Ollama]
    C --> F[Deduplicar fontes por documento e página]
    E --> G[Resposta e fontes citadas]
    F --> G
```

## Pré-requisitos

- Java 21
- Docker Desktop com Docker Compose
- Ollama instalado e em execução localmente
- Modelos Ollama baixados:

```powershell
ollama pull llama3.2:3b
ollama pull nomic-embed-text
ollama list
```

O Ollama serve sua API local em `http://localhost:11434`. Ele precisa estar em execução para a aplicação gerar embeddings e respostas.

## Executar localmente

Na raiz do repositório, inicie o PostgreSQL/PGVector:

```powershell
docker compose up -d postgres
docker compose ps
```

Inicie a aplicação:

```powershell
.\mvnw.cmd spring-boot:run
```

O Flyway cria as tabelas e a extensão `vector` na primeira inicialização. A API fica disponível em `http://localhost:8080`.

Interface web: <http://localhost:8080/>

Swagger UI: <http://localhost:8080/swagger-ui.html>

OpenAPI JSON: <http://localhost:8080/v3/api-docs>

Na interface, envie PDF, Markdown ou TXT, acompanhe os documentos indexados e faça perguntas com fontes citadas. A aplicação usa a mesma origem da API; não é necessário iniciar outro servidor frontend.

O Compose inicia somente o PostgreSQL; o Ollama e a aplicação são executados no host.

### Configuração por ambiente

Os valores abaixo têm padrões para desenvolvimento local e podem ser sobrescritos por variáveis de ambiente:

| Variável | Padrão |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/docassistant` |
| `DB_NAME` | `docassistant` |
| `DB_PORT` | `5432` |
| `DB_USERNAME` | `docassistant` |
| `DB_PASSWORD` | `docassistant` |
| `OLLAMA_BASE_URL` | `http://localhost:11434` |
| `OLLAMA_CHAT_MODEL` | `llama3.2:3b` |
| `OLLAMA_CHAT_TEMPERATURE` | `0` |
| `OLLAMA_EMBEDDING_MODEL` | `nomic-embed-text` |
| `UPLOAD_MAX_FILE_SIZE` | `20MB` |
| `UPLOAD_MAX_REQUEST_SIZE` | `25MB` |

O modelo `nomic-embed-text` gera vetores de 768 dimensões, compatíveis com a coluna PGVector criada pela migration.

## Endpoints

| Método | Endpoint | Descrição |
| --- | --- | --- |
| `POST` | `/api/v1/documents` | Envia e indexa um arquivo PDF, MD ou TXT |
| `GET` | `/api/v1/documents` | Lista os documentos e seus status |
| `GET` | `/api/v1/documents/{id}` | Consulta os metadados de um documento |
| `DELETE` | `/api/v1/documents/{id}` | Remove metadados e chunks vetoriais do documento |
| `POST` | `/api/v1/chat` | Faz uma pergunta sobre os documentos indexados e registra o turno numa conversa |
| `GET` | `/api/v1/conversations` | Lista conversas salvas |
| `GET` | `/api/v1/conversations/{id}` | Retorna mensagens e fontes de uma conversa |
| `DELETE` | `/api/v1/conversations/{id}` | Apaga uma conversa e suas mensagens |

Os uploads guardam metadados e chunks extraídos com seus embeddings; o arquivo binário original não é armazenado nem disponibilizado para download.

## Exemplos

### Enviar um documento

PowerShell:

```powershell
curl.exe -X POST `
  -F "file=@C:\caminho\para\manual.md" `
  http://localhost:8080/api/v1/documents
```

O endpoint retorna `201 Created`, status do documento, quantidade de chunks e o ID para consultas posteriores. Guarde o valor de `id`.

### Listar documentos

```powershell
curl.exe http://localhost:8080/api/v1/documents
```

### Buscar um documento

```powershell
curl.exe http://localhost:8080/api/v1/documents/ID_DO_DOCUMENTO
```

### Perguntar sobre a documentação

Use um `documentId` para restringir a busca a um documento. O campo é opcional; se omitido, a busca considera todos os documentos indexados.

```powershell
curl.exe -X POST `
  -H "Content-Type: application/json" `
  -d '{ "question": "Quais componentes são descritos no projeto?", "documentId": "ID_DO_DOCUMENTO" }' `
  http://localhost:8080/api/v1/chat
```

A resposta contém `answer`, uma lista `sources` com `documentName` e `pageNumber`, e o `conversationId` da conversa. Para Markdown e TXT, a origem é representada como página 1.
O primeiro envio cria uma conversa e retorna `conversationId`. Envie esse ID nas próximas mensagens para manter os turnos na mesma conversa; se não for informado, uma nova conversa será criada. As conversas ficam no PostgreSQL local.

### Excluir um documento

```powershell
curl.exe -X DELETE http://localhost:8080/api/v1/documents/ID_DO_DOCUMENTO
```

Sucesso retorna `204 No Content`.

## Testes

Com o PostgreSQL/PGVector ativo, execute:

```powershell
.\mvnw.cmd test
```

O workflow de CI executa a mesma suíte usando um serviço PostgreSQL com PGVector.

## Evoluções futuras

- Suporte a outros formatos de documentação e extração de metadados mais ricos.
- Paginação e filtros para a listagem de documentos.
- Observabilidade, métricas e monitoramento operacional.
- Configuração de provedores de modelos alternativos, mantendo compatibilidade de dimensão dos embeddings.
- Estratégia de autenticação e autorização se o serviço deixar de ser apenas um MVP local.
