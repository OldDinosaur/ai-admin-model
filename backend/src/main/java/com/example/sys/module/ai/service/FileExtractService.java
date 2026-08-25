package com.example.sys.module.ai.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 文件内容提取服务：将用户上传的文件解析为纯文本，注入 AI 对话上下文。
 * 支持：TXT/MD/JSON/CSV/代码文件（纯文本）、PDF（Apache PDFBox）、Excel（Apache POI）。
 * 解析结果存入 Redis（5 分钟过期），前端只需传 token，后端发送对话时自行取回。
 */
@Slf4j
@Service
public class FileExtractService {

    private static final Set<String> TEXT_TYPES = Set.of(
            "text/plain", "text/markdown", "application/json", "text/csv",
            "application/xml", "text/xml", "text/html", "text/css", "text/javascript"
    );

    private static final Set<String> TEXT_EXTS = Set.of(
            ".txt", ".md", ".json", ".csv", ".xml", ".html", ".css", ".js", ".ts",
            ".java", ".py", ".sql", ".yml", ".yaml", ".log", ".sh", ".go", ".rs", ".c", ".cpp"
    );

    /** 最大提取字符数，防止超大文件撑爆上下文 */
    private static final int MAX_CHARS = 8000;

    /** Excel 最多提取行数（每 sheet） */
    private static final int MAX_EXCEL_ROWS = 50;

    /** Redis key 前缀 */
    private static final String REDIS_KEY_PREFIX = "ai:file:";

    /** 文件解析结果在 Redis 中的过期时间（分钟） */
    private static final long CACHE_TTL_MINUTES = 5;

    private final StringRedisTemplate redis;

    public FileExtractService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 提取结果：文件名 + 纯文本内容。 */
    public record ExtractedResult(String filename, String content) {
    }

    /**
     * 解析文件，返回纯文本内容。
     */
    public String extract(MultipartFile file) throws IOException {
        return extractText(file);
    }

    /**
     * 解析文件并将结果存入 Redis，返回 fileToken。
     * 前端只需保存 token，发送对话时传回，后端自行取回解析结果。
     */
    public String extractAndCache(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";
        String content = extractText(file);
        ExtractedResult result = new ExtractedResult(filename, content);
        String token = UUID.randomUUID().toString().replace("-", "");
        cn.hutool.json.JSONObject obj = new cn.hutool.json.JSONObject();
        obj.set("filename", result.filename());
        obj.set("content", result.content());
        redis.opsForValue().set(REDIS_KEY_PREFIX + token, obj.toString(), CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return token;
    }

    /**
     * 根据 fileToken 从 Redis 取回解析结果。取回后不删除（允许 regenerate 等场景复用）。
     * @return 解析结果，token 过期或不存在时返回 null。
     */
    public ExtractedResult retrieve(String fileToken) {
        if (StrUtil.isBlank(fileToken)) return null;
        String json = redis.opsForValue().get(REDIS_KEY_PREFIX + fileToken);
        if (json == null) return null;
        cn.hutool.json.JSONObject obj = JSONUtil.parseObj(json);
        return new ExtractedResult(obj.getStr("filename"), obj.getStr("content"));
    }

    // ── 内部方法 ──

    private String extractText(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        String contentType = file.getContentType();
        String ext = filename != null && filename.contains(".")
                ? filename.substring(filename.lastIndexOf('.')).toLowerCase()
                : "";

        // 纯文本类型
        if (isTextType(contentType, ext)) {
            return truncate(new String(file.getBytes(), StandardCharsets.UTF_8));
        }

        // PDF
        if (".pdf".equals(ext) || (contentType != null && contentType.contains("pdf"))) {
            return extractPdf(file.getBytes());
        }

        // Excel
        if (".xlsx".equals(ext) || ".xls".equals(ext)
                || (contentType != null && (contentType.contains("spreadsheet") || contentType.contains("excel")))) {
            return extractExcel(file.getBytes());
        }

        // 兜底
        return "[不支持的文件类型: " + filename + " (" + (contentType != null ? contentType : "unknown") + ")]";
    }

    private boolean isTextType(String contentType, String ext) {
        if (contentType != null && TEXT_TYPES.contains(contentType)) return true;
        return TEXT_EXTS.contains(ext);
    }

    private String extractPdf(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.getNumberOfPages() == 0) {
                return "[PDF 文件无内容]";
            }
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            return truncate(text != null ? text.trim() : "");
        } catch (Exception e) {
            log.warn("PDF 提取失败: {}", e.getMessage());
            return "[PDF 文件解析失败: " + e.getMessage() + "]";
        }
    }

    private String extractExcel(byte[] bytes) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            StringBuilder sb = new StringBuilder();
            int numSheets = workbook.getNumberOfSheets();
            for (int s = 0; s < numSheets; s++) {
                Sheet sheet = workbook.getSheetAt(s);
                int rows = sheet.getPhysicalNumberOfRows();
                sb.append("[Sheet ").append(s + 1);
                String sheetName = sheet.getSheetName();
                if (StrUtil.isNotBlank(sheetName)) sb.append(": ").append(sheetName);
                sb.append("] ").append(rows).append(" rows\n");

                int maxRows = Math.min(rows, MAX_EXCEL_ROWS);
                Iterator<Row> rowIt = sheet.rowIterator();
                int rowCount = 0;
                while (rowIt.hasNext() && rowCount < maxRows) {
                    Row row = rowIt.next();
                    StringBuilder line = new StringBuilder();
                    Iterator<Cell> cellIt = row.cellIterator();
                    while (cellIt.hasNext()) {
                        Cell cell = cellIt.next();
                        if (line.length() > 0) line.append(" | ");
                        line.append(getCellValue(cell));
                    }
                    if (line.length() > 0) {
                        sb.append(line).append("\n");
                    }
                    rowCount++;
                }
                if (rows > maxRows) {
                    sb.append("... (").append(rows - maxRows).append(" rows truncated)\n");
                }
            }
            return truncate(sb.toString());
        } catch (Exception e) {
            log.warn("Excel 提取失败: {}", e.getMessage());
            return "[Excel 文件解析失败: " + e.getMessage() + "]";
        }
    }

    private String getCellValue(Cell cell) {
        if (cell == null) return "";
        CellType type = cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                }
                double v = cell.getNumericCellValue();
                if (v == (long) v) yield String.valueOf((long) v);
                yield String.valueOf(v);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try { yield cell.getStringCellValue().trim(); }
                catch (Exception e) { yield cell.getCellFormula(); }
            }
            default -> "";
        };
    }

    private String truncate(String text) {
        if (StrUtil.isBlank(text)) return "";
        if (text.length() <= MAX_CHARS) return text;
        return text.substring(0, MAX_CHARS) + "\n... [内容已截断，原始长度: " + text.length() + "]";
    }
}
