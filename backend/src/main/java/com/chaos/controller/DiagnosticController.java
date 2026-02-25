package com.chaos.controller;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;
import java.util.HashMap;

@RestController
public class DiagnosticController {

    private final OpenAiChatModel openAi;
    private final AnthropicChatModel anthropic;
    private final GoogleGenAiChatModel gemini;

    public DiagnosticController(OpenAiChatModel openAi, AnthropicChatModel anthropic, GoogleGenAiChatModel gemini) {
        this.openAi = openAi;
        this.anthropic = anthropic;
        this.gemini = gemini;
    }

    @GetMapping("/diag/test")
    public Map<String, String> testModels() {
        Map<String, String> results = new HashMap<>();

        results.put("OpenAI", testModel("OpenAI", openAi));
        results.put("Anthropic", testModel("Anthropic", anthropic));
        results.put("Gemini", testModel("Gemini", gemini));

        return results;
    }

    private String testModel(String name, ChatModel model) {
        try {
            String response = model.call("Say 'OK'");
            return "SUCCESS: " + response;
        } catch (Exception e) {
            return "FAILURE: " + e.getMessage();
        }
    }
}
