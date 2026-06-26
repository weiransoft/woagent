package com.weiransoft.woagent.core.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.KnowledgeItem;
import com.weiransoft.woagent.core.repository.KnowledgeItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.*;
import java.util.Iterator;

// Apache POI for Word and Excel
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;

// PDFBox for PDF
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.Loader;

/**
 * 文档同步管理器
 * 自动将项目文档同步到知识库
 */
@Component
public class DocumentSyncManager implements DocumentChangeListener {

    private static final Logger log = LoggerFactory.getLogger(DocumentSyncManager.class);

    /**
     * 知识项仓储
     */
    private final KnowledgeItemRepository knowledgeItemRepository;

    /**
     * JSON 映射器
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 知识库ID映射（文件路径 -> 知识库ID）
     */
    private final Map<String, String> knowledgeBaseMapping = new HashMap<>();

    /**
     * 默认知识库ID
     */
    private String defaultKnowledgeBaseId = "project_docs";

    /**
     * 是否启用自动同步
     */
    private boolean autoSyncEnabled = true;

    /**
     * 同步延迟（毫秒），避免频繁同步
     */
    private long syncDelay = 1000;

    /**
     * 待同步的文档队列
     */
    private final Queue<DocumentChangeEvent> syncQueue = new LinkedList<>();

    /**
     * 同步线程
     */
    private Thread syncThread;

    /**
     * 是否正在运行
     */
    private volatile boolean running = false;

    /**
     * 构造方法，通过构造器注入依赖
     * @param knowledgeItemRepository 知识项仓储
     */
    public DocumentSyncManager(KnowledgeItemRepository knowledgeItemRepository) {
        this.knowledgeItemRepository = knowledgeItemRepository;
        startSyncThread();
    }

    /**
     * 设置默认知识库ID
     * 
     * @param knowledgeBaseId 知识库ID
     */
    public void setDefaultKnowledgeBaseId(String knowledgeBaseId) {
        this.defaultKnowledgeBaseId = knowledgeBaseId;
        log.info("设置默认知识库ID: {}", knowledgeBaseId);
    }

    /**
     * 设置是否启用自动同步
     * 
     * @param enabled 是否启用
     */
    public void setAutoSyncEnabled(boolean enabled) {
        this.autoSyncEnabled = enabled;
        log.info("自动同步: {}", enabled ? "启用" : "禁用");
    }

    /**
     * 设置同步延迟
     * 
     * @param delay 延迟（毫秒）
     */
    public void setSyncDelay(long delay) {
        this.syncDelay = Math.max(100, delay);
        log.info("设置同步延迟: {}ms", delay);
    }

    /**
     * 添加知识库映射
     * 
     * @param directoryPath 目录路径
     * @param knowledgeBaseId 知识库ID
     */
    public void addKnowledgeBaseMapping(String directoryPath, String knowledgeBaseId) {
        knowledgeBaseMapping.put(directoryPath, knowledgeBaseId);
        log.info("添加知识库映射: {} -> {}", directoryPath, knowledgeBaseId);
    }

    /**
     * 移除知识库映射
     * 
     * @param directoryPath 目录路径
     */
    public void removeKnowledgeBaseMapping(String directoryPath) {
        knowledgeBaseMapping.remove(directoryPath);
        log.info("移除知识库映射: {}", directoryPath);
    }

    /**
     * 文档变化事件处理
     * 
     * @param event 文档变化事件
     */
    @Override
    public void onDocumentChange(DocumentChangeEvent event) {
        if (!autoSyncEnabled) {
            log.debug("自动同步已禁用，忽略文档变化事件: {}", event.getFilePath());
            return;
        }

        // 将事件加入同步队列
        synchronized (syncQueue) {
            syncQueue.add(event);
            syncQueue.notifyAll();
        }

        log.info("文档变化事件已加入同步队列: {}, 事件类型: {}", 
            event.getFilePath(), event.getEventType());
    }

    /**
     * 启动同步线程
     */
    private void startSyncThread() {
        running = true;
        syncThread = new Thread(() -> {
            while (running) {
                DocumentChangeEvent event = null;
                
                // 从队列中获取事件
                synchronized (syncQueue) {
                    while (syncQueue.isEmpty() && running) {
                        try {
                            syncQueue.wait();
                        } catch (InterruptedException e) {
                            log.info("同步线程被中断");
                            break;
                        }
                    }
                    
                    if (!syncQueue.isEmpty()) {
                        event = syncQueue.poll();
                    }
                }

                // 处理事件
                if (event != null) {
                    try {
                        // 延迟同步，避免频繁操作
                        Thread.sleep(syncDelay);
                        
                        // 执行同步
                        syncDocument(event);
                        
                    } catch (InterruptedException e) {
                        log.info("同步线程被中断");
                        break;
                    } catch (Exception e) {
                        log.error("同步文档失败: {}, error: {}", 
                            event.getFilePath(), e.getMessage(), e);
                    }
                }
            }
            
            log.info("同步线程已停止");
        }, "DocumentSyncThread");
        
        syncThread.setDaemon(true);
        syncThread.start();
        
        log.info("文档同步线程已启动");
    }

    /**
     * 同步文档到知识库
     * 
     * @param event 文档变化事件
     */
    private void syncDocument(DocumentChangeEvent event) {
        String filePath = event.getFilePath();
        String eventType = event.getEventType();

        try {
            switch (eventType) {
                case "ENTRY_CREATE":
                case "ENTRY_MODIFY":
                    // 创建或更新知识项
                    createOrUpdateKnowledgeItem(filePath);
                    break;
                    
                case "ENTRY_DELETE":
                    // 删除知识项
                    deleteKnowledgeItem(filePath);
                    break;
                    
                default:
                    log.warn("未知的事件类型: {}", eventType);
                    break;
            }
            
            log.info("文档同步成功: {}, 事件类型: {}", filePath, eventType);
            
        } catch (Exception e) {
            log.error("文档同步失败: {}, 事件类型: {}, error: {}", 
                filePath, eventType, e.getMessage(), e);
        }
    }

    /**
     * 创建或更新知识项
     * 
     * @param filePath 文件路径
     */
    private void createOrUpdateKnowledgeItem(String filePath) {
        try {
            // 解析文档
            DocumentContent content = parseDocument(filePath);
            if (content == null) {
                log.warn("无法解析文档: {}", filePath);
                return;
            }

            // 查找是否已存在
            String sourceId = generateSourceId(filePath);
            List<KnowledgeItem> existingList = knowledgeItemRepository.findBySourceId(sourceId);

            // 获取知识库ID
            String knowledgeBaseId = getKnowledgeBaseId(filePath);

            if (!existingList.isEmpty()) {
                // 更新现有知识项
                KnowledgeItem item = existingList.get(0);
                item.setTitle(content.getTitle());
                item.setContent(content.getContent());
                item.setCategory(content.getCategory());
                item.setTags(String.join(",", content.getTags()));
                item.setUpdatedAt(Instant.now());
                
                knowledgeItemRepository.save(item);
                log.info("更新知识项: id={}, title={}", item.getId(), item.getTitle());
                
            } else {
                // 创建新知识项
                KnowledgeItem item = new KnowledgeItem();
                item.setWorkspaceId(knowledgeBaseId);
                item.setTitle(content.getTitle());
                item.setContent(content.getContent());
                item.setKnowledgeType("GENERAL");
                item.setCategory(content.getCategory());
                item.setTags(String.join(",", content.getTags()));
                item.setSource("DOCUMENT");
                item.setSourceUrl(filePath);
                item.setSourceId(sourceId);
                item.setPurpose("REFERENCE");
                item.setCreatedAt(Instant.now());
                item.setUpdatedAt(Instant.now());
                
                knowledgeItemRepository.save(item);
                log.info("创建知识项: id={}, title={}", item.getId(), item.getTitle());
            }
            
        } catch (Exception e) {
            log.error("创建或更新知识项失败: {}, error: {}", filePath, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 删除知识项
     * 
     * @param filePath 文件路径
     */
    private void deleteKnowledgeItem(String filePath) {
        try {
            String sourceId = generateSourceId(filePath);
            List<KnowledgeItem> existingList = knowledgeItemRepository.findBySourceId(sourceId);
            
            if (!existingList.isEmpty()) {
                KnowledgeItem item = existingList.get(0);
                knowledgeItemRepository.delete(item);
                log.info("删除知识项: id={}, title={}", item.getId(), item.getTitle());
            } else {
                log.warn("知识项不存在: {}", filePath);
            }
            
        } catch (Exception e) {
            log.error("删除知识项失败: {}, error: {}", filePath, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 解析文档
     * 
     * @param filePath 文件路径
     * @return 文档内容
     */
    private DocumentContent parseDocument(String filePath) {
        try {
            Path path = Paths.get(filePath);
            String fileName = path.getFileName().toString();
            String extension = getFileExtension(fileName).toLowerCase();

            switch (extension) {
                case "md":
                    return parseMarkdown(filePath);
                case "txt":
                    return parseText(filePath);
                case "json":
                    return parseJson(filePath);
                case "yaml":
                case "yml":
                    return parseYaml(filePath);
                case "xml":
                    return parseXml(filePath);
                case "properties":
                    return parseProperties(filePath);
                case "docx":
                    return parseWord(filePath);
                case "pdf":
                    return parsePdf(filePath);
                case "xlsx":
                    return parseExcel(filePath);
                default:
                    log.warn("不支持的文件格式: {}", extension);
                    return null;
            }
            
        } catch (Exception e) {
            log.error("解析文档失败: {}, error: {}", filePath, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 解析Markdown文档
     */
    private DocumentContent parseMarkdown(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        String title = extractTitleFromMarkdown(content);
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(title);
        doc.setContent(content);
        doc.setCategory("DOCUMENTATION");
        doc.setTags(Arrays.asList("markdown", "documentation"));
        
        return doc;
    }

    /**
     * 解析文本文档
     */
    private DocumentContent parseText(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(Paths.get(filePath).getFileName().toString());
        doc.setContent(content);
        doc.setCategory("TEXT");
        doc.setTags(Arrays.asList("text"));
        
        return doc;
    }

    /**
     * 解析JSON文档
     */
    private DocumentContent parseJson(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(Paths.get(filePath).getFileName().toString());
        doc.setContent(content);
        doc.setCategory("CONFIGURATION");
        doc.setTags(Arrays.asList("json", "configuration"));
        
        return doc;
    }

    /**
     * 解析YAML文档
     */
    private DocumentContent parseYaml(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(Paths.get(filePath).getFileName().toString());
        doc.setContent(content);
        doc.setCategory("CONFIGURATION");
        doc.setTags(Arrays.asList("yaml", "configuration"));
        
        return doc;
    }

    /**
     * 解析XML文档
     */
    private DocumentContent parseXml(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(Paths.get(filePath).getFileName().toString());
        doc.setContent(content);
        doc.setCategory("CONFIGURATION");
        doc.setTags(Arrays.asList("xml", "configuration"));
        
        return doc;
    }

    /**
     * 解析Properties文档
     */
    private DocumentContent parseProperties(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(Paths.get(filePath).getFileName().toString());
        doc.setContent(content);
        doc.setCategory("CONFIGURATION");
        doc.setTags(Arrays.asList("properties", "configuration"));
        
        return doc;
    }

    /**
     * 解析Word文档
     */
    private DocumentContent parseWord(String filePath) throws IOException {
        String title = Paths.get(filePath).getFileName().toString();
        StringBuilder content = new StringBuilder();
        
        try (FileInputStream fis = new FileInputStream(filePath);
             XWPFDocument document = new XWPFDocument(fis)) {
            
            // 提取文本内容
            List<XWPFParagraph> paragraphs = document.getParagraphs();
            for (XWPFParagraph paragraph : paragraphs) {
                content.append(paragraph.getText()).append("\n");
            }
            
            // 提取表格内容
            List<XWPFTable> tables = document.getTables();
            for (XWPFTable table : tables) {
                content.append("\n[表格]\n");
                List<XWPFTableRow> rows = table.getRows();
                for (XWPFTableRow row : rows) {
                    List<XWPFTableCell> cells = row.getTableCells();
                    for (int i = 0; i < cells.size(); i++) {
                        XWPFTableCell cell = cells.get(i);
                        content.append(cell.getText());
                        if (i < cells.size() - 1) {
                            content.append("\t");
                        }
                    }
                    content.append("\n");
                }
            }
        }
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(title);
        doc.setContent(content.toString());
        doc.setCategory("DOCUMENTATION");
        doc.setTags(Arrays.asList("word", "documentation"));
        
        return doc;
    }

    /**
     * 解析PDF文档
     */
    private DocumentContent parsePdf(String filePath) throws IOException {
        String title = Paths.get(filePath).getFileName().toString();
        StringBuilder content = new StringBuilder();
        
        try (PDDocument document = Loader.loadPDF(new File(filePath))) {
            PDFTextStripper stripper = new PDFTextStripper();
            content.append(stripper.getText(document));
        }
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(title);
        doc.setContent(content.toString());
        doc.setCategory("DOCUMENTATION");
        doc.setTags(Arrays.asList("pdf", "documentation"));
        
        return doc;
    }

    /**
     * 解析Excel文档
     */
    private DocumentContent parseExcel(String filePath) throws IOException {
        String title = Paths.get(filePath).getFileName().toString();
        StringBuilder content = new StringBuilder();
        
        try (FileInputStream fis = new FileInputStream(filePath);
             XSSFWorkbook workbook = new XSSFWorkbook(fis)) {
            
            // 遍历所有工作表
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                XSSFSheet sheet = workbook.getSheetAt(i);
                content.append("\n[工作表: " + sheet.getSheetName() + "]\n");
                
                // 遍历所有行
                Iterator<Row> rowIterator = sheet.iterator();
                while (rowIterator.hasNext()) {
                    Row row = rowIterator.next();
                    
                    // 遍历所有单元格
                    Iterator<Cell> cellIterator = row.cellIterator();
                    while (cellIterator.hasNext()) {
                        Cell cell = cellIterator.next();
                        content.append(getCellValue(cell));
                        if (cellIterator.hasNext()) {
                            content.append("\t");
                        }
                    }
                    content.append("\n");
                }
            }
        }
        
        DocumentContent doc = new DocumentContent();
        doc.setTitle(title);
        doc.setContent(content.toString());
        doc.setCategory("DATA");
        doc.setTags(Arrays.asList("excel", "data"));
        
        return doc;
    }
    
    /**
     * 获取单元格值
     */
    private String getCellValue(Cell cell) {
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                } else {
                    return String.valueOf(cell.getNumericCellValue());
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            case BLANK:
                return "";
            default:
                return "";
        }
    }

    /**
     * 从Markdown中提取标题
     */
    private String extractTitleFromMarkdown(String content) {
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.startsWith("#")) {
                return line.replaceFirst("#+\\s*", "").trim();
            }
        }
        return "Untitled";
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0 && dotIndex < fileName.length() - 1) {
            return fileName.substring(dotIndex + 1);
        }
        return "";
    }

    /**
     * 生成源ID
     */
    private String generateSourceId(String filePath) {
        return "doc_" + Math.abs(filePath.hashCode());
    }

    /**
     * 获取知识库ID
     */
    private String getKnowledgeBaseId(String filePath) {
        // 查找匹配的知识库映射
        for (Map.Entry<String, String> entry : knowledgeBaseMapping.entrySet()) {
            if (filePath.startsWith(entry.getKey())) {
                return entry.getValue();
            }
        }
        
        // 返回默认知识库ID
        return defaultKnowledgeBaseId;
    }

    /**
     * 手动触发文档同步
     * 
     * @param filePath 文件路径
     * @return 是否成功
     */
    public Mono<Boolean> syncDocumentManually(String filePath) {
        return Mono.fromCallable(() -> {
            DocumentChangeEvent event = new DocumentChangeEvent();
            event.setEventType("ENTRY_MODIFY");
            event.setFilePath(filePath);
            event.setFileName(Paths.get(filePath).getFileName().toString());
            event.setDirectoryPath(Paths.get(filePath).getParent().toString());
            event.setTimestamp(System.currentTimeMillis());
            
            syncDocument(event);
            return true;
        });
    }

    /**
     * 停止同步管理器
     */
    public void stop() {
        running = false;
        
        synchronized (syncQueue) {
            syncQueue.notifyAll();
        }
        
        try {
            if (syncThread != null) {
                syncThread.join(5000);
            }
        } catch (InterruptedException e) {
            log.error("停止同步线程失败: {}", e.getMessage(), e);
        }
        
        log.info("文档同步管理器已停止");
    }

    /**
     * 是否正在运行
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * 文档内容内部类
     */
    private static class DocumentContent {
        private String title;
        private String content;
        private String category;
        private List<String> tags;

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public List<String> getTags() {
            return tags;
        }

        public void setTags(List<String> tags) {
            this.tags = tags;
        }
        
        /**
         * 获取文本内容
         * @return 文本内容
         */
        public String getText() {
            return content;
        }
    }
}
