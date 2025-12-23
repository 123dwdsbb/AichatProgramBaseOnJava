package example;

import java.util.HashMap;
import java.util.Map;

public class EmotionSmoother {
    private final double alpha;
    private final double decayRate = 0.05; // 每一帧或每次更新时的自然衰减率
    private final Map<String, Double> lastEmotions = new HashMap<>();

    public EmotionSmoother(double alpha) {
        this.alpha = alpha;
        String[] tags = {"happiness", "sadness", "disgust", "anger", "like", "surprise", "fear", "neutral"};
        for (String tag : tags) lastEmotions.put(tag, 0.0);
    }

    public Map<String, Double> smooth(Map<String, Double> current) {
        // 如果传入 null，说明当前没有新的刺激，执行自然衰减逻辑
        if (current == null || current.isEmpty()) {
            applyDecay();
            return new HashMap<>(lastEmotions);
        }

        lastEmotions.keySet().forEach(key -> {
            double curVal = current.getOrDefault(key, 0.0);
            double lastVal = lastEmotions.get(key);

            // 核心 EMA 公式
            double smoothedVal = alpha * curVal + (1 - alpha) * lastVal;

            lastEmotions.put(key, smoothedVal);
        });
        return new HashMap<>(lastEmotions);
    }

    /**
     * 【新增功能】自然衰减：让表情在没有对话时慢慢恢复自然
     * 这样 Live2D 模型不会一直卡在某个激动的表情上
     */
    public void applyDecay() {
        lastEmotions.keySet().forEach(key -> {
            double lastVal = lastEmotions.get(key);
            // 每次调用，数值向 0 靠近 5% (或者你设定的 decayRate)
            double decayedVal = lastVal * (1 - decayRate);

            // 如果数值已经很小了，直接归零，节省计算
            if (decayedVal < 0.01) decayedVal = 0.0;

            lastEmotions.put(key, decayedVal);
        });
    }
}
