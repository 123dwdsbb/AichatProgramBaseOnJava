package example;

import org.json.JSONObject;

public class EmmaEmotionProcessor {
    private UnityExpressionServer server;
    private static final float THRESHOLD = 0.1f; // 降低阈值以提高灵敏性
    
    // 添加自动回复表情功能
    private long lastExpressionTime = 0;
    private static final long AUTO_REPLY_INTERVAL = 3000; // 3秒间隔
    
    // 添加缓存值以实现渐变效果
    private float currentMouthSmile = 0.0f;
    private float currentMouthSmirk = 0.0f;
    private float currentEyeSqint = 0.0f;
    private float currentFaceBlush = 0.0f;
    private float currentBrowSad = 0.0f;
    private float currentMouthHappy = 0.0f;
    private float currentBrowAngry = 0.0f;
    private float currentFaceSerious = 0.0f;
    private float currentEyeWide = 0.0f;
    private float currentMouthWide = 0.0f;
    
    // 渐变速度控制 - 进一步降低以减小衰减率
    private static final float SMOOTH_FACTOR = 0.1f;

    public EmmaEmotionProcessor(UnityExpressionServer server) {
        this.server = server;
    }
    
    /**
     * 渐变辅助方法 - 使目标值平滑过渡到当前值
     */
    private float smoothTransition(float currentValue, float targetValue) {
        if (Math.abs(targetValue - currentValue) < 0.01f) { // 如果差异很小，直接设置
            return targetValue;
        }
        
        if (targetValue > currentValue) {
            return Math.min(currentValue + SMOOTH_FACTOR, targetValue);
        } else {
            return Math.max(currentValue - SMOOTH_FACTOR, targetValue);
        }
    }
    
    /**
     * 核心解析与映射逻辑 - 适配 Anon Chihaya 完整映射表
     */
    public void processPythonJson(String jsonString) {
        try {
            JSONObject root = new JSONObject(jsonString);
            JSONObject probs = root.getJSONObject("emotion_probabilities");

            // 1. 提取原始概率
            float happiness = probs.optFloat("happiness", 0f);
            float sadness   = probs.optFloat("sadness", 0f);
            float anger     = probs.optFloat("anger", 0f);
            float surprise  = probs.optFloat("surprise", 0f);
            float like      = probs.optFloat("like", 0f);
            float fear      = probs.optFloat("fear", 0f);
            float disgust   = probs.optFloat("disgust", 0f);

            // 2. 详细映射逻辑

            // --- [A. 积极/喜爱/愉悦] ---
            float joy = Math.max(happiness, like);
            // 增强输出数值：提高积极情绪的表达强度
            float enhancedJoy = Math.min(1.0f, joy * 1.5f);
            float targetMouthSmirk = enhancedJoy > THRESHOLD ? enhancedJoy * 0.8f : 0f;
            float targetMouthHappy = enhancedJoy > THRESHOLD ? (enhancedJoy > 0.4f ? (enhancedJoy - 0.3f) * 2.5f : 0f) : 0f;
            float targetMouthWide = enhancedJoy > THRESHOLD ? (enhancedJoy > 0.4f ? enhancedJoy - 0.3f : 0f) : 0f;
            // 应用渐变效果
            float targetMouthSmile = enhancedJoy > THRESHOLD ? enhancedJoy * 0.8f : 0f;
            currentMouthSmile = smoothTransition(currentMouthSmile, targetMouthSmile);
            currentMouthSmirk = smoothTransition(currentMouthSmirk, targetMouthSmirk);
            currentMouthWide = smoothTransition(currentMouthWide, targetMouthWide);
            currentMouthHappy = smoothTransition(currentMouthHappy, targetMouthHappy);

            server.sendExpression("Mouth_Smile", 1.0f);
            server.sendExpression("Mouth_Smirk", currentMouthSmirk);
            server.sendExpression("Mouth_Wide", currentMouthWide);
            server.sendExpression("Mouth_Happy", currentMouthHappy);


            // --- [B. 悲伤/忧郁] ---
            // 增强输出数值：提高悲伤情绪的表达强度
            float enhancedSadness = Math.min(1.0f, sadness * 1.5f);
            float targetBrowSad = enhancedSadness > THRESHOLD ? enhancedSadness : 0f;
            targetMouthHappy = 0f; // 总是关闭快乐嘴型
            float targetEyeSqintB = enhancedSadness > THRESHOLD ? enhancedSadness * 0.5f : currentEyeSqint; // 悲伤时的额外眯眼
            currentBrowSad = smoothTransition(currentBrowSad, targetBrowSad);
            currentMouthHappy = smoothTransition(currentMouthHappy, targetMouthHappy);
            float finalEyeSqint = Math.max(currentEyeSqint, targetEyeSqintB);
            server.sendExpression("Brow_Sad", currentBrowSad);
            server.sendExpression("Mouth_Happy", currentMouthHappy);
            server.sendExpression("Eye_Squint", finalEyeSqint);
            float irritation = Math.max(anger, disgust);
            // 增强愤怒/反感的表达强度
            float enhancedIrritation = Math.min(1.0f, irritation * 1.5f);
            float targetBrowAngry = enhancedIrritation > THRESHOLD ? enhancedIrritation : 0f;
            float targetFaceSerious = enhancedIrritation > THRESHOLD ? 1.0f : 0f;
            float targetMouthSmirkC = (enhancedIrritation > THRESHOLD && disgust > 0.5f) ? 0.8f : currentMouthSmirk;
            currentBrowAngry = smoothTransition(currentBrowAngry, targetBrowAngry);
            currentFaceSerious = smoothTransition(currentFaceSerious, targetFaceSerious);
            float finalMouthSmirk = Math.max(currentMouthSmirk, targetMouthSmirkC);
            server.sendExpression("Brow_Angry", currentBrowAngry);
            server.sendExpression("Face_Serious", currentFaceSerious);
            server.sendExpression("Mouth_Smirk", finalMouthSmirk);
            float shock = Math.max(surprise, fear);
            // 增强惊讶/恐惧的表达强度
            float enhancedShock = Math.min(1.0f, shock * 1.5f);
            float targetEyeWide = enhancedShock > THRESHOLD ? enhancedShock : 0f;
            targetMouthWide = enhancedShock > THRESHOLD ? enhancedShock * 0.8f : 0f;
            currentEyeWide = smoothTransition(currentEyeWide, targetEyeWide);
            currentMouthWide = smoothTransition(currentMouthWide, targetMouthWide);
            
            server.sendExpression("Eye_Wide", currentEyeWide);
            server.sendExpression("Mouth_Wide", currentMouthWide);

            // --- [E. 细节修正（互斥处理）] ---
            // 如果正在大笑（Mouth_Wide），就不应该同时有小微笑（Smirk）
            if (surprise > 0.3f) { // 降低阈值以增强响应
                // 渐变关闭微笑
                currentMouthSmile = smoothTransition(currentMouthSmile, 0f);
                server.sendExpression("Mouth_Smile", currentMouthSmile);
            }
        } catch (Exception e) {
            System.err.println("Emma 解析错误: " + e.getMessage());
        }
    }
    
    /**
     * 重置所有表情到默认值
     */
    public void resetExpressions() {
        currentMouthSmile = smoothTransition(currentMouthSmile, 0f);
        currentMouthSmirk = smoothTransition(currentMouthSmirk, 0f);
        currentEyeSqint = smoothTransition(currentEyeSqint, 0f);
        currentFaceBlush = smoothTransition(currentFaceBlush, 0f);
        currentBrowSad = smoothTransition(currentBrowSad, 0f);
        currentMouthHappy = smoothTransition(currentMouthHappy, 0f);
        currentBrowAngry = smoothTransition(currentBrowAngry, 0f);
        currentFaceSerious = smoothTransition(currentFaceSerious, 0f);
        currentEyeWide = smoothTransition(currentEyeWide, 0f);
        currentMouthWide = smoothTransition(currentMouthWide, 0f);
        
        // 发送所有重置值到服务器
        server.sendExpression("Mouth_Smile", currentMouthSmile);
        server.sendExpression("Mouth_Smirk", currentMouthSmirk);
        server.sendExpression("Eye_Squint", currentEyeSqint);
        server.sendExpression("Face_Blush", currentFaceBlush);
        server.sendExpression("Brow_Sad", currentBrowSad);
        server.sendExpression("Mouth_Happy", currentMouthHappy);
        server.sendExpression("Brow_Angry", currentBrowAngry);
        server.sendExpression("Face_Serious", currentFaceSerious);
        server.sendExpression("Eye_Wide", currentEyeWide);
        server.sendExpression("Mouth_Wide", currentMouthWide);
    }
}
