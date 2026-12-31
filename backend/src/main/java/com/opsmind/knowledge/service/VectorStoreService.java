package com.opsmind.knowledge.service;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 向量库操作封装：写入、检索、删除。
 * 向量对应子块，元数据里带上父块，便于命中后回填完整上下文。
 */
@Service
public class VectorStoreService {

    @Resource
    private EmbeddingStore<TextSegment> embeddingStore;

    /** 写入一条子块向量，返回向量库生成的主键 */
    public String add(float[] vector, String childText, Long docId, String title, String category,
                      Long chunkId, Long parentId, String parentText, String section) {
        Metadata metadata = new Metadata()
                .put("docId", String.valueOf(docId))
                .put("title", title == null ? "" : title)
                .put("category", category == null ? "" : category)
                .put("chunkId", chunkId == null ? "" : String.valueOf(chunkId))
                .put("parentId", parentId == null ? "" : String.valueOf(parentId))
                .put("parentText", parentText == null ? "" : parentText)
                .put("section", section == null ? "" : section);
        TextSegment segment = TextSegment.from(childText, metadata);
        return embeddingStore.add(Embedding.from(vector), segment);
    }

    public List<RetrievedSegment> search(float[] vector, int topK, double minScore) {
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(Embedding.from(vector))
                .maxResults(topK)
                .minScore(minScore)
                .build();
        List<EmbeddingMatch<TextSegment>> matches = embeddingStore.search(request).matches();
        return matches.stream()
                .map(this::toSegment)
                .toList();
    }

    public void remove(Collection<String> vectorIds) {
        if (vectorIds != null && !vectorIds.isEmpty()) {
            embeddingStore.removeAll(vectorIds);
        }
    }

    private RetrievedSegment toSegment(EmbeddingMatch<TextSegment> match) {
        Metadata metadata = match.embedded().metadata();
        String parentText = metadata.getString("parentText");
        String text = parentText == null || parentText.isBlank() ? match.embedded().text() : parentText;
        return new RetrievedSegment(
                text,
                metadata.getString("title"),
                parseLong(metadata.getString("docId")),
                metadata.getString("category"),
                match.score(),
                parseLong(metadata.getString("parentId")),
                metadata.getString("section"),
                "向量");
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Long.valueOf(value);
    }

    /** 检索结果。text 为父块正文，便于生成时拿到完整上下文 */
    public record RetrievedSegment(String text, String title, Long docId, String category, double score,
                                   Long parentId, String section, String channel) {
        public RetrievedSegment(String text, String title, Long docId, String category, double score) {
            this(text, title, docId, category, score, null, null, null);
        }
    }
}
