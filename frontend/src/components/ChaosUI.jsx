import React, { useState, useEffect, useRef } from 'react';
import { Client } from '@stomp/stompjs';

const ChaosUI = () => {
    const [messages, setMessages] = useState([]);
    const [input, setInput] = useState("");
    const [stompClient, setStompClient] = useState(null);
    const [isFinished, setIsFinished] = useState(false);
    const [isConnecting, setIsConnecting] = useState(true);
    const scrollRef = useRef(null);

    useEffect(() => {
        const client = new Client({
            brokerURL: 'ws://localhost:8080/ws',
            onConnect: () => {
                console.log('Connected to WebSocket');
                setIsConnecting(false);
                client.subscribe('/topic/chaos-feed', (packet) => {
                    const data = JSON.parse(packet.body);
                    setMessages(prev => [...prev, data]);
                    if (data.type === 'SUMMARY') {
                        setIsFinished(true);
                    }
                });
            },
            onStompError: (frame) => {
                console.error('Broker reported error: ' + frame.headers['message']);
                console.error('Additional details: ' + frame.body);
            },
            onWebSocketClose: () => {
                console.log('WebSocket connection closed');
                setIsConnecting(true);
            }
        });

        client.activate();
        setStompClient(client);

        return () => client.deactivate();
    }, []);

    useEffect(() => {
        if (scrollRef.current) {
            scrollRef.current.scrollTop = scrollRef.current.scrollHeight;
        }
    }, [messages]);

    const startChaos = () => {
        if (stompClient && input) {
            setMessages([{ agent: 'USER', message: input, type: 'CHAT', timestamp: Date.now() }]);
            setIsFinished(false);
            stompClient.publish({
                destination: '/app/chaos/start',
                body: input
            });
            setInput("");
        }
    };

    const getAgentStyles = (agent, type) => {
        if (type === 'SUMMARY') return 'bg-amber-50 border-amber-500 shadow-md ring-1 ring-amber-200';
        if (type === 'ERROR') return 'bg-red-50 border-red-500 text-red-700';

        switch (agent) {
            case 'OpenAI': return 'bg-emerald-50 border-emerald-500';
            case 'Anthropic': return 'bg-indigo-50 border-indigo-500';
            case 'Gemini': return 'bg-sky-50 border-sky-500';
            case 'USER': return 'bg-slate-100 border-slate-500 ml-auto max-w-[80%]';
            case 'SUPERVISOR': return 'bg-amber-50 border-amber-600 font-medium';
            default: return 'bg-white border-gray-300';
        }
    };

    const getAgentBadge = (agent) => {
        switch (agent) {
            case 'OpenAI': return 'text-emerald-700 bg-emerald-100';
            case 'Anthropic': return 'text-indigo-700 bg-indigo-100';
            case 'Gemini': return 'text-sky-700 bg-sky-100';
            case 'USER': return 'text-slate-700 bg-slate-200';
            case 'SUPERVISOR': return 'text-amber-700 bg-amber-100';
            default: return 'text-gray-700 bg-gray-100';
        }
    };

    return (
        <div className="max-w-4xl mx-auto p-4 md:p-8 flex flex-col h-[90vh]">
            <header className="mb-8 text-center">
                <h1 className="text-4xl font-extrabold text-slate-800 tracking-tight">
                    Project <span className="text-transparent bg-clip-text bg-gradient-to-r from-emerald-500 via-sky-500 to-indigo-500">Chaos</span>
                </h1>
                <p className="text-slate-500 mt-2">Multi-Agent Orchestration & Debate</p>
            </header>

            <div className="flex gap-2 mb-6">
                <input
                    className="flex-1 px-4 py-3 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-sky-500 transition-all shadow-sm"
                    value={input}
                    onChange={(e) => setInput(e.target.value)}
                    onKeyPress={(e) => e.key === 'Enter' && startChaos()}
                    placeholder={isConnecting ? "Connecting to backend..." : "Drop a topic into the chaos..."}
                    disabled={isFinished || isConnecting}
                />
                <button
                    onClick={startChaos}
                    disabled={isFinished || isConnecting || !input}
                    className="px-6 py-3 bg-slate-800 text-white rounded-xl font-semibold hover:bg-slate-700 disabled:bg-slate-300 disabled:cursor-not-allowed transition-all shadow-md active:scale-95"
                >
                    Ignite
                </button>
            </div>

            <div
                ref={scrollRef}
                className="flex-1 overflow-y-auto pr-2 flex flex-col gap-4 scroll-smooth custom-scrollbar"
                style={{ scrollbarWidth: 'thin' }}
            >
                {messages.length === 0 && !isConnecting && (
                    <div className="flex flex-col items-center justify-center h-full text-slate-400 opacity-60">
                        <div className="w-16 h-16 mb-4 rounded-full bg-slate-100 flex items-center justify-center">
                            <svg className="w-8 h-8" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z" />
                            </svg>
                        </div>
                        <p>The arena is empty. Start a debate above.</p>
                    </div>
                )}

                {messages.map((msg, idx) => (
                    <div
                        key={idx}
                        className={`p-4 md:p-6 border-l-4 rounded-r-xl transition-all animate-in fade-in slide-in-from-bottom-2 duration-300 ${getAgentStyles(msg.agent, msg.type)}`}
                    >
                        <div className="flex items-center gap-2 mb-2">
                            <span className={`px-2 py-0.5 rounded text-[10px] font-bold uppercase tracking-wider ${getAgentBadge(msg.agent)}`}>
                                {msg.agent}
                            </span>
                            {msg.type === 'SUMMARY' && (
                                <span className="text-[10px] text-amber-600 font-bold uppercase">Final Verdict</span>
                            )}
                            {msg.timestamp && (
                                <span className="text-[10px] text-slate-400 font-medium ml-auto">
                                    {new Date(msg.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}
                                </span>
                            )}
                        </div>
                        <div className="text-slate-800 leading-relaxed whitespace-pre-wrap">
                            {msg.message}
                        </div>
                    </div>
                ))}

                {isFinished && (
                    <button
                        onClick={() => { setMessages([]); setIsFinished(false); }}
                        className="mt-4 mx-auto px-4 py-2 text-sm font-medium text-slate-500 hover:text-slate-800 transition-colors"
                    >
                        Clear arena and start over
                    </button>
                )}
            </div>
        </div>
    );
};

export default ChaosUI;
