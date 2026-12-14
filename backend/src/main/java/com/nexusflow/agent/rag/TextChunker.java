package com.nexusflow.agent.rag;

import com.nexusflow.agent.config.NexusFlowProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 段落感知滑动窗口文本切分器（支持 Chunk Size 与 Overlap 重叠保留上下文）
 */
@Component
@RequiredArgsConstructor
public class TextChunker {

    private final NexusFlowProperties properties;

    public List<String> chunk(String text) {
        int chunkSize = Math.max(120, properties.getRag().getChunkSize());
        int overlap = Math.min(properties.getRag().getChunkOverlap(), chunkSize / 2);

        List<String> result = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return result;
        }

        String[] paragraphs = text.split("\n\\s*\n");
        StringBuilder current = new StringBuilder();

        for (String rawPara : paragraphs) {
            String para = rawPara.trim();
            if (para.isEmpty()) {
                continue;
            }
            if (para.length() > chunkSize) {
                if (!current.isEmpty()) {
                    result.add(current.toString().trim());
                    current.setLength(0);
                }
                int start = 0;
                while (start < para.length()) {
                    int end = Math.min(start + chunkSize, para.length());
                    result.add(para.substring(start, end).trim());
                    if (end >= para.length()) {
                        break;
                    }
                    start = Math.max(start + 1, end - overlap);
                }
                continue;
            }

            if (current.length() + para.length() + 2 > chunkSize && !current.isEmpty()) {
                String finished = current.toString().trim();
                result.add(finished);
                current.setLength(0);
                if (overlap > 0 && finished.length() > overlap) {
                    current.append(finished.substring(finished.length() - overlap)).append("\n");
                }
            }
            if (!current.isEmpty()) {
                current.append("\n\n");
            }
            current.append(para);
        }

        if (!current.isEmpty()) {
            result.add(current.toString().trim());
        }
        return result;
    }

    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Math.max(1, text.length() / 2);
    }
}
