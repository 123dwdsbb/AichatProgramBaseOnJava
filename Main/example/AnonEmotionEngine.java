package example;

public class AnonEmotionEngine {

    // 对应你在 Blender 中改好的形态键英文名
    private static final String KEY_BROW_SAD = "Brow_Sad";     // 委屈眉
    private static final String KEY_MOUTH_SORROW = "Mouth_Sorrow"; // 撇嘴
    private static final String KEY_SQUINT = "Eye_Squint";     // 眯眼挤压感
    
    /**
     * 处理悲伤情绪的核心映射逻辑
     * @param rawSad Python/Emma 返回的原始悲伤值 (0.0 to 1.0)
     */
    public void applySadness(double rawSad) {
        // --- 逻辑 1: 眉毛驱动 (线性快速响应) ---
        // 只要有一点点伤心 (0.1)，眉毛就开始微动，在 0.6 时眉毛委屈程度达到巅峰
        double browWeight = Math.min(rawSad / 0.6, 1.0);
        updateModel(KEY_BROW_SAD, browWeight);

        // --- 逻辑 2: 嘴部驱动 (阶梯式/延迟触发) ---
        // 只有当悲伤值超过 0.5 时，才触发“很伤心”的撇嘴动作
        double mouthWeight = 0.0;
        if (rawSad > 0.5) {
            // 将 0.5-1.0 映射为 0.0-1.0 的强度
            mouthWeight = (rawSad - 0.5) * 2.0;
        }
        updateModel(KEY_MOUTH_SORROW, mouthWeight);

        // --- 逻辑 3: 辅助肌肉 (细节挤压感) ---
        // 这种微小肌肉通常只需要给主情绪的一小部分权重，增加真实感
        double squintWeight = mouthWeight * 0.4;
        updateModel(KEY_SQUINT, squintWeight);

        System.out.printf("[Emma Emotion] Sad: %.2f -> Brow: %.2f, Mouth: %.2f\n",
                rawSad, browWeight, mouthWeight);
    }

    /**
     * 将计算后的结果发送给渲染终端 (Warudo/Unity/自研引擎)
     */
    private void updateModel(String keyName, double value) {
        // 这里的逻辑取决于你的通信方式：
        // 如果是 Warudo，这里调用 WebSocket.send()
        // 如果是自研 Unity 渲染器，这里发送 UDP 数据包
        // 这里暂时用打印模拟
    }
}