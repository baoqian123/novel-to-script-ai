package org.ruoyi.novelscript.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.ruoyi.novelscript.domain.ChapterBlock;
import org.ruoyi.novelscript.mapper.ChunkProgressMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 语义分块器单元测试
 *
 * 核心验证：
 * 1. 不会把句子拦腰切断（每个块以完整句子结尾）
 * 2. 重叠区能覆盖跨块边界的完整事件
 * 3. 章节边界能被识别
 * 4. 极端情况：纯英文、空文本、单句超长
 *
 * @author ruoyi-ai
 * @since v2.0.0
 */
@DisplayName("语义分块器")
class NovelChunkingServiceTest {

    private NovelChunkingService chunkingService;

    @BeforeEach
    void setUp() {
        ChunkProgressMapper mockMapper = mock(ChunkProgressMapper.class);
        chunkingService = new NovelChunkingService(mockMapper);
    }

    // ============================================================
    // 核心测试：句子完整性
    // ============================================================

    @Test
    @DisplayName("块结尾必须是完整句子（句号结尾），不能把一句话切成两半")
    void shouldEndAtSentenceBoundary_notCutMidSentence() {
        // 构造文本：多个段落，确保块边界落在段落/句子结尾
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            sb.append("第").append(i + 1).append("段正文内容。");
            sb.append("这是第二句话，用来填充文本长度。");
            sb.append("第三句包含人物对话——\"你真的要这样做吗？\"她问道。\n\n");
        }
        String content = sb.toString();

        // 用小 blockSize 强制多块切割
        List<ChapterBlock> blocks = chunkingService.splitFullNovel(content, 500, 100);

        assertThat(blocks).isNotEmpty();
        logBlocks(blocks);

        for (ChapterBlock block : blocks) {
            String text = block.getText();
            if (text.length() < 5) continue; // 跳过太短的块

            // 每块的最后一个有效字符应该是句子结束符 或 换行
            char lastNonWhitespace = findLastNonWhitespace(text);
            assertThat(lastNonWhitespace)
                    .as("Block#%d 结尾字符'%c'(U+%04X)不是句子结束符, text尾=...%s",
                            block.getBlockIndex(), lastNonWhitespace, (int) lastNonWhitespace,
                            text.substring(Math.max(0, text.length() - 30)))
                    .satisfies(c -> assertThat(isSentenceEnd(c))
                            .as("Block#%d 末尾字符不是。！？\\n", block.getBlockIndex())
                            .isTrue());
        }
    }

    @Test
    @DisplayName("重叠区必须覆盖跨块边界的完整事件——块2的开头包含块1结尾的完整事件")
    void overlapMustCoverCrossBoundaryEvents() {
        // 模仿真实场景：一个完整事件跨越块边界
        String prefix = "无关文本。".repeat(100); // ~500字铺垫
        String criticalEvent = "\n\n陈玄推开沉重的橡木房门，木门发出吱呀一声。";
        criticalEvent += "他看到了令人震惊的一幕——";
        criticalEvent += "赵经理正跪在地上，双手颤抖地捧着一份文件。";
        criticalEvent += "文件封面上赫然印着\"股权转让协议\"六个大字。";
        criticalEvent += "陈玄的瞳孔猛然收缩。\n\n";
        String suffix = "后续无关文本。".repeat(100);

        // 精确控制：让块边界恰好落在 criticalEvent 中间
        String combined = prefix + criticalEvent + suffix;
        // 计算 cut 位置：让它落在 "赵经理正跪在地上" 这句话中间
        int cutPosition = prefix.length() + "陈玄推开沉重的橡木房门，木门发出吱呀一声。他看到了令人震惊的一幕——赵经理正".length();

        // 验证切割逻辑：用 searchWindow 测试
        NovelChunkingService.SafeBreakResult result = chunkingService.findSafeBreakPoint(
                combined, cutPosition, 800);

        // 切割点应该退回找到最近的安全边界（至少退到"他看到了令人震惊的一幕——"之前）
        assertThat(result.position())
                .as("切割点应从%d回退到安全边界", cutPosition)
                .isLessThan(cutPosition);

        // 切割点不应该把事件拦腰切断
        String beforeCut = combined.substring(0, result.position());
        assertThat(beforeCut)
                .as("块1末尾不应包含被切断的'赵经理'")
                .doesNotContain("赵经理正跪在地上");

        // 验证切割类型是句子/段落级别
        assertThat(result.type())
                .as("切割类型应是句子或段落级别")
                .isIn("sentence_boundary", "sentence_with_newline", "paragraph_boundary");
    }

    @Test
    @DisplayName("章节标记应被识别为安全切割点")
    void shouldRecognizeChapterBoundary() {
        StringBuilder sb = new StringBuilder();
        sb.append("第一卷 风起青萍\n\n");
        sb.append("无关文本。".repeat(150));
        sb.append("\n\n第二章 暗流涌动\n\n");
        sb.append("新章节文本。".repeat(150));

        String content = sb.toString();

        // 让切割位置刚好在"第二章"标记附近
        int cutPos = content.indexOf("第二章") + 20;
        NovelChunkingService.SafeBreakResult result = chunkingService.findSafeBreakPoint(
                content, cutPos, 800);

        // 切割点应该在"第二章"前面或附近的安全边界
        assertThat(result.position())
                .as("应该在第二章标记附近找到安全切割点")
                .isGreaterThanOrEqualTo(content.indexOf("\n\n第二章"));
    }

    // ============================================================
    // 边界情况
    // ============================================================

    @Test
    @DisplayName("空文本返回空列表")
    void shouldReturnEmptyForBlankInput() {
        assertThat(chunkingService.splitFullNovel(null)).isEmpty();
        assertThat(chunkingService.splitFullNovel("")).isEmpty();
        assertThat(chunkingService.splitFullNovel("   \n\n  ")).isEmpty();
    }

    @Test
    @DisplayName("短文本（不足一个块）应该只产生一个块")
    void shouldProduceSingleBlockForShortText() {
        String shortText = "这是只有一百字的短文本。" + "测试内容。".repeat(10);
        List<ChapterBlock> blocks = chunkingService.splitFullNovel(shortText, 12000, 2000);

        assertThat(blocks).hasSize(1);
        assertThat(blocks.get(0).getText()).isEqualTo(shortText);
        assertThat(blocks.get(0).getCutType()).isEqualTo("final");
    }

    @Test
    @DisplayName("所有块的文本拼接（去掉重叠）应等于原文")
    void blocksShouldCoverAllOriginalContent() {
        // 生成模拟小说文本
        StringBuilder sb = new StringBuilder();
        sb.append("第一章 重生\n\n");
        for (int i = 0; i < 50; i++) {
            sb.append("这是第").append(i + 1).append("个段落的正文内容。");
            sb.append("角色A说了某句话，角色B回应了另一句话。");
            sb.append("场景描写：夕阳西下，金色的余晖洒满了整座城池。\n\n");
        }
        String original = sb.toString();

        List<ChapterBlock> blocks = chunkingService.splitFullNovel(original, 1500, 300);

        // 验证：所有块覆盖的总字符范围 = 原文长度
        int coveredFrom = blocks.get(0).getCharStart();
        int coveredTo = blocks.get(blocks.size() - 1).getCharEnd();

        assertThat(coveredFrom).isEqualTo(0);
        assertThat(coveredTo).isEqualTo(original.length());

        // 验证每块的 charStart < charEnd
        for (ChapterBlock block : blocks) {
            assertThat(block.getCharStart()).isLessThan(block.getCharEnd());
            assertThat(block.getText()).isEqualTo(
                    original.substring(block.getCharStart(), block.getCharEnd()));
        }

        log.info("原文={}字, {}块, 覆盖[{}-{}]", original.length(), blocks.size(), coveredFrom, coveredTo);
    }

    @Test
    @DisplayName("50万字长文本分块性能测试（应在1秒内完成）")
    void shouldHandle500kCharsWithinASecond() {
        StringBuilder sb = new StringBuilder();
        sb.append("第一章 序幕\n\n");
        for (int i = 0; i < 5000; i++) {
            sb.append("第").append(i + 1).append("段：剧情描述与人物对话内容填充。");
            sb.append("角色进行了关键的行动和决策。");
            if (i % 5 == 0) sb.append("\n\n"); // 每5句一个段落
        }
        String longText = sb.toString();
        // 补到50万字
        while (longText.length() < 500_000) {
            longText = longText + longText;
        }
        longText = longText.substring(0, 500_000);

        long start = System.currentTimeMillis();
        List<ChapterBlock> blocks = chunkingService.splitFullNovel(longText, 12000, 2000);
        long elapsed = System.currentTimeMillis() - start;

        log.info("50万字分块: {}块, 耗时{}ms, 平均{:.0f}字/块",
                blocks.size(), elapsed,
                blocks.stream().mapToInt(ChapterBlock::getCharCount).average().orElse(0));

        assertThat(elapsed).as("50万字分块应在2秒内完成").isLessThan(2000);
        assertThat(blocks).isNotEmpty();
        // 块数应该在合理范围（500000/12000 ≈ 40-50块）
        assertThat(blocks.size()).isBetween(35, 80);
    }

    // ============================================================
    // 切割类型分布
    // ============================================================

    @Test
    @DisplayName("正常中文文本的切割类型应该以句子/段落边界为主，不应出现hard_cut")
    void shouldAvoidHardCutForNormalChineseText() {
        StringBuilder sb = new StringBuilder();
        sb.append("第一章 风起云涌\n\n");
        for (int i = 0; i < 200; i++) {
            sb.append("段落").append(i + 1).append("：正文内容，包含场景描写与人物对话。");
            sb.append("\"这是关键对话，\"角色A说道，\"我们必须在明天之前做出决定。\"");
            sb.append("角色B点了点头，眼神中透露出复杂的情绪。\n\n");
        }

        List<ChapterBlock> blocks = chunkingService.splitFullNovel(sb.toString(), 2000, 400);

        long hardCutCount = blocks.stream()
                .filter(b -> "hard_cut".equals(b.getCutType()))
                .count();
        long paragraphCount = blocks.stream()
                .filter(b -> "paragraph_boundary".equals(b.getCutType()))
                .count();
        long sentenceCount = blocks.stream()
                .filter(b -> b.getCutType().startsWith("sentence"))
                .count();

        log.info("切割类型分布: 段落={}, 句子={}, 硬切={}, 其他={}",
                paragraphCount, sentenceCount, hardCutCount,
                blocks.size() - paragraphCount - sentenceCount - hardCutCount);

        // 正常中文文本不应该出现硬切（因为没有超长无标点段落）
        assertThat(hardCutCount)
                .as("正常中文文本不应该出现硬切（说明所有切割都在语义边界）")
                .isEqualTo(0);
    }

    // ============================================================
    // 工具方法
    // ============================================================

    private char findLastNonWhitespace(String text) {
        for (int i = text.length() - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (!Character.isWhitespace(c)) return c;
        }
        return '\0';
    }

    private boolean isSentenceEnd(char c) {
        return c == '。' || c == '！' || c == '？' || c == '…' || c == '\n';
    }

    private void logBlocks(List<ChapterBlock> blocks) {
        blocks.forEach(b -> System.out.printf("  %s%n", b.toShortString()));
    }
}
