package example;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static example.Setter.CONTENT;

public class AIChat {
    // --- 1. 记忆模块成员变量 ---
    private List<Map<String, String>> chatHistory = new ArrayList<>();
    private final String MEMORY_FILE = "memory.json";

    // 1. 替换成你申请的 API Key
    private static final String AI_API_KEY = "sk-d258264f15184227bae5b8af6dc351d3";
    private static final String AI_URL = "https://api.deepseek.com/chat/completions";
    private final EmotionSmoother smoother = new EmotionSmoother(0.7);

    // 2. 你的 Python 情感分析服务器地址
    private static final String PYTHON_EMOTION_URL = "http://127.0.0.1:8000/predict";

    private final OkHttpClient client;
    private UDPSender vmcSender = new UDPSender("127.0.0.1", 39539);

    // 构造函数
    public AIChat() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();

        // --- 2. 初始化时加载长期记忆 ---
        loadMemoryFromFile();
        // 如果是第一次运行，加入系统提示词
        if (chatHistory.isEmpty()) {
            addMessageToHistory("system", CONTENT);
        }
    }

    // --- 3. 记忆持久化核心方法 ---
    private void loadMemoryFromFile() {
        try {
            if (Files.exists(Paths.get(MEMORY_FILE))) {
                String content = Files.readString(Paths.get(MEMORY_FILE));
                JSONArray array = new JSONArray(content);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    Map<String, String> msg = new HashMap<>();
                    msg.put("role", obj.getString("role"));
                    msg.put("content", obj.getString("content"));
                    chatHistory.add(msg);
                }
                System.out.println("📜 已加载历史记录: " + chatHistory.size() + " 条");
            }
        } catch (Exception e) {
            System.err.println("读取记忆文件失败: " + e.getMessage());
        }
    }

    private void saveMemoryToFile() {
        try {
            JSONArray array = new JSONArray(chatHistory);
            Files.writeString(Paths.get(MEMORY_FILE), array.toString(4));
        } catch (Exception e) {
            System.err.println("保存记忆失败: " + e.getMessage());
        }
    }

    private void addMessageToHistory(String role, String content) {
        Map<String, String> msg = new HashMap<>();
        msg.put("role", role);
        msg.put("content", content);
        chatHistory.add(msg);
    }

    public void chatWithAI(String userMessage) {
        try {
            // 记录用户消息并持久化
            addMessageToHistory("user", userMessage);

            // 1. 获取 AI 回复全文 (这里内部会自动带上所有历史)
            String aiReply = fetchAIReply();

            // 记录AI消息并持久化
            addMessageToHistory("assistant", aiReply);
            saveMemoryToFile();

            System.out.println("\n🤖 AI 全文: " + aiReply);

            String[] segments = aiReply.split("(?<=[，。！？,;!?])");

            new Thread(() -> {
                try {
                    for (String segment : segments) {
                        String clean = segment.trim();
                        if (clean.isEmpty()) continue;

                        Map<String, Double> raw = analyzeEmotionToMap(clean);

                        if (raw != null) {
                            updateDisplay(clean, raw);
                        }

                        long sleepTime = Math.max(1500, clean.length() * 200L);
                        Thread.sleep(sleepTime);
                    }

                    System.out.println("\n[表演结束，情绪回归中...]");
                    for (int i = 0; i < 5; i++) {
                        updateDisplay("...", null);
                        Thread.sleep(300);
                    }

                    System.out.print("\n👤 你: ");
                } catch (Exception e) {
                    System.err.println("表演线程崩溃: " + e.getMessage());
                }
            }).start();

        } catch (Exception e) {
            System.err.println("❌ 对话出错: " + e.getMessage());
        }
    }

    private void updateDisplay(String text, Map<String, Double> raw) {
        Map<String, Double> smoothed = smoother.smooth(raw);

        // --- 发送 UDP 信号给 3D 软件 ---
        double happiness = smoothed.getOrDefault("happiness", 0.0);
        vmcSender.sendMessage("Joy:" + happiness);

        System.out.println("\n------------------------------------");
        System.out.println("💬 正在说: " + text);

        smoothed.forEach((k, v) -> {
            int barLen = (int) (v * 20);
            String bar = "█".repeat(Math.max(0, barLen)) + "░".repeat(Math.max(0, 20 - barLen));
            System.out.printf("%-10s [%s] %.2f%n", k, bar, v);
        });
    }

    /**
     * 向AI发送请求（已修改：现在发送完整的 chatHistory）
     */
    String fetchAIReply() throws IOException {
        JSONObject json = new JSONObject();
        json.put("model", "deepseek-chat");

        // 将内存中的所有历史记录转为 JSON 数组发送
        JSONArray messagesArray = new JSONArray();
        for (Map<String, String> msg : chatHistory) {
            messagesArray.put(new JSONObject(msg));
        }
        json.put("messages", messagesArray);

        RequestBody body = RequestBody.create(
                json.toString(), MediaType.get("application/json; charset=utf-8"));

        Request request = new Request.Builder()
                .url(AI_URL)
                .header("Authorization", "Bearer " + AI_API_KEY)
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            JSONObject resp = new JSONObject(response.body().string());
            return resp.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        }
    }

    public Map<String, Double> analyzeEmotionToMap(String text) throws IOException {
        JSONObject json = new JSONObject();
        json.put("text", text);
        RequestBody body = RequestBody.create(json.toString(), MediaType.get("application/json; charset=utf-8"));
        Request request = new Request.Builder().url(PYTHON_EMOTION_URL).post(body).build();
        try (Response response = client.newCall(request).execute()) {
            if (response.isSuccessful()) {
                JSONObject resp = new JSONObject(response.body().string());
                JSONObject probs = resp.getJSONObject("emotion_probabilities");
                Map<String, Double> map = new java.util.HashMap<>();
                probs.keySet().forEach(key -> map.put(key, probs.getDouble(key)));
                return map;
            }
        }
        return null;
    }
}
