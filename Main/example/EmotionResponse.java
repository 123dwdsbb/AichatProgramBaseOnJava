package org.example;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.HashMap;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public class EmotionResponse {
    @JsonProperty("emotion_probabilities")
    public Map<String, Double> emotion_probabilities;

    public Map<String, Double> getNormalizedProbabilities() {
        return (emotion_probabilities != null) ? emotion_probabilities : new HashMap<>();
    }
}
