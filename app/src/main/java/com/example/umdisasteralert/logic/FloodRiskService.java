package com.example.umdisasteralert.logic;

import java.util.HashMap;
import java.util.Map;

public class FloodRiskService {

    // 假数据：各区域当前降雨量 (mm/小时)，以后由数据库/天气 API 提供
    private final Map<String, Double> rainfallByZone = new HashMap<>();

    public FloodRiskService() {
        rainfallByZone.put("Main Gate", 45.0);
        rainfallByZone.put("DTC", 30.0);
        rainfallByZone.put("Chancellery Building", 10.0);
        rainfallByZone.put("Perdana Siswa Complex (KPS)", 15.0);
        rainfallByZone.put("Varsity Lake (Tasik Varsiti)", 32.0);
        rainfallByZone.put("UM Sports Complex", 18.0);
        rainfallByZone.put("UM Central Library", 12.0);
        rainfallByZone.put("Rimba Ilmu Botanical Garden", 8.0);
        rainfallByZone.put("UM Medical Centre (UMMC/PPUM)", 14.0);
        rainfallByZone.put("Student Health Clinic (PKU)", 11.0);
        rainfallByZone.put("UM Security Office", 9.0);
        rainfallByZone.put("Faculty of Law", 12.0);
        rainfallByZone.put("KK3", 5.0);

        // Faculties
        rainfallByZone.put("Faculty of Arts and Social Sciences", 8.0);
        rainfallByZone.put("Faculty of Built Environment", 15.0);
        rainfallByZone.put("Faculty of Business and Economics", 10.0);
        rainfallByZone.put("Faculty of Computer Science & Information Technology (FSKTM)", 28.0);
        rainfallByZone.put("Faculty of Creative Arts", 14.0);
        rainfallByZone.put("Faculty of Dentistry", 11.0);
        rainfallByZone.put("Faculty of Education", 9.0);
        rainfallByZone.put("Faculty of Engineering", 35.0);
        rainfallByZone.put("Faculty of Languages and Linguistics", 7.0);
        rainfallByZone.put("Faculty of Medicine", 12.0);
        rainfallByZone.put("Faculty of Pharmacy", 10.0);
        rainfallByZone.put("Faculty of Science", 22.0);
        rainfallByZone.put("Faculty of Sports and Exercise Sciences", 18.0);

        // Residential Colleges (KK1 - KK12)
        rainfallByZone.put("KK1 Tuanku Abdul Rahman", 15.0);
        rainfallByZone.put("KK2 Tuanku Bahiyah", 12.0);
        rainfallByZone.put("KK4 Bestari", 20.0);
        rainfallByZone.put("KK5 Dayasari", 22.0);
        rainfallByZone.put("KK6 Ibnu Sina", 10.0);
        rainfallByZone.put("KK7 Za'ba", 18.0);
        rainfallByZone.put("KK8 Kinabalu", 25.0);
        rainfallByZone.put("KK9 Tun Syed Zahiruddin", 14.0);
        rainfallByZone.put("KK10 Tun Ahmad Zaidi", 16.0);
        rainfallByZone.put("KK11 Ungku Aziz", 8.0);
        rainfallByZone.put("KK12 Raja Dr. Nazrin Shah", 24.0);
    }

    // 根据降雨量判断风险等级
    public RiskLevel calculateRisk(double rainfallMmPerHour) {
        if (rainfallMmPerHour >= 40) return RiskLevel.SEVERE;
        if (rainfallMmPerHour >= 25) return RiskLevel.HIGH;
        if (rainfallMmPerHour >= 10) return RiskLevel.MEDIUM;
        return RiskLevel.LOW;
    }

    // 查询某个区域的风险
    public RiskLevel getRiskForZone(String zone) {
        Double rain = rainfallByZone.get(zone);
        if (rain == null) return RiskLevel.LOW;
        return calculateRisk(rain);
    }

    // 所有区域的风险
    public Map<String, RiskLevel> getAllZoneRisks() {
        Map<String, RiskLevel> result = new HashMap<>();
        for (String zone : rainfallByZone.keySet()) {
            result.put(zone, getRiskForZone(zone));
        }
        return result;
    }

    // 是否需要发警报
    public boolean shouldSendAlert(RiskLevel level) {
        return level == RiskLevel.HIGH || level == RiskLevel.SEVERE;
    }

    // 生成警报文字，带数据来源（受访者要求标注来源）
    public String buildAlertMessage(String zone, RiskLevel level) {
        return "Flood risk " + level + " at " + zone
                + ". Source: MET Malaysia (simulated data).";
    }
}
