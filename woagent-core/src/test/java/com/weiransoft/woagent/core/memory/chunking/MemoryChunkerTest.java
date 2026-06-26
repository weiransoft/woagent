package com.weiransoft.woagent.core.memory.chunking;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MemoryChunkerTest extends AbstractCoreIntegrationTest {

    private MemoryChunker chunker;

    @BeforeEach
    public void setUp() {
        super.setUp();
        chunker = new MemoryChunker();
    }

    @Test
    @DisplayName("固定大小分块")
    void testChunk_FixedSize() {
        MemoryChunker.ChunkingConfig config = new MemoryChunker.ChunkingConfig();
        config.setChunkSize(5);
        config.setOverlap(0); // Explicitly set overlap to 0 for this test
        chunker.setConfig(config);

        String text = "123456789012";
        MemoryChunker.ChunkingResult result = chunker.chunk(text, MemoryChunker.ChunkingStrategy.FIXED_SIZE);

        assertNotNull(result);
        List<MemoryChunker.TextChunk> chunks = result.getChunks();
        assertEquals(3, chunks.size());
        assertEquals("12345", chunks.get(0).getContent());
        assertEquals("67890", chunks.get(1).getContent());
        assertEquals("12", chunks.get(2).getContent());
    }

    @Test
    @DisplayName("句子分块")
    void testChunk_Sentence() {
        String text = "Hello world. This is a test! Is it working?";
        MemoryChunker.ChunkingResult result = chunker.chunk(text, MemoryChunker.ChunkingStrategy.SENTENCE);

        assertNotNull(result);
        List<MemoryChunker.TextChunk> chunks = result.getChunks();
        assertEquals(3, chunks.size());
        assertEquals("Hello world.", chunks.get(0).getContent());
        assertEquals("This is a test!", chunks.get(1).getContent());
        assertEquals("Is it working?", chunks.get(2).getContent());
    }

    @Test
    @DisplayName("段落分块")
    void testChunk_Paragraph() {
        MemoryChunker.ChunkingConfig config = new MemoryChunker.ChunkingConfig();
        config.setDelimiter("\n\n");
        chunker.setConfig(config);

        String text = "Para 1.\n\nPara 2.\n\nPara 3.";
        MemoryChunker.ChunkingResult result = chunker.chunk(text, MemoryChunker.ChunkingStrategy.PARAGRAPH);

        assertNotNull(result);
        List<MemoryChunker.TextChunk> chunks = result.getChunks();
        assertEquals(3, chunks.size());
        assertEquals("Para 1.", chunks.get(0).getContent());
        assertEquals("Para 2.", chunks.get(1).getContent());
        assertEquals("Para 3.", chunks.get(2).getContent());
    }

    @Test
    @DisplayName("自定义分隔符分块")
    void testChunk_Delimiter() {
        MemoryChunker.ChunkingConfig config = new MemoryChunker.ChunkingConfig();
        config.setDelimiter("|");
        chunker.setConfig(config);

        String text = "A|B|C";
        MemoryChunker.ChunkingResult result = chunker.chunk(text, MemoryChunker.ChunkingStrategy.DELIMITER);

        assertNotNull(result);
        List<MemoryChunker.TextChunk> chunks = result.getChunks();
        assertEquals(3, chunks.size());
        assertEquals("A", chunks.get(0).getContent());
        assertEquals("B", chunks.get(1).getContent());
        assertEquals("C", chunks.get(2).getContent());
    }

    @Test
    @DisplayName("递归分块")
    void testChunk_Recursive() {
        MemoryChunker.ChunkingConfig config = new MemoryChunker.ChunkingConfig();
        config.setChunkSize(10);
        chunker.setConfig(config);

        // "First part. " (12 chars) -> split
        // "Second part." (12 chars) -> split
        String text = "First part. Second part.";
        MemoryChunker.ChunkingResult result = chunker.chunk(text, MemoryChunker.ChunkingStrategy.RECURSIVE);

        assertNotNull(result);
        List<MemoryChunker.TextChunk> chunks = result.getChunks();
        // The implementation splits at markers.
        // "First part. Second part."
        // markers: "\n\n", "\n", ". ", ", ", " "
        // Split point likely at ". " after "part"
        // "First part. " -> length 12 > 10. Split again?
        // "First part" + ". "
        
        // Let's verify expected chunks.
        // "First part. " -> split at " " (last marker) -> "First " (6), "part. " (6)
        // "Second part." -> split at " " -> "Second " (7), "part." (5)
        
        // Wait, logic:
        // recursiveChunk("First part. Second part.")
        // findBestSplitPoint
        // last marker ". " at index 10 (length 12) -> 10 + 2 = 12?
        // text.lastIndexOf(". ", 10) -> "First part. "
        // index of ". " is 10.
        // splitPoint = 10 + 2 = 12.
        // firstPart = "First part. " (len 12) -> recursiveChunk
        // secondPart = "Second part." (len 12) -> recursiveChunk
        
        // recursiveChunk("First part. ")
        // findBestSplitPoint(limit 10)
        // lastIndexOf(" ", 10) -> "First " (index 5).
        // splitPoint = 5 + 1 = 6.
        // firstPart = "First " (len 6) <= 10 -> ADD
        // secondPart = "part. " (len 6) <= 10 -> ADD
        
        // So we expect: "First ", "part. ", "Second ", "part."
        
        assertFalse(chunks.isEmpty());
        for (MemoryChunker.TextChunk chunk : chunks) {
            assertTrue(chunk.getContent().length() <= 10);
        }
    }

    @Test
    @DisplayName("空文本处理")
    void testChunk_Empty() {
        MemoryChunker.ChunkingResult result = chunker.chunk("", MemoryChunker.ChunkingStrategy.FIXED_SIZE);
        assertNotNull(result);
        assertTrue(result.getChunks().isEmpty());
    }

    @Test
    @DisplayName("Null文本处理")
    void testChunk_Null() {
        MemoryChunker.ChunkingResult result = chunker.chunk(null, MemoryChunker.ChunkingStrategy.FIXED_SIZE);
        assertNotNull(result);
        assertTrue(result.getChunks().isEmpty());
    }
}
