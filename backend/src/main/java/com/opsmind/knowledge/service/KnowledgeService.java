package com.opsmind.knowledge.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.api.PageResult;
import com.opsmind.common.config.OpsMindProperties;
import com.opsmind.common.exception.BizException;
import com.opsmind.knowledge.entity.KbChunk;
import com.opsmind.knowledge.entity.KbDocument;
import com.opsmind.knowledge.mapper.KbChunkMapper;
import com.opsmind.knowledge.mapper.KbDocumentMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 知识库：文档入库、父子分块、三路召回融合、AI 沉淀与审核
 */
@Slf4j
@Service
public class KnowledgeService {

    private static final String LEVEL_PARENT = "PARENT";
    private static final String LEVEL_CHILD = "CHILD";

    @Resource
    private KbDocumentMapper documentMapper;

    @Resource
    private KbChunkMapper chunkMapper;

    @Resource
    private DocumentParser documentParser;

    @Resource
    private DocumentCleaner documentCleaner;

    @Resource
    private TextSplitter textSplitter;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private VectorStoreService vectorStoreService;

    @Resource
    private RerankService rerankService;

    @Resource
    private OpsMindProperties properties;

    /** 上传企业文档（PDF / Word / Markdown / TXT） */
    public KbDocument upload(MultipartFile file, String title, String category, SysUser uploader) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        String originalName = file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename();
        String text = documentParser.parse(file);

        KbDocument document = new KbDocument();
        document.setTitle(StringUtils.hasText(title) ? title : stripExtension(originalName));
        document.setKind("FILE");
        document.setCategory(StringUtils.hasText(category) ? category : "OTHER");
        document.setFileName(originalName);
        document.setFileType(documentParser.extension(originalName));
        document.setFileSize(file.getSize());
        document.setContent(text);
        document.setStatus("PROCESSING");
        document.setUploaderId(uploader == null ? null : uploader.getId());
        document.setUploaderName(uploader == null ? "系统" : uploader.getRealName());
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        documentMapper.insert(document);

        try {
            document.setFilePath(saveFile(file));
            documentMapper.updateById(document);
        } catch (IOException e) {
            if (log.isWarnEnabled()) {
                log.warn("文件落盘失败，仅保留解析文本：{}", e.getMessage());
            }
        }

        index(document);
        return document;
    }

    /** 通过文本直接入库（系统初始化资料、AI 沉淀知识） */
    public KbDocument ingestText(String title, String content, String category, String kind,
                                 Long sourceTicketId, String status, SysUser uploader) {
        KbDocument document = new KbDocument();
        document.setTitle(title);
        document.setKind(kind);
        document.setCategory(category);
        document.setContent(content);
        document.setStatus(status);
        document.setSourceTicketId(sourceTicketId);
        document.setFileType("txt");
        document.setFileSize((long) content.length());
        document.setUploaderId(uploader == null ? null : uploader.getId());
        document.setUploaderName(uploader == null ? "系统" : uploader.getRealName());
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        documentMapper.insert(document);
        if ("ONLINE".equals(status)) {
            index(document);
        }
        return document;
    }

    /** 父子分块 + 子块向量化 + 写入向量库 */
    @Transactional(rollbackFor = Exception.class)
    public void index(KbDocument document) {
        removeVectors(document.getId());
        String indexed = documentCleaner.clean(document.getTitle(), document.getContent());
        OpsMindProperties.Rag rag = properties.getRag();
        List<TextSplitter.ParentChunk> parents = textSplitter.splitParentChild(indexed,
                rag.getParentSize(), rag.getParentOverlap(), rag.getChildSize(), rag.getChildOverlap());
        if (parents.isEmpty()) {
            document.setStatus("FAILED");
            document.setChunkCount(0);
            documentMapper.updateById(document);
            throw new BizException("文档内容为空或无法解析");
        }
        int childCount = 0;
        int chunkIndex = 0;
        for (TextSplitter.ParentChunk parent : parents) {
            KbChunk parentRow = insertChunk(document.getId(), chunkIndex++, LEVEL_PARENT, null,
                    parent.section(), parent.text());
            List<float[]> vectors = embeddingService.embedAll(parent.children());
            for (int i = 0; i < parent.children().size(); i++) {
                String childText = parent.children().get(i);
                KbChunk child = insertChunk(document.getId(), chunkIndex++, LEVEL_CHILD, parentRow.getId(),
                        parent.section(), childText);
                String vectorId = vectorStoreService.add(vectors.get(i), childText, document.getId(),
                        document.getTitle(), document.getCategory(), child.getId(), parentRow.getId(),
                        parent.text(), parent.section());
                child.setVectorId(vectorId);
                chunkMapper.updateById(child);
                childCount++;
            }
        }
        document.setChunkCount(childCount);
        document.setStatus("ONLINE");
        document.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(document);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reindex(Long id) {
        KbDocument document = getDocument(id);
        index(document);
    }

    /**
     * 重建向量：内存向量库随进程重启丢失。旧库若还是单层分块，则整篇重新父子切分。
     */
    @Transactional(rollbackFor = Exception.class)
    public int rebuildVectors() {
        List<KbDocument> documents = documentMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getStatus, "ONLINE"));
        int total = 0;
        for (KbDocument document : documents) {
            if (needsReindex(document.getId())) {
                index(document);
                total += document.getChunkCount() == null ? 0 : document.getChunkCount();
                continue;
            }
            total += republishChildren(document);
        }
        return total;
    }

    public PageResult<KbDocument> page(String keyword, String status, String kind, int page, int size) {
        var wrapper = Wrappers.<KbDocument>lambdaQuery()
                .like(StringUtils.hasText(keyword), KbDocument::getTitle, keyword)
                .eq(StringUtils.hasText(status), KbDocument::getStatus, status)
                .eq(StringUtils.hasText(kind), KbDocument::getKind, kind)
                .orderByDesc(KbDocument::getCreateTime);
        IPage<KbDocument> result = documentMapper.selectPage(new Page<>(page, size), wrapper);
        result.getRecords().forEach(doc -> doc.setContent(null));
        return PageResult.of(result);
    }

    public KbDocument getDocument(Long id) {
        KbDocument document = documentMapper.selectById(id);
        if (document == null) {
            throw new BizException("知识文档不存在");
        }
        return document;
    }

    public List<KbChunk> chunks(Long docId) {
        return chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery()
                .eq(KbChunk::getDocId, docId)
                .orderByAsc(KbChunk::getChunkIndex));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        KbDocument document = getDocument(id);
        removeVectors(id);
        chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocId, id));
        documentMapper.deleteById(document.getId());
    }

    /** 管理员审核 AI 沉淀知识 */
    @Transactional(rollbackFor = Exception.class)
    public KbDocument review(Long id, boolean approved, String comment, SysUser reviewer) {
        KbDocument document = getDocument(id);
        if (!"DIGEST".equals(document.getKind())) {
            throw new BizException("仅 AI 沉淀知识需要审核");
        }
        document.setReviewerId(reviewer.getId());
        document.setReviewComment(comment);
        document.setStatus(approved ? "ONLINE" : "REJECTED");
        document.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(document);
        if (approved) {
            index(document);
        } else {
            removeVectors(id);
        }
        return document;
    }

    /** 三路召回：向量、关键词、标题/章节，再用 RRF 融合，最后回填父块 */
    public List<VectorStoreService.RetrievedSegment> retrieve(String query, Integer topK) {
        if (!StringUtils.hasText(query)) {
            return List.of();
        }
        int limit = topK == null || topK <= 0 ? properties.getRag().getTopK() : topK;
        int recall = Math.max(properties.getRag().getRecallK(), limit);
        Map<Long, VectorStoreService.RetrievedSegment> parents = new LinkedHashMap<>();
        List<String> vectorRank = rankVector(query, recall, parents);
        List<String> keywordRank = rankKeyword(query, recall, parents);
        List<String> titleRank = rankTitle(query, recall, parents);
        List<VectorStoreService.RetrievedSegment> fused = fuseParents(parents, vectorRank, keywordRank, titleRank);
        return fused.stream().limit(limit).toList();
    }

    /**
     * 粗排 + 精排：先三路融合召回 recallK 条父块，再由大模型挑出最终 topK 条
     */
    public List<VectorStoreService.RetrievedSegment> retrieveReranked(String query) {
        int topK = properties.getRag().getTopK();
        int recall = Math.max(properties.getRag().getRecallK(), topK);
        List<VectorStoreService.RetrievedSegment> candidates = retrieve(query, recall);
        if (candidates.size() <= topK || !rerankService.available()) {
            return candidates.stream().limit(topK).toList();
        }
        return rerankService.rerank(query, candidates, topK);
    }

    /** 重排序是否生效（未配置大模型时自动跳过） */
    public boolean rerankEnabled() {
        return rerankService.available();
    }

    public Map<String, Object> stats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("docCount", documentMapper.selectCount(null));
        stats.put("chunkCount", chunkMapper.selectCount(Wrappers.<KbChunk>lambdaQuery()
                .eq(KbChunk::getChunkLevel, LEVEL_CHILD)));
        stats.put("reviewingCount", documentMapper.selectCount(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getStatus, "REVIEWING")));
        stats.put("digestCount", documentMapper.selectCount(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getKind, "DIGEST")));
        stats.put("embeddingModel", embeddingService.modelName());
        stats.put("vectorStore", properties.getVector().getStore());
        stats.put("retrieval", "vector+keyword+title / RRF");
        return stats;
    }

    /** 供「知识总结 Agent」使用：把工单处理过程整理为知识草稿 */
    public KbDocument createDigestDraft(String title, String content, String category, Long ticketId, SysUser uploader) {
        return ingestText(title, content, category, "DIGEST", ticketId, "REVIEWING", uploader);
    }

    private KbChunk insertChunk(Long docId, int index, String level, Long parentId, String section, String content) {
        KbChunk chunk = new KbChunk();
        chunk.setDocId(docId);
        chunk.setChunkIndex(index);
        chunk.setChunkLevel(level);
        chunk.setParentId(parentId);
        chunk.setSection(section);
        chunk.setContent(content);
        chunk.setTokenSize(content.length());
        chunk.setCreateTime(LocalDateTime.now());
        chunkMapper.insert(chunk);
        return chunk;
    }

    private boolean needsReindex(Long docId) {
        Long parentCount = chunkMapper.selectCount(Wrappers.<KbChunk>lambdaQuery()
                .eq(KbChunk::getDocId, docId)
                .eq(KbChunk::getChunkLevel, LEVEL_PARENT));
        return parentCount == null || parentCount == 0;
    }

    private int republishChildren(KbDocument document) {
        int total = 0;
        Map<Long, KbChunk> parents = chunks(document.getId()).stream()
                .filter(chunk -> LEVEL_PARENT.equals(chunk.getChunkLevel()))
                .collect(Collectors.toMap(KbChunk::getId, chunk -> chunk, (a, b) -> a, LinkedHashMap::new));
        for (KbChunk chunk : chunks(document.getId())) {
            if (!LEVEL_CHILD.equals(chunk.getChunkLevel())) {
                continue;
            }
            KbChunk parent = parents.get(chunk.getParentId());
            String parentText = parent == null ? chunk.getContent() : parent.getContent();
            String vectorId = vectorStoreService.add(embeddingService.embed(chunk.getContent()),
                    chunk.getContent(), document.getId(), document.getTitle(), document.getCategory(),
                    chunk.getId(), chunk.getParentId(), parentText, chunk.getSection());
            chunk.setVectorId(vectorId);
            chunkMapper.updateById(chunk);
            total++;
        }
        return total;
    }

    private List<String> rankVector(String query, int recall, Map<Long, VectorStoreService.RetrievedSegment> parents) {
        float[] vector = embeddingService.embed(query);
        List<VectorStoreService.RetrievedSegment> hits =
                vectorStoreService.search(vector, recall * 3, properties.getRag().getMinScore());
        List<String> ranking = new ArrayList<>();
        Set<Long> online = onlineDocIds(hits.stream().map(VectorStoreService.RetrievedSegment::docId).toList());
        for (VectorStoreService.RetrievedSegment hit : hits) {
            if (hit.docId() == null || !online.contains(hit.docId()) || hit.parentId() == null) {
                continue;
            }
            parents.putIfAbsent(hit.parentId(), hit);
            ranking.add(String.valueOf(hit.parentId()));
        }
        return ranking;
    }

    private List<String> rankKeyword(String query, int recall, Map<Long, VectorStoreService.RetrievedSegment> parents) {
        List<String> tokens = KeywordRanker.tokenize(query);
        Map<Long, Integer> scores = KeywordRanker.newScoreMap();
        Map<Long, KbChunk> parentRows = new HashMap<>();
        for (KbChunk child : onlineChildren()) {
            KbChunk parent = parentRows.computeIfAbsent(child.getParentId(), chunkMapper::selectById);
            String haystack = joinHaystack(child, parent);
            int score = KeywordRanker.score(haystack, tokens);
            if (score <= 0 || child.getParentId() == null) {
                continue;
            }
            scores.merge(child.getParentId(), score, Math::max);
            parents.putIfAbsent(child.getParentId(), toParentSegment(child, parent, score / 100.0, "关键词"));
        }
        return KeywordRanker.rank(scores, recall).stream().map(String::valueOf).toList();
    }

    private List<String> rankTitle(String query, int recall, Map<Long, VectorStoreService.RetrievedSegment> parents) {
        List<String> tokens = KeywordRanker.tokenize(query);
        Map<Long, Integer> scores = KeywordRanker.newScoreMap();
        Map<Long, KbDocument> docs = onlineDocuments();
        for (KbChunk parent : onlineParents()) {
            KbDocument document = docs.get(parent.getDocId());
            if (document == null) {
                continue;
            }
            String haystack = (document.getTitle() == null ? "" : document.getTitle()) + "\n"
                    + (parent.getSection() == null ? "" : parent.getSection());
            int score = KeywordRanker.score(haystack, tokens);
            if (score <= 0) {
                continue;
            }
            scores.put(parent.getId(), score);
            parents.putIfAbsent(parent.getId(), new VectorStoreService.RetrievedSegment(
                    parent.getContent(), document.getTitle(), document.getId(), document.getCategory(),
                    Math.min(1.0, score / 20.0), parent.getId(), parent.getSection(), "标题"));
        }
        return KeywordRanker.rank(scores, recall).stream().map(String::valueOf).toList();
    }

    private List<VectorStoreService.RetrievedSegment> fuseParents(
            Map<Long, VectorStoreService.RetrievedSegment> parents,
            List<String> vectorRank, List<String> keywordRank, List<String> titleRank) {
        List<VectorStoreService.RetrievedSegment> fused = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (RrfFusion.Scored scored : RrfFusion.fuse(List.of(vectorRank, keywordRank, titleRank),
                properties.getRag().getRrfK())) {
            Long parentId = Long.valueOf(scored.key());
            VectorStoreService.RetrievedSegment hit = parents.get(parentId);
            if (hit == null || !seen.add(parentId)) {
                continue;
            }
            fused.add(new VectorStoreService.RetrievedSegment(
                    hit.text(), hit.title(), hit.docId(), hit.category(), scored.score(),
                    hit.parentId(), hit.section(), mergeChannel(parentId, vectorRank, keywordRank, titleRank)));
        }
        return fused;
    }

    private String mergeChannel(Long parentId, List<String> vectorRank, List<String> keywordRank, List<String> titleRank) {
        String key = String.valueOf(parentId);
        List<String> channels = new ArrayList<>();
        if (vectorRank.contains(key)) {
            channels.add("向量");
        }
        if (keywordRank.contains(key)) {
            channels.add("关键词");
        }
        if (titleRank.contains(key)) {
            channels.add("标题");
        }
        return String.join("+", channels);
    }

    private VectorStoreService.RetrievedSegment toParentSegment(KbChunk child, KbChunk parent, double score, String channel) {
        KbDocument document = documentMapper.selectById(child.getDocId());
        String text = parent == null ? child.getContent() : parent.getContent();
        String title = document == null ? "" : document.getTitle();
        String category = document == null ? "" : document.getCategory();
        return new VectorStoreService.RetrievedSegment(text, title, child.getDocId(), category, score,
                child.getParentId(), child.getSection(), channel);
    }

    private String joinHaystack(KbChunk child, KbChunk parent) {
        StringBuilder text = new StringBuilder();
        if (child.getSection() != null) {
            text.append(child.getSection()).append('\n');
        }
        if (parent != null && parent.getContent() != null) {
            text.append(parent.getContent());
        } else if (child.getContent() != null) {
            text.append(child.getContent());
        }
        return text.toString();
    }

    private List<KbChunk> onlineChildren() {
        Set<Long> online = onlineDocIds(null);
        if (online.isEmpty()) {
            return List.of();
        }
        return chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery()
                .eq(KbChunk::getChunkLevel, LEVEL_CHILD)
                .in(KbChunk::getDocId, online));
    }

    private List<KbChunk> onlineParents() {
        Set<Long> online = onlineDocIds(null);
        if (online.isEmpty()) {
            return List.of();
        }
        return chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery()
                .eq(KbChunk::getChunkLevel, LEVEL_PARENT)
                .in(KbChunk::getDocId, online));
    }

    private Map<Long, KbDocument> onlineDocuments() {
        return documentMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                        .eq(KbDocument::getStatus, "ONLINE"))
                .stream().collect(Collectors.toMap(KbDocument::getId, doc -> doc));
    }

    private Set<Long> onlineDocIds(List<Long> restrict) {
        var wrapper = Wrappers.<KbDocument>lambdaQuery().eq(KbDocument::getStatus, "ONLINE");
        if (restrict != null && !restrict.isEmpty()) {
            wrapper.in(KbDocument::getId, restrict);
        }
        return documentMapper.selectList(wrapper).stream().map(KbDocument::getId).collect(Collectors.toSet());
    }

    private void removeVectors(Long docId) {
        List<KbChunk> chunks = chunks(docId);
        List<String> vectorIds = new ArrayList<>();
        for (KbChunk chunk : chunks) {
            if (chunk.getVectorId() != null) {
                vectorIds.add(chunk.getVectorId());
            }
        }
        vectorStoreService.remove(vectorIds);
        if (!chunks.isEmpty()) {
            chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocId, docId));
        }
    }

    private String saveFile(MultipartFile file) throws IOException {
        String dir = properties.getUploadDir() + File.separator
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        Files.createDirectories(Path.of(dir));
        String ext = documentParser.extension(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String name = UUID.randomUUID().toString().replace("-", "") + (ext.isEmpty() ? "" : "." + ext);
        Path target = Path.of(dir, name);
        Files.write(target, file.getBytes());
        return target.toString();
    }

    private String stripExtension(String name) {
        int index = name.lastIndexOf('.');
        return index < 0 ? name : name.substring(0, index);
    }

    /** 判断知识是否已经存在同名文档，用于初始化资料去重 */
    public boolean existsByTitle(String title) {
        return documentMapper.selectCount(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getTitle, title)) > 0;
    }

    public String readSeedText(String classpath) throws IOException {
        try (var in = getClass().getResourceAsStream(classpath)) {
            if (in == null) {
                return "";
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
