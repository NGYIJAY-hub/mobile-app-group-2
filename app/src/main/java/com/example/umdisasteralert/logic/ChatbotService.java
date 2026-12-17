package com.example.umdisasteralert.logic;

public class ChatbotService {
    public String reply(String question) {
        String q = question.toLowerCase();
        if (q.contains("flood")) {
            return "During a flood: avoid low-lying roads, never drive through water, "
                    + "and check the Alerts page for updates.";
        }
        if (q.contains("recycle")) {
            return "Sort plastic, paper and glass into the correct bins. "
                    + "Glass bins are limited, so check the map.";
        }
        if (q.contains("route") || q.contains("road")) {
            return "Use the Route Check page to see flood risk on your path.";
        }
        return "Sorry, I can only answer about floods, recycling and routes for now.";
    }

    // AI 免责说明（受访者建议）
    public String getAiDisclaimer() {
        return "This assistant is AI-generated. Flood alerts come from official data sources, "
                + "not from the AI.";
    }
}
