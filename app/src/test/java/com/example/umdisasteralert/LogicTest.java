package com.example.umdisasteralert;

import static org.junit.Assert.*;

import org.junit.Test;

import com.example.umdisasteralert.logic.*;

public class LogicTest {

    @Test
    public void floodRisk_levels() {
        FloodRiskService flood = new FloodRiskService();
        assertEquals(RiskLevel.SEVERE, flood.calculateRisk(45));
        assertEquals(RiskLevel.HIGH, flood.calculateRisk(30));
        assertEquals(RiskLevel.MEDIUM, flood.calculateRisk(12));
        assertEquals(RiskLevel.LOW, flood.calculateRisk(5));
    }

    @Test
    public void routeCheck_returnsWorstRisk() {
        FloodRiskService flood = new FloodRiskService();
        RouteSafetyChecker route = new RouteSafetyChecker(flood);
        assertEquals(RiskLevel.SEVERE, route.checkRoute("KK3", "DTC"));
    }

    @Test
    public void reportClassifier_detectsCategory() {
        ReportClassifier rc = new ReportClassifier();
        assertEquals(ReportClassifier.Category.FLOODING, rc.classify("Road flooded near gate"));
        assertEquals(ReportClassifier.Category.BLOCKED_DRAIN, rc.classify("The drain is clogged"));
        assertEquals(ReportClassifier.Category.LITTER, rc.classify("Lots of rubbish here"));
    }

    @Test
    public void authValidator_checksEmailAndPassword() {
        AuthValidator auth = new AuthValidator();
        assertTrue(auth.isValidUmEmail("ali@siswa.um.edu.my"));
        assertFalse(auth.isValidUmEmail("ali@gmail.com"));
        assertTrue(auth.isValidPassword("abc12345"));
        assertFalse(auth.isValidPassword("short1"));
    }

    @Test
    public void chatbot_repliesAboutFlood() {
        ChatbotService bot = new ChatbotService();
        assertTrue(bot.reply("What to do in a flood?").contains("low-lying"));
    }
}
