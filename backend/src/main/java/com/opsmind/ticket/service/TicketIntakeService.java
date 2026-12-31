package com.opsmind.ticket.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmind.common.config.OpsMindProperties;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketPriority;
import com.opsmind.common.exception.BizException;
import com.opsmind.knowledge.service.DocumentParser;
import com.opsmind.ticket.dto.TicketDraftVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 附件识别建单：用户上传故障描述文件或故障截图，AI 抽取标题、类型、优先级与描述，
 * 生成工单草稿供用户确认后提交。未配置大模型时降级为关键词规则识别。
 */
@Slf4j
@Service
public class TicketIntakeService {

    private static final Set<String> IMAGE_EXT = Set.of("png", "jpg", "jpeg", "webp", "bmp");

    private static final long MAX_SIZE = 15 * 1024 * 1024L;

    private static final String EXTRACT_PROMPT = """
            你是企业 IT 运维工单录入助手。下面是一名员工提交的故障描述材料，请抽取工单要素。
            只输出一个 JSON 对象，不要输出解释文字、不要使用 Markdown 代码块，格式如下：
            {"title":"20字以内的故障标题","category":"NETWORK|PRINTER|SOFTWARE|ACCOUNT|HARDWARE|OTHER",
             "priority":"HIGH|MEDIUM|LOW","description":"对故障现象的结构化描述，不超过150字",
             "summary":"一句话概括故障影响"}
            category 取值含义：NETWORK 网络/VPN/内网，PRINTER 打印机，SOFTWARE 办公软件，ACCOUNT 账号权限，HARDWARE 硬件设备，OTHER 其他。
            priority 判断依据：影响多人或无法办公为 HIGH，影响单人日常为 MEDIUM，咨询类为 LOW。

            材料内容：
            """;

    private static final String VISION_PROMPT = """
            你是企业 IT 运维工单录入助手。请识别这张故障截图中的报错信息或异常现象，抽取工单要素。
            只输出一个 JSON 对象，不要输出解释文字、不要使用 Markdown 代码块，格式如下：
            {"title":"20字以内的故障标题","category":"NETWORK|PRINTER|SOFTWARE|ACCOUNT|HARDWARE|OTHER",
             "priority":"HIGH|MEDIUM|LOW","description":"根据截图判断的故障现象，不超过150字",
             "summary":"一句话概括故障影响"}
            """;

    @Resource
    private OpsMindProperties properties;

    @Resource
    private DocumentParser documentParser;

    private final RestTemplate restTemplate = buildRestTemplate();

    /** 显式超时，避免视觉模型接口无响应时请求永久挂起 */
    private static RestTemplate buildRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(15000);
        return new RestTemplate(factory);
    }

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 识别并保存附件，返回工单草稿 */
    public TicketDraftVO analyze(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请先选择要上传的故障描述文件或截图");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException("附件不能超过 15MB");
        }
        String name = file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename();
        String ext = documentParser.extension(name).toLowerCase(Locale.ROOT);
        boolean image = IMAGE_EXT.contains(ext);

        String text = "";
        if (!image) {
            try {
                // 先解析再落盘：transferTo 会移动临时文件，解析必须在其之前完成
                text = documentParser.parse(file);
            } catch (Exception e) {
                throw new BizException("附件解析失败：" + e.getMessage());
            }
            if (text != null && text.length() > 3000) {
                text = text.substring(0, 3000);
            }
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BizException("附件读取失败：" + e.getMessage());
        }
        Path saved = save(bytes, ext);

        TicketDraftVO draft = new TicketDraftVO();
        draft.setAttachmentName(name);
        draft.setAttachmentPath(toRelative(saved));
        draft.setAttachmentType(image ? "IMAGE" : "FILE");

        if (image) {
            try {
                text = extractByVision(bytes, ext);
                draft.setMode("llm");
            } catch (Exception e) {
                log.warn("截图识别失败，降级人工填写：{}", e.getMessage());
                draft.setHint("当前未配置支持图片识别的视觉模型，截图已保存，请补充故障描述后提交");
                draft.setMode("local");
                // 退化为按文件名粗判故障类型，避免表单完全空白
                TicketCategory guess = TicketCategory.detectByKeyword(name);
                if (guess != TicketCategory.OTHER) {
                    draft.setCategory(guess.name());
                    draft.setPriority(TicketPriority.MEDIUM.name());
                }
            }
        }

        if (text != null && !text.isBlank()) {
            TicketDraftVO parsed = parseByLlm(text);
            if (parsed != null) {
                parsed.setAttachmentName(name);
                parsed.setAttachmentPath(draft.getAttachmentPath());
                parsed.setAttachmentType(draft.getAttachmentType());
                parsed.setMode("llm");
                return parsed;
            }
            draft = localDraft(text, name, draft.getAttachmentPath(), draft.getAttachmentType());
        } else if (draft.getHint() == null) {
            draft.setHint("未能从附件中提取到有效文字，请手动补充故障描述");
        }

        if (draft.getTitle() == null || draft.getTitle().isBlank()) {
            draft.setTitle(stripExt(name));
        }
        if (draft.getDescription() == null) {
            draft.setDescription("");
        }
        return draft;
    }

    /** 下载用的绝对路径，校验路径必须位于附件目录内 */
    public Path resolve(String relativePath) {
        if (relativePath == null || relativePath.isBlank() || !relativePath.startsWith("ticket/")) {
            throw new BizException("附件不存在");
        }
        Path dir = attachmentDir();
        Path target = dir.resolve(relativePath.substring("ticket/".length())).normalize();
        if (!target.startsWith(dir)) {
            throw new BizException("附件路径非法");
        }
        return target;
    }

    private Path save(byte[] bytes, String ext) {
        try {
            Path dir = attachmentDir();
            Files.createDirectories(dir);
            String fileName = UUID.randomUUID().toString().replace("-", "")
                    + (ext.isBlank() ? "" : "." + ext);
            Path target = dir.resolve(fileName);
            Files.write(target, bytes);
            return target;
        } catch (IOException e) {
            throw new BizException("附件保存失败：" + e.getMessage());
        }
    }

    private Path attachmentDir() {
        Path base = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        Path parent = base.getParent() == null ? base : base.getParent();
        return parent.resolve("ticket");
    }

    private String toRelative(Path saved) {
        return "ticket/" + saved.getFileName();
    }

    private TicketDraftVO parseByLlm(String text) {
        OpsMindProperties.Ai ai = properties.getAi();
        if (!ai.available()) {
            return null;
        }
        try {
            String content = chat(ai, EXTRACT_PROMPT + text);
            Map<String, Object> map = readJson(content);
            if (map == null) {
                return null;
            }
            TicketDraftVO draft = new TicketDraftVO();
            draft.setTitle(str(map.get("title")));
            draft.setCategory(normalizeCategory(str(map.get("category"))));
            draft.setPriority(normalizePriority(str(map.get("priority"))));
            draft.setDescription(str(map.get("description")));
            draft.setSummary(str(map.get("summary")));
            if (draft.getTitle() == null || draft.getTitle().isBlank()) {
                return null;
            }
            return draft;
        } catch (Exception e) {
            log.warn("大模型识别附件失败，改用本地规则：{}", e.getMessage());
            return null;
        }
    }

    private String extractByVision(byte[] bytes, String ext) {
        OpsMindProperties.Ai ai = properties.getAi();
        if (!ai.available()) {
            throw new BizException("未配置大模型 API Key");
        }
        String base64 = Base64.getEncoder().encodeToString(bytes);
        String mime = "image/" + ("jpg".equals(ext) ? "jpeg" : ext);

        List<Object> content = new ArrayList<>();
        content.add(Map.of("type", "text", "text", VISION_PROMPT));
        content.add(Map.of("type", "image_url",
                "image_url", Map.of("url", "data:" + mime + ";base64," + base64)));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", ai.getChatModel());
        body.put("temperature", 0.1);
        body.put("messages", List.of(Map.of("role", "user", "content", content)));

        String contentText = post(ai, body);
        return contentText;
    }

    private String chat(OpsMindProperties.Ai ai, String prompt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", ai.getChatModel());
        body.put("temperature", 0.1);
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        return post(ai, body);
    }

    private String post(OpsMindProperties.Ai ai, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(ai.getApiKey());
        ResponseEntity<String> response = restTemplate.postForEntity(
                ai.getBaseUrl() + "/chat/completions", new HttpEntity<>(body, headers), String.class);
        try {
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw new BizException("模型未返回内容");
            }
            return content.asText();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("模型返回解析失败：" + e.getMessage());
        }
    }

    private Map<String, Object> readJson(String content) {
        if (content == null) {
            return null;
        }
        String cleaned = content.trim()
                .replaceAll("^```(?:json)?", "")
                .replaceAll("```$", "")
                .trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            return objectMapper.readValue(cleaned.substring(start, end + 1),
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {
                    });
        } catch (Exception e) {
            return null;
        }
    }

    /** 离线兜底：按关键词识别故障类型与优先级 */
    private TicketDraftVO localDraft(String text, String fileName, String path, String type) {
        TicketCategory category = TicketCategory.detectByKeyword(text);
        TicketPriority priority = TicketPriority.detectByKeyword(text);
        // 出现“无法/打不开/失败”等阻断性描述时，至少按中优先级处理
        if (priority == TicketPriority.LOW
                && text.matches("(?s).*(无法|打不开|不能|失败|中断|崩溃|异常).*")) {
            priority = TicketPriority.MEDIUM;
        }
        String plain = text.replaceAll("\\s+", " ").trim();

        TicketDraftVO draft = new TicketDraftVO();
        draft.setTitle(stripExt(fileName) + "（" + category.getLabel() + "）");
        draft.setCategory(category.name());
        draft.setPriority(priority.name());
        draft.setDescription(plain.length() > 300 ? plain.substring(0, 300) + "…" : plain);
        draft.setSummary("已根据附件内容识别为「" + category.getLabel() + "」，请确认信息后提交");
        draft.setHint("当前为离线规则模式，字段由关键词识别得出，请核对后提交");
        draft.setMode("local");
        draft.setAttachmentName(fileName);
        draft.setAttachmentPath(path);
        draft.setAttachmentType(type);
        return draft;
    }

    private String normalizeCategory(String value) {
        try {
            return TicketCategory.of(value).name();
        } catch (Exception e) {
            return TicketCategory.OTHER.name();
        }
    }

    private String normalizePriority(String value) {
        try {
            return TicketPriority.of(value).name();
        } catch (Exception e) {
            return TicketPriority.MEDIUM.name();
        }
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String stripExt(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index <= 0 ? fileName : fileName.substring(0, index);
    }
}
