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
            addMessageToHistory("user", userMessage);
            String aiReply = fetchAIReply();
            addMessageToHistory("assistant", aiReply);
            saveMemoryToFile();

            System.out.println("\n🤖 AI 全文: " + aiReply);

            // 1. 【预处理】先切割所有片段
            String[] segments = aiReply.split("(?<=[，。！？,;!?])");
            List<EmotionFrame> emotionQueue = new ArrayList<>();

            // 2. 【一口气分析完】不要在播放线程里临时分析
            for (String segment : segments) {
                String clean = segment.trim();
                if (clean.isEmpty()) continue;
                Map<String, Double> raw = analyzeEmotionToMap(clean);
                if (raw != null) {
                    // 计算这一句该读多久
                    long duration = Math.max(1500, clean.length() * 200L);
                    emotionQueue.add(new EmotionFrame(clean, raw, duration));
                }
            }

            // 3. 【平稳播放】启动播放线程
            new Thread(() -> {
                try {
                    for (EmotionFrame frame : emotionQueue) {
                        System.out.println("\n💬 正在说: " + frame.text);

                        long startTime = System.currentTimeMillis();
                        // 在这一句的持续时间内，进行高频平滑更新（每 50ms 一次）
                        while (System.currentTimeMillis() - startTime < frame.duration) {
                            updateDisplay(frame.text, frame.emotions);
                            Thread.sleep(50); // 20Hz 的刷新率，足以让表情丝滑
                        }
                    }

                    // 归零回归
                    System.out.println("\n[表演结束，情绪回归中...]");

                    // AI回答结束后，复原所有表情
                    if (Main.emmaProcessor != null) {
                        Main.emmaProcessor.resetExpressions();
                    }

                    Map<String, Double> neutral = new HashMap<>();
                    // 假设你的情感 key 包含 happiness 等，这里全部给 0
                    for (int i = 0; i < 10; i++) {
                        updateDisplay("...", neutral);
                        Thread.sleep(50);
                    }
                    System.out.print("\n👤 你: ");
                } catch (Exception e) {
                    System.err.println("播放线程异常: " + e.getMessage());
                }
            }).start();

        } catch (Exception e) {
            System.err.println("❌ 对话出错: " + e.getMessage());
        }
    }

    // 辅助类：记录每一段的话语、情感和持续时间
    private static class EmotionFrame {
        String text;
        Map<String, Double> emotions;
        long duration;
        EmotionFrame(String t, Map<String, Double> e, long d) {
            this.text = t; this.emotions = e; this.duration = d;
        }
    }

    private void updateDisplay(String text, Map<String, Double> raw) {
        // 1. 获取平滑后的数据（保留你原有的逻辑）
        Map<String, Double> smoothed = smoother.smooth(raw);

        // 2. 原有的 VMC UDP 逻辑保持不动
        double happiness = smoothed.getOrDefault("happiness", 0.0);
        vmcSender.sendMessage("Joy:" + happiness);

        // 3. 【新增核心驱动】将数据喂给 Emma，驱动 Unity 里的爱音
        if (Main.emmaProcessor != null && raw != null) {
            // 我们需要把 Map 转回符合 Emma 要求的 JSONObject 格式，或者直接让 Emma 处理 Map
            // 为了最稳妥且不改动 Emma 类，我们将 Map 转为 JSON 字符串
            JSONObject mockJson = new JSONObject();
            JSONObject probs = new JSONObject();
            smoothed.forEach(probs::put);
            mockJson.put("emotion_probabilities", probs);

            // 核心下发
            Main.emmaProcessor.processPythonJson(mockJson.toString());
        }

        // 4. 修改为只显示情感数字
        System.out.println("\n💬 正在说: " + text);
        
        smoothed.forEach((k, v) -> {
            System.out.printf("%s: %.2f  ", k, v);
        });
        System.out.println(); // 换行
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
