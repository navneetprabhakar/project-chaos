# Project Chaos

A multi-agent debate system where OpenAI, Anthropic, and Gemini argue a prompt in real time while a supervisor agent watches for consensus.

You give Project Chaos a prompt; three LLM agents respond concurrently each round, their messages stream to a React UI over WebSocket, and a supervisor agent evaluates after every round whether the agents fundamentally agree. The debate ends on consensus or when configured limits are reached, after which the supervisor produces a structured summary.

## Features

- **Three concurrent LLM agents** — OpenAI, Anthropic, and Google Gemini respond in parallel each round
- **Supervisor consensus check** — after every round the supervisor (an LLM) decides whether the agents agree and, if so, ends the debate
- **Structured final summary** — on exit (consensus or limits hit) the supervisor generates a summary of the conclusions
- **Real-time streaming** — messages broadcast to the frontend over STOMP-over-WebSocket
- **Randomized turn order** — active agents are shuffled each round for varied conversation flow
- **Per-agent turn and message limits** — configurable via `application.yml`
- **Per-model latency logging** — response time for each agent and supervisor call is logged
- **Diagnostic endpoint** — verify connectivity to all three providers in one call
- **React UI** — agent-styled chat feed with timestamps and connection state

## Architecture

```
                 ┌──────────────────────────────┐
                 │   React + Vite frontend       │
                 │   (ChaosUI, @stomp/stompjs)   │
                 └───────────────┬──────────────-┘
                       STOMP over WebSocket (/ws)
                                 │
   publish /app/chaos/start      │      subscribe /topic/chaos-feed
                                 ▼
                 ┌──────────────────────────────┐
                 │   ChaosOrchestrator           │
                 │   • runs rounds               │
                 │   • shuffles active agents    │
                 │   • supervisor evaluation     │
                 │   • final summary             │
                 └───────────────┬──────────────-┘
              ┌──────────────────┼──────────────────┐
              ▼                  ▼                   ▼
        OpenAiChatModel   AnthropicChatModel  GoogleGenAiChatModel
```

Each round, the orchestrator builds a shared transcript, dispatches it to every agent still under its turn limit via `CompletableFuture`, broadcasts each reply, then asks the supervisor (the OpenAI model) whether consensus has been reached.

## Tech Stack

**Backend**
- **Java 21**, **Spring Boot 3.4.1** (Web, WebSocket)
- **Spring AI 1.1.0** — OpenAI, Anthropic, and Google GenAI model starters
- STOMP messaging via Spring's simple in-memory broker

**Frontend**
- **React 18** + **Vite 5**
- **@stomp/stompjs** for the WebSocket client

## Getting Started

### Prerequisites

- Java 21+
- Node.js 18+
- API keys for OpenAI, Anthropic, and Google Gemini

### Environment Variables

The backend reads provider keys from the environment (`backend/src/main/resources/application.yml`):

| Variable | Description |
|----------|-------------|
| `OPENAI_API_KEY` | OpenAI API key |
| `ANTHROPIC_API_KEY` | Anthropic API key |
| `GEMINI_API_KEY` | Google Gemini API key |

### Run the backend

```bash
cd backend
mvn spring-boot:run
```

The backend starts on port **8080**.

### Run the frontend

```bash
cd frontend
npm install
npm run dev
```

The UI is served by Vite (default `http://localhost:5173`) and connects to the backend WebSocket at `ws://localhost:8080/ws`.

## Configuration

Debate limits and model selection live in `backend/src/main/resources/application.yml`:

```yaml
chaos:
  max-messages: 15   # hard cap on total agent messages before forced exit
  max-turns: 5        # max turns each individual agent may take

spring:
  ai:
    openai:
      chat:
        options:
          model: gpt-4.1-nano
          temperature: 0.7
    anthropic:
      chat:
        options:
          model: claude-sonnet-4-5
          temperature: 0.8
    google:
      genai:
        chat:
          options:
            model: gemini-3-flash-preview
            temperature: 0.7
```

## Messaging Contract

| Direction | Destination | Purpose |
|-----------|-------------|---------|
| Client → Server | `/app/chaos/start` | Start a new debate; payload is the user prompt |
| Server → Client | `/topic/chaos-feed` | Streamed messages from agents and the supervisor |
| WebSocket endpoint | `/ws` | STOMP connection endpoint |

Each broadcast message has the shape:

```json
{ "agent": "OpenAI", "message": "...", "type": "CHAT", "timestamp": 1738596896000 }
```

`type` is one of `CHAT` (agent reply), `ERROR` (agent call failed), or `SUMMARY` (supervisor's final summary, which also ends the session in the UI).

## Diagnostics

`GET /diag/test` calls each provider with a trivial prompt and reports per-model success or failure:

```bash
curl http://localhost:8080/diag/test
```

```json
{ "OpenAI": "SUCCESS: OK", "Anthropic": "SUCCESS: OK", "Gemini": "SUCCESS: OK" }
```

## Project Structure

```
project-chaos/
├── backend/
│   └── src/main/java/com/chaos/
│       ├── ChaosApplication.java            # Spring Boot entry point
│       ├── config/WebSocketConfig.java      # STOMP broker + /ws endpoint
│       ├── controller/DiagnosticController.java  # /diag/test
│       └── orchestrator/ChaosOrchestrator.java   # Debate loop + supervisor
└── frontend/
    └── src/
        ├── App.jsx
        └── components/ChaosUI.jsx           # STOMP client + chat UI
```
