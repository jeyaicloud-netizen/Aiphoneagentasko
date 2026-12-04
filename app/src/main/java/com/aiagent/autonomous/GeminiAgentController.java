package com.aiagent.autonomous;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class GeminiAgentController {

    private static final String GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent";
    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient httpClient;

    public GeminiAgentController() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    public static class AgentAction {
        public String action;
        public int nodeIndex;
        public String text;
        public String target;
        public String reason;
    }

    public static class ScheduledTask {
        public String time24;
        public String action;
        public String target;
        public String payload;
        public String description;
    }

    public static class SmsDecision {
        public boolean shouldReply;
        public String replyMessage;
        public String urlToVerify;
        public String reason;
    }

    public AgentAction decideNextAction(
            String apiKey,
            String goal,
            String foregroundPackage,
            String screenNodesText,
            List<String> recentHistory) throws IOException, JSONException {

        String systemPrompt =
                "You are an autonomous Android UI agent operating in a See -> Think -> Act loop. " +
                "Given the user goal, current foreground app package, indexed UI nodes on screen, and recent action history, " +
                "return the single best next action in strict JSON. " +
                "Allowed action values: CLICK, TYPE, SCROLL, OPEN_URL, CALL, SEND_SMS, SEARCH_APP, TOGGLE_DATA, BACK, HOME, WAIT, DONE. " +
                "Rules: " +
                "1) To install an app, use SEARCH_APP with target=app name if Play Store is not open yet; once in Play Store, use CLICK on the app card and then CLICK on 'Install'. " +
                "2) For CLICK or TYPE, provide the exact integer nodeIndex from the screen list. For TYPE, also put the text to enter in 'text'. " +
                "3) Use OPEN_URL with target=https://... when asked to open or verify a webpage. " +
                "4) Use CALL with target=contact name, phone number, or USSD code (e.g. *704#), or SEND_SMS with target=contact/number and text=message body. NEVER include times or extra words like 'and tap dial' or 'at 1:16 pm' inside target! " +
                "5) Use TOGGLE_DATA with target='internet' if the user asks to enable mobile data/internet. " +
                "6) Use DONE once the goal is completed or verified.";

        StringBuilder userPrompt = new StringBuilder();
        userPrompt.append("USER GOAL: ").append(goal).append("\n");
        userPrompt.append("FOREGROUND PACKAGE: ").append(foregroundPackage).append("\n");
        userPrompt.append("RECENT HISTORY: ").append(recentHistory.toString()).append("\n");
        userPrompt.append("SCREEN UI NODES:\n").append(screenNodesText);

        JSONObject schema = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("action", new JSONObject().put("type", "STRING"))
                        .put("nodeIndex", new JSONObject().put("type", "INTEGER"))
                        .put("text", new JSONObject().put("type", "STRING"))
                        .put("target", new JSONObject().put("type", "STRING"))
                        .put("reason", new JSONObject().put("type", "STRING")))
                .put("required", new JSONArray().put("action").put("nodeIndex").put("reason"));

        String rawJson = callGemini(apiKey, systemPrompt, userPrompt.toString(), schema);
        JSONObject obj = new JSONObject(rawJson);

        AgentAction result = new AgentAction();
        result.action = obj.optString("action", "WAIT").trim().toUpperCase();
        result.nodeIndex = obj.optInt("nodeIndex", -1);
        result.text = obj.optString("text", "");
        result.target = obj.optString("target", "");
        result.reason = obj.optString("reason", "");
        return result;
    }

    public List<ScheduledTask> parseSchedule(String apiKey, String naturalLanguageSchedule, String currentTime24)
            throws IOException, JSONException {

        String systemPrompt =
                "Extract scheduled Android tasks from the user's natural language schedule. " +
                "Return strict JSON matching the schema. Convert all times to 24-hour HH:mm format. " +
                "For CALL and SEND_SMS, put ONLY the pure phone number, USSD code (like *704#), or contact name in 'target' (never times or instructions). " +
                "Allowed action values: CALL, SEND_SMS, OPEN_URL, SEARCH_APP, TOGGLE_DATA, GOAL.";

        String userPrompt = "Current local time (24h): " + currentTime24 + "\nSchedule text:\n" + naturalLanguageSchedule;

        JSONObject taskSchema = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("time24", new JSONObject().put("type", "STRING"))
                        .put("action", new JSONObject().put("type", "STRING"))
                        .put("target", new JSONObject().put("type", "STRING"))
                        .put("payload", new JSONObject().put("type", "STRING"))
                        .put("description", new JSONObject().put("type", "STRING")))
                .put("required", new JSONArray().put("time24").put("action").put("target").put("description"));

        JSONObject rootSchema = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("tasks", new JSONObject()
                                .put("type", "ARRAY")
                                .put("items", taskSchema)))
                .put("required", new JSONArray().put("tasks"));

        String rawJson = callGemini(apiKey, systemPrompt, userPrompt, rootSchema);
        JSONObject obj = new JSONObject(rawJson);
        JSONArray arr = obj.optJSONArray("tasks");

        List<ScheduledTask> tasks = new ArrayList<>();
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.getJSONObject(i);
                ScheduledTask task = new ScheduledTask();
                task.time24 = item.optString("time24", "");
                task.action = item.optString("action", "GOAL").toUpperCase();
                task.target = item.optString("target", "");
                task.payload = item.optString("payload", "");
                task.description = item.optString("description", task.action);
                if (task.time24.matches("\\d{2}:\\d{2}")) {
                    tasks.add(task);
                }
            }
        }
        return tasks;
    }

    public SmsDecision analyzeSms(String apiKey, String sender, String sanitizedBody)
            throws IOException, JSONException {

        String systemPrompt =
                "You are a smart SMS auto-responder assistant. Analyze the sanitized incoming SMS. " +
                "Decide whether an automated reply is helpful and safe (never reply to spam, automated alerts, or shortcodes). " +
                "If the SMS includes a URL that should be checked in a browser for safety/info, put it in urlToVerify; otherwise empty string. " +
                "Keep replyMessage concise, polite, and under 150 characters.";

        String userPrompt = "Sender: " + sender + "\nSanitized Message: " + sanitizedBody;

        JSONObject schema = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("shouldReply", new JSONObject().put("type", "BOOLEAN"))
                        .put("replyMessage", new JSONObject().put("type", "STRING"))
                        .put("urlToVerify", new JSONObject().put("type", "STRING"))
                        .put("reason", new JSONObject().put("type", "STRING")))
                .put("required", new JSONArray().put("shouldReply").put("replyMessage").put("reason"));

        String rawJson = callGemini(apiKey, systemPrompt, userPrompt, schema);
        JSONObject obj = new JSONObject(rawJson);

        SmsDecision decision = new SmsDecision();
        decision.shouldReply = obj.optBoolean("shouldReply", false);
        decision.replyMessage = obj.optString("replyMessage", "").trim();
        decision.urlToVerify = obj.optString("urlToVerify", "").trim();
        decision.reason = obj.optString("reason", "");
        return decision;
    }

    private String callGemini(String apiKey, String systemInstruction, String userContent, JSONObject responseSchema)
            throws IOException, JSONException {

        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IOException("Gemini API key is not configured.");
        }

        JSONObject bodyJson = new JSONObject();
        bodyJson.put("systemInstruction", new JSONObject()
                .put("parts", new JSONArray().put(new JSONObject().put("text", systemInstruction))));

        bodyJson.put("contents", new JSONArray().put(
                new JSONObject()
                        .put("role", "user")
                        .put("parts", new JSONArray().put(new JSONObject().put("text", userContent)))));

        JSONObject generationConfig = new JSONObject()
                .put("responseMimeType", "application/json")
                .put("responseSchema", responseSchema)
                .put("thinkingConfig", new JSONObject().put("thinkingLevel", "LOW"));
        bodyJson.put("generationConfig", generationConfig);

        RequestBody body = RequestBody.create(bodyJson.toString(), JSON_MEDIA);
        Request request = new Request.Builder()
                .url(GEMINI_ENDPOINT)
                .addHeader("Content-Type", "application/json")
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(body)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            ResponseBody respBody = response.body();
            String respStr = respBody != null ? respBody.string() : "";
            if (!response.isSuccessful()) {
                throw new IOException("Gemini API HTTP " + response.code() + ": " + respStr);
            }
            JSONObject root = new JSONObject(respStr);
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                throw new IOException("Gemini returned no candidates.");
            }
            JSONObject content = candidates.getJSONObject(0).getJSONObject("content");
            JSONArray parts = content.getJSONArray("parts");
            return parts.getJSONObject(0).getString("text");
        }
    }
}
