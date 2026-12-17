package com.example.umdisasteralert.logic;

public class TestMain {
    public static void main(String[] args) {
        FloodRiskService flood = new FloodRiskService();
        RouteSafetyChecker route = new RouteSafetyChecker(flood);

        System.out.println(flood.getAllZoneRisks());
        RiskLevel r = route.checkRoute("KK3", "DTC");
        System.out.println(r + ": " + route.getAdvice(r));
    }
}
