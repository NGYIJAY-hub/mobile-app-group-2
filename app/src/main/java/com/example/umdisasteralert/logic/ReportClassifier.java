package com.example.umdisasteralert.logic;

public class ReportClassifier {
    public enum Category { FLOODING, BLOCKED_DRAIN, LITTER, OTHER }

    // 先用关键词判断；以后替换成真正的 AI（图像识别或文字分类）
    public Category classify(String description) {
        String text = description.toLowerCase();
        if (text.contains("flood") || text.contains("water") || text.contains("banjir")) {
            return Category.FLOODING;
        }
        if (text.contains("drain") || text.contains("clog") || text.contains("longkang")) {
            return Category.BLOCKED_DRAIN;
        }
        if (text.contains("trash") || text.contains("litter") || text.contains("rubbish")
                || text.contains("sampah")) {
            return Category.LITTER;
        }
        return Category.OTHER;
    }

    // 严重程度 1-3
    public int estimateSeverity(String description) {
        String text = description.toLowerCase();
        if (text.contains("severe") || text.contains("urgent") || text.contains("dangerous")) return 3;
        if (text.contains("blocked") || text.contains("deep")) return 2;
        return 1;
    }

    // 输入验证
    public boolean isValidReport(String description, String location) {
        return description != null && description.trim().length() >= 5
                && location != null && !location.trim().isEmpty();
    }
}
