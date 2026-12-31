package com.opsmind.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 项目自定义配置（application.yml 中 opsmind 开头的配置）
 */
@Data
@Component
@ConfigurationProperties(prefix = "opsmind")
public class OpsMindProperties {

    /** 知识库文件保存目录 */
    private String uploadDir = "./data/kb";

    private Ai ai = new Ai();

    private Rag rag = new Rag();

    private Vector vector = new Vector();

    @Data
    public static class Ai {
        private boolean enabled = true;
        private String baseUrl = "https://api.deepseek.com/v1";
        private String apiKey = "";
        private String chatModel = "deepseek-chat";
        private Double temperature = 0.3;
        private Integer maxTokens = 2048;
        /** local / openai */
        private String embeddingProvider = "local";
        private String embeddingBaseUrl = "";
        private String embeddingApiKey = "";
        private String embeddingModel = "text-embedding-v3";
        private Integer embeddingDimension = 1024;

        public boolean available() {
            return enabled && apiKey != null && !apiKey.isBlank();
        }
    }

    @Data
    public static class Rag {
        private int topK = 4;
        private double minScore = 0.5;
        private int chunkSize = 500;
        private int chunkOverlap = 80;
        /** 子块长度：用于向量/关键词匹配 */
        private int childSize = 220;
        private int childOverlap = 40;
        /** 父块长度：命中子块后回填给大模型的上下文 */
        private int parentSize = 800;
        private int parentOverlap = 80;
        /** RRF 融合常数 */
        private int rrfK = 60;
        /** 粗排召回条数，召回后再交给大模型精排 */
        private int recallK = 10;
        /** 是否启用大模型重排序（未配置 API Key 时自动跳过） */
        private boolean rerank = true;
    }

    @Data
    public static class Vector {
        /** qdrant / memory */
        private String store = "memory";
        private String qdrantHost = "localhost";
        private int qdrantPort = 6334;
        private String collection = "opsmind_kb";
    }
}
