package com.opsmind.knowledge.service;

import com.opsmind.common.exception.BizException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * 文档解析：PDF / Word / Markdown / 文本。
 * PDF 按页抽取并保留页标题，便于后续按章节做父子切分；扫描件没有文字层时直接拒绝。
 */
@Component
public class DocumentParser {

    public String parse(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        try {
            return parse(name, file.getBytes());
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw wrapParseError(e);
        }
    }

    public String parse(String fileName, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BizException("空文件无法解析");
        }
        String ext = extension(fileName);
        requireMagic(ext, bytes);
        try {
            String text = switch (ext) {
                case "pdf" -> parsePdf(bytes);
                case "docx" -> parseDocx(bytes);
                case "md", "markdown", "txt", "log" -> new String(bytes, StandardCharsets.UTF_8);
                case "html", "htm" -> stripHtml(new String(bytes, StandardCharsets.UTF_8));
                case "doc" -> throw new BizException("暂不支持 .doc 格式，请另存为 .docx 后再上传");
                default -> new String(bytes, StandardCharsets.UTF_8);
            };
            String cleaned = text == null ? "" : text.trim();
            if (cleaned.isBlank()) {
                throw new BizException("文件没有可提取文本，扫描件请先转成可复制文字的 PDF");
            }
            return cleaned;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw wrapParseError(e);
        }
    }

    private BizException wrapParseError(Exception cause) {
        BizException wrapped = new BizException("文档解析失败：" + cause.getMessage());
        wrapped.initCause(cause);
        return wrapped;
    }

    public String extension(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index < 0 ? "" : fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private void requireMagic(String ext, byte[] bytes) {
        if ("pdf".equals(ext) && !startsWith(bytes, new byte[]{'%', 'P', 'D', 'F'})) {
            throw new BizException("文件类型与扩展名不符");
        }
        if ("docx".equals(ext) && !startsWith(bytes, new byte[]{'P', 'K'})) {
            throw new BizException("文件类型与扩展名不符");
        }
    }

    private boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private String parsePdf(byte[] bytes) throws Exception {
        try (PDDocument document = PDDocument.load(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            StringBuilder text = new StringBuilder();
            int pages = document.getNumberOfPages();
            for (int page = 1; page <= pages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String pageText = normalizePdf(stripper.getText(document));
                if (pageText.isBlank()) {
                    continue;
                }
                if (!text.isEmpty()) {
                    text.append("\n\n");
                }
                text.append("## 第").append(page).append("页\n").append(pageText);
            }
            return text.toString();
        }
    }

    private String normalizePdf(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("-\\n(?=\\p{L})", "")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private String parseDocx(byte[] bytes) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }

    private String stripHtml(String html) {
        return html.replaceAll("(?is)<script.*?</script>", "")
                .replaceAll("(?is)<style.*?</style>", "")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("&nbsp;", " ")
                .replaceAll("\\s{2,}", "\n")
                .trim();
    }
}
