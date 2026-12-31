package com.opsmind.common.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import dev.langchain4j.store.embedding.qdrant.QdrantEmbeddingStore;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 向量库装配：opsmind.vector.store = qdrant / memory
 */
@Slf4j
@Configuration
public class VectorStoreConfig {

    @Resource
    private OpsMindProperties properties;

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        OpsMindProperties.Vector vector = properties.getVector();
        if ("qdrant".equalsIgnoreCase(vector.getStore())) {
            log.info("向量库使用 Qdrant {}:{} collection={}",
                    vector.getQdrantHost(), vector.getQdrantPort(), vector.getCollection());
            return QdrantEmbeddingStore.builder()
                    .host(vector.getQdrantHost())
                    .port(vector.getQdrantPort())
                    .collectionName(vector.getCollection())
                    .build();
        }
        log.info("向量库使用内存实现（演示模式）");
        return new InMemoryEmbeddingStore<>();
    }
}
