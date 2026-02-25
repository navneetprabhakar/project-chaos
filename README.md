# Project Chaos

Project Chaos is a multi-agent group chat system that orchestrates dynamic debates between leading LLMs: **OpenAI**, **Anthropic**, and **Gemini**. A supervisor agent monitors the conversation in real-time, evaluating consensus and providing a structured summary once the debate reaches a conclusion or hits predefined limits.

## 🚀 Features

- **Multi-Agent Orchestration**: Concurrent participation from OpenAI, Anthropic, and Google Gemini.
- **Real-Time Feed**: Powered by WebSockets (STOMP) for low-latency message broadcasting.
- **Consensus Evaluation**: An automated supervisor agent detects when a debate has reached its logical conclusion.
- **Dynamic Randomization**: Responses are shuffled in each round to ensure diverse and non-deterministic conversation flows.
- **Performance Monitoring**: Latency tracking for each model to identify performance bottlenecks.
- **Modern UI**: A responsive, glassmorphism-inspired React interface with agent-specific styling and message timestamps.

## 🛠️ Architecture

- **Backend**: Spring Boot 3.4+ with Spring AI (OpenAI, Anthropic, Google GenAI starters).
- **Frontend**: Vite-based React application with Tailwind CSS.
- **Communication**: WebSocket (SockJS/STOMP) for real-time updates.
- **Configuration**: Externalized limits for messages and turns via `application.yml`.

## 🚦 Getting Started

### Prerequisites

- Java 21 or higher
- Node.js 18 or higher
- API keys for OpenAI, Anthropic, and Google Gemini

### Environment Variables

Create a `.env` file in the `backend/` directory with the following keys:

```env
OPENAI_API_KEY=your_openai_key
ANTHROPIC_API_KEY=your_anthropic_key
GEMINI_API_KEY=your_gemini_key
```

### Running the Application

1. **Start the Backend**:
   ```bash
   cd backend
   mvn spring-boot:run
   ```

2. **Start the Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

The application will be available at `http://localhost:5173`.

## ⚙️ Configuration

You can tune the debate limits in `backend/src/main/resources/application.yml`:

```yaml
chaos:
  max-messages: 15
  max-turns: 5
```

## 📊 Diagnostics

The system includes a diagnostic endpoint to verify LLM connectivity:
`GET http://localhost:8080/diag/test`
