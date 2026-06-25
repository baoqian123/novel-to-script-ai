package org.ruoyi.novelscript.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文本分块 — 语义切割后的单个文本块
 *
 * 用于整本小说分批处理的第一层（原文分块器）。
 * 不是数据库实体，是内存中流转的数据对象。
 *
 * @author ruoyi-ai
 * @since v2.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChapterBlock {

    /** 块序号（从0开始） */
    private int blockIndex;

    /** 在原文本中的起始字符位置 */
    private int charStart;

    /** 在原文本中的结束字符位置 */
    private int charEnd;

    /** 本块文本内容 */
    private String text;

    /** 本块字数 */
    private int charCount;

    /** 切割类型：paragraph_boundary(段落结尾) / sentence_boundary(句子结尾) / hard_cut(兜底硬切) */
    private String cutType;

    // ===== 便捷方法 =====

    public boolean isFirstBlock() {
        return blockIndex == 0;
    }

    public boolean isLastBlock(int totalBlocks) {
        return blockIndex == totalBlocks - 1;
    }

    public String toShortString() {
        return String.format("Block#%d [%d-%d] %d字 cut=%s preview=%.40s...",
                blockIndex, charStart, charEnd, charCount, cutType,
                text != null ? text.substring(0, Math.min(40, text.length())).replace("\n", " ") : "");
    }
}
