package com.aiagent.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@SpringBootApplication
@RestController
@CrossOrigin
public class SpringGatewayApp {

    public static void main(String[] args) {
        SpringApplication.run(SpringGatewayApp.class, args);
    }

    @PostMapping("/process")
    public Map<String, Object> processRequest(@RequestBody Map<String, String> payload) throws Exception {
        String rawData = payload.getOrDefault("query", "");

        // 1. Crypto (Lock request payload with SHA-256 + Base64)
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        String cryptoHash = Base64.getEncoder().encodeToString(
                digest.digest(rawData.getBytes(StandardCharsets.UTF_8))
        );

        // 2. Forward to Python FastAPI (Qiskit & NumPy Deep Learning)
        RestTemplate rest = new RestTemplate();
        Map<String, String> requestToAI = Map.of("data", rawData, "hash", cryptoHash);
        @SuppressWarnings("unchecked")
        Map<String, Object> responseFromAI = rest.postForObject(
                "http://localhost:8000/quantum-ai",
                requestToAI,
                Map.class
        );

        Map<String, Object> out = new HashMap<>();
        out.put("hash", cryptoHash);
        out.put("result", responseFromAI != null ? String.valueOf(responseFromAI.get("final_answer")) : "");
        if (responseFromAI != null) {
            out.put("quantum_counts", responseFromAI.get("quantum_counts"));
            out.put("ai_score", responseFromAI.get("ai_score"));
            out.put("android_action", responseFromAI.get("android_action"));
        }
        return out;
    }
}
