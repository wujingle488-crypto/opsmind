package com.opsmind.knowledge.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 父子分块：先按标题/段落切出父块，再把父块切成更短的子块。
 * 检索时用子块匹配，回答时回填父块，避免上下文被切碎。
 */
@Component
public class TextSplitter {

    private static final int TINY = 30;
    private static final String[] SEPARATORS = {"\n## ", "\n\n", "\n", "。", "；", "，"};

    public List<ParentChunk> splitParentChild(String text, int parentSize, int parentOverlap,
                                              int childSize, int childOverlap) {
        List<ParentChunk> parents = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return parents;
        }
        String normalized = normalize(text);
        int pSize = Math.max(parentSize, 240);
        int cSize = Math.max(Math.min(childSize, pSize), 80);
        int index = 0;
        for (Section section : splitSections(normalized)) {
            List<String> parentTexts = absorbTiny(recursiveSplit(section.body(), pSize, parentOverlap), TINY);
            for (String parentText : parentTexts) {
                List<String> children = absorbTiny(recursiveSplit(parentText, cSize, childOverlap), TINY);
                if (children.isEmpty()) {
                    children = List.of(parentText);
                }
                parents.add(new ParentChunk(index++, section.title(), parentText, children));
            }
        }
        return parents;
    }

    /** 兼容旧调用：只返回子块文本 */
    public List<String> split(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        for (ParentChunk parent : splitParentChild(text, Math.max(chunkSize * 2, 480), overlap * 2, chunkSize, overlap)) {
            chunks.addAll(parent.children());
        }
        return chunks;
    }

    private String normalize(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[ \t]+", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }

    private List<Section> splitSections(String text) {
        String[] lines = text.split("\n");
        List<Section> sections = new ArrayList<>();
        String title = "正文";
        StringBuilder body = new StringBuilder();
        for (String line : lines) {
            if (isHeading(line)) {
                flush(sections, title, body);
                title = heading(line);
            } else {
                body.append(line).append('\n');
            }
        }
        if (!body.isEmpty() || sections.isEmpty()) {
            sections.add(new Section(title, body.toString()));
        }
        return sections;
    }

    private boolean isHeading(String line) {
        String trimmed = line.trim();
        return trimmed.startsWith("#") || trimmed.matches("^第[0-9一二三四五六七八九十]+[章节页].*");
    }

    private String heading(String line) {
        String title = line.trim().replaceFirst("^#+\\s*", "").trim();
        return title.isBlank() ? "正文" : title;
    }

    private void flush(List<Section> sections, String title, StringBuilder body) {
        if (!body.isEmpty()) {
            sections.add(new Section(title, body.toString()));
            body.setLength(0);
        }
    }

    private List<String> recursiveSplit(String text, int size, int overlap) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            return List.of();
        }
        if (value.length() <= size) {
            return List.of(value);
        }
        for (String separator : SEPARATORS) {
            if (!value.contains(separator.trim()) && !value.contains(separator)) {
                continue;
            }
            List<String> pieces = splitKeep(value, separator);
            if (pieces.size() > 1) {
                return merge(pieces, size, overlap);
            }
        }
        return hardCut(value, size, overlap);
    }

    private List<String> splitKeep(String text, String sep) {
        String[] parts = text.split(Pattern.quote(sep), -1);
        List<String> out = new ArrayList<>();
        boolean sentence = "。".equals(sep) || "；".equals(sep) || "，".equals(sep);
        for (int i = 0; i < parts.length; i++) {
            String piece = keepPiece(parts[i], sep, sentence, i, parts.length);
            if (!piece.isBlank()) {
                out.add(piece);
            }
        }
        return out;
    }

    private String keepPiece(String part, String sep, boolean sentence, int index, int total) {
        if (sentence && index < total - 1) {
            return part + sep;
        }
        if (!sentence && index > 0) {
            return sep + part;
        }
        return part;
    }

    private List<String> merge(List<String> pieces, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        String buf = "";
        for (String piece : pieces) {
            buf = appendPiece(chunks, buf, piece, size, overlap);
        }
        if (!buf.isBlank()) {
            chunks.add(buf.trim());
        }
        return chunks.stream().filter(item -> !item.isBlank()).toList();
    }

    private String appendPiece(List<String> chunks, String buf, String piece, int size, int overlap) {
        if (piece.length() > size) {
            flushChunk(chunks, buf);
            chunks.addAll(recursiveSplit(piece, size, overlap));
            return "";
        }
        String candidate = buf.isEmpty() ? piece : buf + piece;
        if (candidate.length() <= size) {
            return candidate;
        }
        flushChunk(chunks, buf);
        return overlapTail(buf, piece, size, overlap);
    }

    private void flushChunk(List<String> chunks, String buf) {
        if (!buf.isBlank()) {
            chunks.add(buf.trim());
        }
    }

    private String overlapTail(String buf, String piece, int size, int overlap) {
        String tail = buf.length() > overlap ? buf.substring(buf.length() - overlap) : "";
        String next = tail + piece;
        return next.length() > size ? piece : next;
    }

    private List<String> hardCut(String text, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + size);
            String piece = text.substring(start, end).trim();
            if (!piece.isBlank()) {
                chunks.add(piece);
            }
            if (end >= text.length()) {
                break;
            }
            start = Math.max(end - overlap, start + 1);
        }
        return chunks;
    }

    private List<String> absorbTiny(List<String> chunks, int limit) {
        List<String> kept = new ArrayList<>();
        StringBuilder carry = new StringBuilder();
        for (String chunk : chunks) {
            if (chunk.length() < limit) {
                appendCarry(carry, chunk);
                continue;
            }
            kept.add(carry.isEmpty() ? chunk : carry.append('\n').append(chunk).toString());
            carry.setLength(0);
        }
        return finishCarry(kept, carry.toString());
    }

    private void appendCarry(StringBuilder carry, String chunk) {
        if (!carry.isEmpty()) {
            carry.append('\n');
        }
        carry.append(chunk);
    }

    private List<String> finishCarry(List<String> kept, String carry) {
        if (carry.isBlank()) {
            return kept;
        }
        if (kept.isEmpty()) {
            kept.add(carry);
            return kept;
        }
        kept.set(kept.size() - 1, kept.get(kept.size() - 1) + "\n" + carry);
        return kept;
    }

    public record Section(String title, String body) {
    }

    public record ParentChunk(int index, String section, String text, List<String> children) {
    }
}
