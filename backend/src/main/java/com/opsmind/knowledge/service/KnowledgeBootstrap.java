package com.opsmind.knowledge.service;

import com.opsmind.common.enums.TicketCategory;
import com.opsmind.knowledge.mapper.KbDocumentMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 启动时把内置的模拟企业资料灌入知识库，保证演示环境开箱即用。
 * 已有知识数据时不会再重复导入。
 */
@Slf4j
@Component
public class KnowledgeBootstrap implements ApplicationRunner {

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private KbDocumentMapper documentMapper;

    @Override
    public void run(ApplicationArguments args) {
        Long count = documentMapper.selectCount(null);
        if (count != null && count > 0) {
            // 内存向量库随进程重启丢失，这里按库中已有分块重建，保证重启后仍可检索
            int rebuilt = knowledgeService.rebuildVectors();
            log.info("知识库已存在 {} 条文档，跳过初始化，已重建 {} 条向量", count, rebuilt);
            return;
        }
        try {
            org.springframework.core.io.Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:kb/*.md");
            for (org.springframework.core.io.Resource resource : resources) {
                String fileName = resource.getFilename();
                if (fileName == null) {
                    continue;
                }
                String title = fileName.replace(".md", "");
                String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                String category = guessCategory(title);
                knowledgeService.ingestText(title, content, category, "FILE", null, "ONLINE", null);
                log.info("初始化知识文档：{}（{} 字）", title, content.length());
            }
        } catch (Exception e) {
            log.warn("知识库初始化失败：{}", e.getMessage());
        }
    }

    private String guessCategory(String title) {
        TicketCategory category = TicketCategory.detectByKeyword(title);
        return category.name();
    }
}
