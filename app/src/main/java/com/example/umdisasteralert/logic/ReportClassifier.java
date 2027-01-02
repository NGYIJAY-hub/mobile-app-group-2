package com.example.umdisasteralert.logic;

public class ReportClassifier {
    public enum Category { FLOODING, BLOCKED_DRAIN, LITTER, OTHER }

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

    public int estimateSeverity(String description) {
        String text = description.toLowerCase();
        if (text.contains("severe") || text.contains("urgent") || text.contains("dangerous")) return 3;
        if (text.contains("blocked") || text.contains("deep")) return 2;
        return 1;
    }

    public boolean isValidReport(String description, String location) {
        return description != null && description.trim().length() >= 5
                && location != null && !location.trim().isEmpty();
    }
}
