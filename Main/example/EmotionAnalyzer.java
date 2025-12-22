package example;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.EmotionResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class EmotionAnalyzer {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    // 💡 确保此路径与 Python 中的 @app.post("/predict") 对应
    private static final String API_URL = "http://127.0.0.1:8000/predict";
    private static final EmotionSmoother SMOOTHER = new EmotionSmoother(1);

    public static void execute(String text) throws Exception {
        long startTime = System.nanoTime();

        // 1. 发送请求
        String requestBody = MAPPER.writeValueAsString(Map.of("text", text));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .version(HttpClient.Version.HTTP_1_1) // 🔥 核心修复：强制降级到 1.1，避免 Uvicorn 握手失败
                .header("Content-Type", "application/json; charset=UTF-8") // 显式指定字符集
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("服务器状态码错误: " + response.statusCode());
        }

        // 2. 解析 JSON
        EmotionResponse resp = MAPPER.readValue(response.body(), EmotionResponse.class);
        Map<String, Double> raw = resp.getNormalizedProbabilities();

        // 3. 平滑处理
        Map<String, Double> smoothed = SMOOTHER.smooth(raw);

        long endTime = System.nanoTime();
        double durationMs = (endTime - startTime) / 1_000_000.0;

        // 4. 渲染
        DashboardRenderer.render(text, durationMs, smoothed);
    }
}
