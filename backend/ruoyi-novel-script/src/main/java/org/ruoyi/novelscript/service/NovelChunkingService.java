package org.ruoyi.novelscript.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.domain.ChapterBlock;
import org.ruoyi.novelscript.domain.ChunkProgress;
import org.ruoyi.novelscript.mapper.ChunkProgressMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 语义分块器 — 长文本三层分片架构的第一层
 *
 * 核心职责：
 * 1. 将百万字整本小说切分成互不割裂的文本块
 * 2. 块间保留语义级重叠（段落边界而非字符数硬切）
 * 3. 进度持久化，支持断点续传
 *
 * 切割优先级：段落结尾(\n\n) > 句子结尾(。！？) > 章节标记(第X章) > 兜底硬切
 *
 * @author ruoyi-ai
 * @since v2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NovelChunkingService {

    private final ChunkProgressMapper progressMapper;

    /** 目标块大小（汉字数），可在 application.yml 中覆盖 */
    private static final int DEFAULT_BLOCK_SIZE = 12000;

    /** 块间最小重叠字数 */
    private static final int DEFAULT_OVERLAP = 2000;

    /** 寻找安全切割点时向后/向前搜索的最大字数 */
    private static final int SEARCH_WINDOW = 800;

    // ============================================================
    // 公开 API
    // ============================================================

    /**
     * 将全文切分为语义完整的文本块列表
     *
     * @param fullContent 整本小说全文本
     * @return 有序的分块列表
     */
    public List<ChapterBlock> splitFullNovel(String fullContent) {
        return splitFullNovel(fullContent, DEFAULT_BLOCK_SIZE, DEFAULT_OVERLAP);
    }

    /**
     * @param fullContent 全文
     * @param blockSize   目标块大小（汉字数）
     * @param overlap     块间最小重叠字数
     */
    public List<ChapterBlock> splitFullNovel(String fullContent, int blockSize, int overlap) {
        if (fullContent == null || fullContent.isBlank()) {
            return List.of();
        }

        int totalLength = fullContent.length();
        log.info("[Chunking] 开始分块: 总长度={}, blockSize={}, overlap={}", totalLength, blockSize, overlap);

        List<ChapterBlock> blocks = new ArrayList<>();
        int cursor = 0;
        int blockIndex = 0;

        while (cursor < totalLength) {
            // 1. 计算原始切割位置
            int rawEnd = Math.min(cursor + blockSize, totalLength);

            // 2. 找安全切割点（语义边界）
            int safeEnd;
            String cutType;
            if (rawEnd >= totalLength) {
                // 最后一块，直接取到末尾
                safeEnd = totalLength;
                cutType = "final";
            } else {
                SafeBreakResult breakResult = findSafeBreakPoint(fullContent, rawEnd, SEARCH_WINDOW);
                safeEnd = breakResult.position;
                cutType = breakResult.type;
            }

            // 3. 提取本块文本
            String blockText = fullContent.substring(cursor, safeEnd);
            int charCount = countChineseChars(blockText);

            ChapterBlock block = ChapterBlock.builder()
                    .blockIndex(blockIndex)
                    .charStart(cursor)
                    .charEnd(safeEnd)
                    .text(blockText)
                    .charCount(charCount)
                    .cutType(cutType)
                    .build();
            blocks.add(block);

            log.debug("[Chunking] Block#{}: [{}-{}] {}字 cut={} preview={}",
                    blockIndex, cursor, safeEnd, charCount, cutType,
                    blockText.substring(0, Math.min(50, blockText.length())).replace("\n", " "));

            // 4. 计算下一块的起始位置（重叠区起点也做语义边界修正）
            if (safeEnd >= totalLength) {
                break;
            }
            int overlapStart = Math.max(cursor, safeEnd - overlap);
            int safeOverlapStart = findSafeBreakPointForward(fullContent, overlapStart, SEARCH_WINDOW / 2);
            cursor = safeOverlapStart;
            blockIndex++;
        }

        log.info("[Chunking] 分块完成: 共{}块, 平均{:.0f}字/块",
                blocks.size(),
                blocks.stream().mapToInt(ChapterBlock::getCharCount).average().orElse(0));
        return blocks;
    }

    // ============================================================
    // 核心算法：安全切割点查找
    // ============================================================

    /**
     * 在 rawEnd 附近（向左搜索最多 searchWindow 字）找最佳切割点。
     *
     * 优先级：
     *   1. 段落结尾 (\n\n) — 最高优先级，保证上下两段完整
     *   2. 章节/卷标记 — ("第X章"、"第X卷"、"Chapter"前的空行)
     *   3. 句子结尾 (。！？) — 保证完整句子
     *   4. 半句结尾 (；，) — 折中方案
     *   5. 任意换行 (\n) — 比硬切好
     *   6. 兜底硬切 — 返回 rawEnd
     *
     * @param text         全文
     * @param rawEnd       原始切割位置
     * @param searchWindow 向左搜索的最大距离
     * @return (安全切割位置, 切割类型)
     */
    SafeBreakResult findSafeBreakPoint(String text, int rawEnd, int searchWindow) {
        int searchStart = Math.max(0, rawEnd - searchWindow);
        String window = text.substring(searchStart, Math.min(text.length(), rawEnd + 200));
        int relativeTarget = rawEnd - searchStart; // window 中的目标位置

        // Priority 1: 段落结尾（两个连续换行）
        for (int i = relativeTarget; i >= 0; i--) {
            if (i + 1 < window.length()
                    && window.charAt(i) == '\n'
                    && window.charAt(i + 1) == '\n') {
                // 跳过连续的空行，取最后一个
                int end = i + 2;
                while (end < window.length() && window.charAt(end) == '\n') end++;
                return new SafeBreakResult(searchStart + end, "paragraph_boundary");
            }
        }

        // Priority 2: 章节标记前的空行（"第X章" 或 "第X卷" 前面）
        for (int i = relativeTarget; i >= Math.max(0, relativeTarget - 300); i--) {
            String ahead = window.substring(i, Math.min(i + 10, window.length()));
            if (ahead.startsWith("\n\n第") || ahead.startsWith("\n第")) {
                return new SafeBreakResult(searchStart + i, "chapter_boundary");
            }
        }

        // Priority 3: 句子结尾
        for (int i = relativeTarget; i >= 0; i--) {
            char c = window.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '…') {
                // 句子结尾后紧跟换行 > 直接下一句
                if (i + 1 < window.length() && window.charAt(i + 1) == '\n') {
                    return new SafeBreakResult(searchStart + i + 2, "sentence_with_newline");
                }
                return new SafeBreakResult(searchStart + i + 1, "sentence_boundary");
            }
        }

        // Priority 4: 半句结尾
        for (int i = relativeTarget; i >= 0; i--) {
            char c = window.charAt(i);
            if (c == '；' || c == '，' || c == '」' || c == '"' || c == '"' || c == '：') {
                return new SafeBreakResult(searchStart + i + 1, "clause_boundary");
            }
        }

        // Priority 5: 任意换行
        for (int i = relativeTarget; i >= 0; i--) {
            if (window.charAt(i) == '\n') {
                return new SafeBreakResult(searchStart + i + 1, "newline_boundary");
            }
        }

        // Priority 6: 兜底硬切（确保不丢数据）
        log.warn("[Chunking] 未找到安全切割点, 使用硬切位置={}", rawEnd);
        return new SafeBreakResult(rawEnd, "hard_cut");
    }

    /**
     * 向前（文本前进方向）找安全切割点，用于确定重叠区的起始位置。
     * 保证下一块的开头是完整段落。
     */
    int findSafeBreakPointForward(String text, int from, int searchWindow) {
        int searchEnd = Math.min(text.length(), from + searchWindow);
        String window = text.substring(from, searchEnd);

        // 找最近的段落开头（\n\n后的位置）
        int paragraphStart = window.indexOf("\n\n");
        if (paragraphStart >= 0 && paragraphStart < 300) {
            return from + paragraphStart + 2;
        }

        // 找最近的句子开头
        for (int i = 0; i < window.length() - 1; i++) {
            char c = window.charAt(i);
            if (c == '。' || c == '！' || c == '？') {
                if (i + 1 < window.length() && window.charAt(i + 1) == '\n') {
                    return from + i + 2;
                }
                return from + i + 1;
            }
        }

        // 兜底：原位置
        return from;
    }

    // ============================================================
    // 进度持久化（断点续传）
    // ============================================================

    /**
     * 初始化分块进度记录
     */
    public ChunkProgress initProgress(Long projectId, int totalBlocks, int totalCharCount) {
        ChunkProgress progress = new ChunkProgress();
        progress.setProjectId(projectId);
        progress.setTotalBlocks(totalBlocks);
        progress.setCompletedBlockIndex(-1);
        progress.setTotalCharCount(totalCharCount);
        progress.setProcessedCharCount(0);
        progress.setStatus("processing");
        progress.setStage("chunking");
        progress.setCreateTime(LocalDateTime.now());
        progressMapper.insert(progress);
        log.info("[Chunking] 进度已初始化: projectId={}, totalBlocks={}, totalChars={}",
                projectId, totalBlocks, totalCharCount);
        return progress;
    }

    /**
     * 标记一个块处理完成
     */
    public void markBlockCompleted(Long progressId, int blockIndex, int blockCharCount) {
        ChunkProgress progress = progressMapper.selectById(progressId);
        if (progress != null) {
            progress.setCompletedBlockIndex(blockIndex);
            progress.setProcessedCharCount(
                    progress.getProcessedCharCount() != null
                            ? progress.getProcessedCharCount() + blockCharCount
                            : blockCharCount
            );
            progress.setUpdateTime(LocalDateTime.now());
            progressMapper.updateById(progress);
        }
    }

    /**
     * 标记全部完成
     */
    public void markAllCompleted(Long progressId) {
        ChunkProgress progress = progressMapper.selectById(progressId);
        if (progress != null) {
            progress.setStatus("completed");
            progress.setStage("chunking");
            progress.setCompletedBlockIndex(progress.getTotalBlocks() - 1);
            progress.setUpdateTime(LocalDateTime.now());
            progressMapper.updateById(progress);
            log.info("[Chunking] 分块全部完成: progressId={}", progressId);
        }
    }

    /**
     * 标记失败
     */
    public void markFailed(Long progressId, String errorMsg) {
        progressMapper.markFailed(progressId, errorMsg);
        log.error("[Chunking] 分块失败: progressId={}, error={}", progressId, errorMsg);
    }

    /**
     * 获取上次未完成的分块进度（用于断点恢复）
     *
     * @return null 表示没有未完成的进度（可以全新开始）
     */
    public ChunkProgress getResumableProgress(Long projectId) {
        ChunkProgress progress = progressMapper.selectProcessingByProjectId(projectId);
        if (progress == null) {
            // 也查一下最新的一条，看是否是 pending 状态
            progress = progressMapper.selectLatestByProjectId(projectId);
            if (progress != null && ("processing".equals(progress.getStatus())
                    || "pending".equals(progress.getStatus()))) {
                return progress;
            }
            return null;
        }
        log.info("[Chunking] 发现可续传进度: projectId={}, completedBlock={}/{}",
                projectId, progress.getCompletedBlockIndex(), progress.getTotalBlocks());
        return progress;
    }

    /**
     * 是否可以断点续传
     */
    public boolean canResume(Long projectId) {
        ChunkProgress progress = getResumableProgress(projectId);
        return progress != null
                && progress.getCompletedBlockIndex() >= 0
                && progress.getCompletedBlockIndex() < progress.getTotalBlocks() - 1;
    }

    // ============================================================
    // 工具方法
    // ============================================================

    /**
     * 统计中文字符数（CJK统一汉字 + 扩展区）
     */
    public static int countChineseChars(String text) {
        if (text == null || text.isEmpty()) return 0;
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 0x4E00 && c <= 0x9FFF)      // CJK统一汉字
                    || (c >= 0x3400 && c <= 0x4DBF)   // CJK扩展A
                    || (c >= 0xF900 && c <= 0xFAFF)   // CJK兼容汉字
                    || (c >= 0x20000 && c <= 0x2FFFF) // 补充平面（需要surrogate pair但简单计数记两次也可以）
            ) {
                count++;
            }
        }
        return count;
    }

    /**
     * 安全切割点查找结果
     */
    record SafeBreakResult(int position, String type) {
    }
}
