package com.chaos.orchestrator;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;
import java.util.concurrent.*;
import java.util.*;

@Slf4j
@Controller
public class ChaosOrchestrator {

    private final OpenAiChatModel openAi;
    private final AnthropicChatModel anthropic;
    private final GoogleGenAiChatModel gemini;
    private final ChatModel supervisor; // Can be any of the above
    private final SimpMessagingTemplate messaging;

    // State Configuration (Injected from application.yml)
    private final int maxMessages;
    private final int maxTurns;

    // Runtime State
    private final List<String> globalHistory = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> turnTracker = new ConcurrentHashMap<>();
    private int totalMessages = 0;
    private boolean isActive = true;

    public ChaosOrchestrator(OpenAiChatModel openAi, AnthropicChatModel anthropic, GoogleGenAiChatModel gemini,
            SimpMessagingTemplate messaging,
            @Value("${chaos.max-messages:15}") int maxMessages,
            @Value("${chaos.max-turns:5}") int maxTurns) {
        this.openAi = openAi;
        this.anthropic = anthropic;
        this.gemini = gemini;
        this.supervisor = openAi; // Defaulting supervisor to OpenAI for simplicity
        this.messaging = messaging;
        this.maxMessages = maxMessages;
        this.maxTurns = maxTurns;

        resetState();
    }

    private void resetState() {
        turnTracker.put("OpenAI", 0);
        turnTracker.put("Anthropic", 0);
        turnTracker.put("Gemini", 0);
        totalMessages = 0;
        isActive = true;
        globalHistory.clear();
    }

    @MessageMapping("/chaos/start")
    public void startChaos(String userPrompt) {
        resetState();
        globalHistory.add("User: " + userPrompt);
        executeRound();
    }

    private void executeRound() {
        if (!isActive || totalMessages >= maxMessages) {
            triggerExit("MAX_MESSAGES_REACHED");
            return;
        }

        String contextPrompt = "Conversation so far:\n" + String.join("\n", globalHistory) +
                "\nProvide your next thought concisely.";

        List<String> activeAgents = new ArrayList<>();
        if (turnTracker.get("OpenAI") < maxTurns)
            activeAgents.add("OpenAI");
        if (turnTracker.get("Anthropic") < maxTurns)
            activeAgents.add("Anthropic");
        if (turnTracker.get("Gemini") < maxTurns)
            activeAgents.add("Gemini");

        Collections.shuffle(activeAgents);

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (String agent : activeAgents) {
            ChatModel model = switch (agent) {
                case "OpenAI" -> openAi;
                case "Anthropic" -> anthropic;
                case "Gemini" -> gemini;
                default -> throw new IllegalStateException("Unknown agent: " + agent);
            };
            futures.add(CompletableFuture.runAsync(() -> callAgent(agent, model, contextPrompt)));
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenRun(this::evaluateSupervisor);
    }

    private void callAgent(String name, ChatModel model, String prompt) {
        long startTime = System.currentTimeMillis();
        try {
            String response = model.call("You are " + name + " in a group debate. " + prompt);
            long duration = System.currentTimeMillis() - startTime;
            log.info("Agent {} responded in {} ms", name, duration);

            String formattedMessage = name + ": " + response;

            globalHistory.add(formattedMessage);
            turnTracker.put(name, turnTracker.get(name) + 1);
            totalMessages++;

            messaging.convertAndSend("/topic/chaos-feed",
                    Map.of("agent", name, "message", response, "type", "CHAT", "timestamp",
                            System.currentTimeMillis()));
        } catch (Exception e) {
            messaging.convertAndSend("/topic/chaos-feed",
                    Map.of("agent", name, "message", "Error: " + e.getMessage(), "type", "ERROR", "timestamp",
                            System.currentTimeMillis()));
        }
    }

    private void evaluateSupervisor() {
        String supervisorPrompt = "Analyze this transcript: " + globalHistory +
                "\nDo all active agents fundamentally agree? Reply strictly with 'true' or 'false'.";

        long startTime = System.currentTimeMillis();
        String decision = supervisor.call(supervisorPrompt).trim().toLowerCase();
        log.info("Supervisor evaluated consensus in {} ms", System.currentTimeMillis() - startTime);

        if (decision.contains("true")) {
            triggerExit("CONSENSUS_REACHED");
        } else if (totalMessages < maxMessages) {
            executeRound();
        } else {
            triggerExit("MAX_MESSAGES_REACHED");
        }
    }

    private void triggerExit(String reason) {
        isActive = false;
        String summaryPrompt = "The debate ended due to: " + reason +
                ". Transcript: " + globalHistory +
                "\nGenerate a final, structured summary of the conclusions.";

        long startTime = System.currentTimeMillis();
        String finalSummary = supervisor.call(summaryPrompt);
        log.info("Supervisor generated summary in {} ms", System.currentTimeMillis() - startTime);

        messaging.convertAndSend("/topic/chaos-feed",
                Map.of("agent", "SUPERVISOR", "message", finalSummary, "type", "SUMMARY", "timestamp",
                        System.currentTimeMillis()));
    }
}
