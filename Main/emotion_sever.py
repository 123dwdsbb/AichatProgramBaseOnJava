import os
os.environ['MODELSCOPE_DOMAIN'] = 'www.modelscope.cn'

from fastapi import FastAPI, Request
from modelscope.models import Model
from modelscope.preprocessors import Preprocessor
import uvicorn
import json
import torch
import torch.nn.functional as F

app = FastAPI()

MODEL_ID = 'damo/nlp_structbert_emotion-classification_chinese-base'

print(f"🚀 正在加载本地模型权重: {MODEL_ID}...")
try:
    model = Model.from_pretrained(MODEL_ID)
    preprocessor = Preprocessor.from_pretrained(MODEL_ID)
    print("✅ 细粒度情绪识别大脑已准备就绪！")
except Exception as e:
    print(f"❌ 加载失败: {e}")

@app.post("/predict")
async def predict(request: Request):
    try:
        raw_body = await request.body()
        if not raw_body: return {"emotion_probabilities": {}}
        
        data = json.loads(raw_body.decode('utf-8'))
        text = data.get("text", "")
        
        # 1. 文本预处理
        inputs = preprocessor(text)
    
        # 2. 推理
        with torch.no_grad():
            outputs = model(**inputs)
        
        # 3. 计算概率
        probs = F.softmax(outputs.logits, dim=-1).numpy()[0]
        
        # 4. 手动定义标签顺序 (解决 ConfigDict 无 id2label 报错)
        # 对应模型官方顺序：0:喜悦, 1:愤怒, 2:厌恶, 3:恐惧, 4:悲伤, 5:惊讶, 6:其他
        label_list = ["喜悦", "愤怒", "厌恶", "恐惧", "悲伤", "惊讶", "其他"]

        # 5. 映射为 Java 端的 7 个维度
        labels_map = {
            0: "fear", 1: "anger", 2: "disgust", 3: "like", 
            4: "sadness", 5: "happiness", 6: "surprise"
        }

        # 3. 初始化结果
        prob_map = {
            "happiness": 0.0, "sadness": 0.0, "disgust": 0.0, 
            "anger": 0.0, "like": 0.0, "surprise": 0.0, "fear": 0.0
        }

        # 4. 获取最高分和对应的索引
        max_idx = probs.argmax()
        max_score = probs[max_idx]

        # 💡 核心逻辑：判断是否为“无情绪”
        # 如果最高分都没超过 0.4，说明模型不确定，属于中性状态
        if max_score < 0.4:
            print(f"⚪ 无明显情绪 (最高分仅 {max_score:.2f})")
            # 此时返回全 0 的 Map，Java 端的进度条会全部降到最低
            return {"emotion_probabilities": prob_map}

        # 5. 否则，正常填充数据
        for idx, score in enumerate(probs):
            label = labels_map.get(idx)
            if label in prob_map:
                prob_map[label] = round(float(score), 4)

        print(f"✅ 识别成功 -> 标签: {labels_map[max_idx]} ({max_score:.2f})")
        return {"emotion_probabilities": prob_map}

    except Exception as e:
        print(f"❌ 运行异常: {e}")
        return {"detail": str(e)}

if __name__ == "__main__":
    uvicorn.run(app, host="127.0.0.1", port=8000)
