package example;

import java.util.Map;

public class DashboardRenderer {
    public static void render(String text, double ms, Map<String, Double> data) {
        System.out.println("\n" + "=".repeat(50));
        System.out.printf("文本: %s | 耗时: %.2fms%n", text, ms);
        System.out.println("-".repeat(50));

        data.forEach((emo, val) -> {
            int barLen = (int) (val * 20);
            String bar = "█".repeat(Math.max(0, barLen)) + " ".repeat(Math.max(0, 20 - barLen));
            System.out.printf("%-10s [%s] %.4f%n", emo, bar, val);
        });
        System.out.println("=".repeat(50));
    }
}
