package com.example.umdisasteralert.logic;

import java.util.HashMap;
import java.util.Map;

public class FloodRiskService {

    // 假数据：各区域当前降雨量 (mm/小时)，以后由数据库/天气 API 提供
    private final Map<String, Double> rainfallByZone = new HashMap<>();

    public FloodRiskService() {
        rainfallByZone.put("Main Gate", 45.0);
        rainfallByZone.put("DTC", 30.0);
        rainfallByZone.put("Faculty of Law", 12.0);
        rainfallByZone.put("KK3", 5.0);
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
