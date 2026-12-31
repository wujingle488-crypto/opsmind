package com.opsmind.knowledge.service;

import com.opsmind.common.config.OpsMindProperties;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 向量化服务
 * 1) 正式环境：调用 Embedding 模型（BGE-M3 / 通义 text-embedding-v3 等 OpenAI 兼容接口）
 * 2) 演示环境：使用本地哈希向量，保证无网络、无密钥时整条 RAG 链路依然可跑通
 */
@Slf4j
@Service
public class EmbeddingService {

    @Resource
    private OpsMindProperties properties;

    private EmbeddingModel remoteModel;

    private int dimension;

    @PostConstruct
    public void init() {
        dimension = properties.getAi().getEmbeddingDimension() == null ? 1024 : properties.getAi().getEmbeddingDimension();
        OpsMindProperties.Ai ai = properties.getAi();
        if ("openai".equalsIgnoreCase(ai.getEmbeddingProvider())
                && StringUtils.hasText(ai.getEmbeddingApiKey())
                && StringUtils.hasText(ai.getEmbeddingBaseUrl())) {
            remoteModel = OpenAiEmbeddingModel.builder()
                    .baseUrl(ai.getEmbeddingBaseUrl())
                    .apiKey(ai.getEmbeddingApiKey())
                    .modelName(ai.getEmbeddingModel())
                    .build();
            log.info("向量化使用远程模型：{}", ai.getEmbeddingModel());
        } else {
            log.info("向量化使用本地哈希模型，维度 {}", dimension);
        }
    }

    public String modelName() {
        return remoteModel == null ? "local-hash-" + dimension : properties.getAi().getEmbeddingModel();
    }

    public float[] embed(String text) {
        if (remoteModel != null) {
            return remoteModel.embed(text == null ? "" : text).content().vector();
        }
        return localHashEmbedding(text);
    }

    public List<float[]> embedAll(List<String> texts) {
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (String text : texts) {
            vectors.add(embed(text));
        }
        return vectors;
    }

    /**
     * 本地哈希向量：中文按「单字 + 二元组」切分，英文按单词切分，哈希到固定维度后做 L2 归一化。
     * 作用是让相似文本在余弦相似度上彼此靠近，从而在离线环境下也能演示检索效果。
     */
    private float[] localHashEmbedding(String text) {
        float[] vector = new float[dimension];
        if (text == null || text.isBlank()) {
            return vector;
        }
        String cleaned = text.toLowerCase().replaceAll("[\\p{Punct}\\s]+", " ");
        List<String> tokens = new ArrayList<>();
        StringBuilder ascii = new StringBuilder();
        for (char c : cleaned.toCharArray()) {
            if (c < 128) {
                if (c == ' ') {
                    if (ascii.length() > 0) {
                        tokens.add(ascii.toString());
                        ascii.setLength(0);
                    }
                } else {
                    ascii.append(c);
                }
            } else {
                if (ascii.length() > 0) {
                    tokens.add(ascii.toString());
                    ascii.setLength(0);
                }
                tokens.add(String.valueOf(c));
            }
        }
        if (ascii.length() > 0) {
            tokens.add(ascii.toString());
        }
        // 中文二元组
        List<String> bigrams = new ArrayList<>();
        for (int i = 0; i + 1 < tokens.size(); i++) {
            String a = tokens.get(i);
            String b = tokens.get(i + 1);
            if (a.length() == 1 && b.length() == 1) {
                bigrams.add(a + b);
            }
        }
        tokens.addAll(bigrams);
        for (String token : tokens) {
            int index = Math.floorMod(token.hashCode(), dimension);
            vector[index] += 1f;
        }
        double norm = 0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) (vector[i] / norm);
            }
        }
        return vector;
    }
}
