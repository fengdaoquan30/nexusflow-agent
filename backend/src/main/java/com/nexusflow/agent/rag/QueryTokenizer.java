package com.nexusflow.agent.rag;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量中英文混合查询分词器（用于混合检索的关键词召回路）：
 * - 精准保留英文专有名词/缩写/配置项（如 HNSW、SSRF、pgvector、maxIterations）
 * - 对中文短语按停用词切分并抽取核心 2~4 字词项，解决 PostgreSQL 默认 english 分词不支持中文的问题
 */
@Component
public class QueryTokenizer {

    private static final Pattern EN_TERM = Pattern.compile("[A-Za-z0-9_./-]{2,}");
    private static final Pattern CJK_SEQ = Pattern.compile("[\\u4e00-\\u9fff]{2,}");

    private static final Set<String> EN_STOPWORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "how", "what", "why"
    );

    private static final Set<String> ZH_STOPWORDS = Set.of(
            "如何", "怎么", "什么", "为什么", "是否", "可以", "请问", "帮我", "一下", "进行", "实现",
            "设计", "我们", "你们", "他们", "以及", "关于", "或者", "并且", "已经", "就是", "没有", "一个"
    );

    public List<String> extractTerms(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        Set<String> terms = new LinkedHashSet<>();

        // 1. 英文专有名词与标识符（优先保留，命中权重极高）
        Matcher enMatcher = EN_TERM.matcher(query);
        while (enMatcher.find()) {
            String raw = enMatcher.group().trim();
            String lower = raw.toLowerCase(Locale.ROOT);
            if (!EN_STOPWORDS.contains(lower) && raw.length() >= 2) {
                terms.add(raw);
            }
        }

        // 2. 中文连续片段提取核心 2 字与 3 字词项
        String cleaned = query.replaceAll("[的了吗呢吧啊哦呀是和与在把被对从向将给让使，。？！、；：“”（）()《》\\[\\]]+", " ");
        Matcher zhMatcher = CJK_SEQ.matcher(cleaned);
        while (zhMatcher.find()) {
            String seg = zhMatcher.group().trim();
            if (seg.length() <= 4) {
                if (!ZH_STOPWORDS.contains(seg)) {
                    terms.add(seg);
                }
                if (seg.length() == 4) {
                    addIfMeaningful(terms, seg.substring(0, 2));
                    addIfMeaningful(terms, seg.substring(2, 4));
                }
            } else {
                for (int i = 0; i <= seg.length() - 2; i += 2) {
                    addIfMeaningful(terms, seg.substring(i, i + 2));
                }
                if (seg.length() >= 3) {
                    addIfMeaningful(terms, seg.substring(0, 3));
                }
            }
        }

        // 兜底：若去停用词后为空，直接保留原去空格查询
        if (terms.isEmpty()) {
            terms.add(query.trim());
        }

        List<String> list = new ArrayList<>(terms);
        return list.size() > 12 ? list.subList(0, 12) : list;
    }

    private void addIfMeaningful(Set<String> terms, String candidate) {
        if (candidate != null && candidate.length() >= 2 && !ZH_STOPWORDS.contains(candidate)) {
            terms.add(candidate);
        }
    }
}
