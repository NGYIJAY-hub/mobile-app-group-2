package com.example.umdisasteralert.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RouteSafetyChecker {

    private final FloodRiskService floodService;

    public RouteSafetyChecker(FloodRiskService floodService) {
        this.floodService = floodService;
    }

    // 假路线：以后可换成真实地图数据
    public List<String> getZonesOnRoute(String from, String to) {
        return Arrays.asList("Main Gate", "DTC", "Faculty of Law");
    }

    // 返回路线中风险最高的等级
    public RiskLevel checkRoute(String from, String to) {
        RiskLevel worst = RiskLevel.LOW;
        for (String zone : getZonesOnRoute(from, to)) {
            RiskLevel r = floodService.getRiskForZone(zone);
            if (r.ordinal() > worst.ordinal()) worst = r;
        }
        return worst;
    }

    // 找出高风险路段
    public List<String> getDangerousZones(String from, String to) {
        List<String> danger = new ArrayList<>();
        for (String zone : getZonesOnRoute(from, to)) {
            RiskLevel r = floodService.getRiskForZone(zone);
            if (r == RiskLevel.HIGH || r == RiskLevel.SEVERE) danger.add(zone);
        }
        return danger;
    }

    // 给出建议
    public String getAdvice(RiskLevel level) {
        switch (level) {
            case SEVERE: return "Avoid this route. Wait for the water to subside.";
            case HIGH:   return "Route is risky. Consider an alternative or wait 30 minutes.";
            case MEDIUM: return "Proceed with caution.";
            default:     return "Route is safe.";
        }
    }
}