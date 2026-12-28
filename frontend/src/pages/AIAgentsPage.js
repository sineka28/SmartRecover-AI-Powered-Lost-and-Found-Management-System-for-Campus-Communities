import { useEffect, useState } from "react";
import Sidebar from "../components/Sidebar";
import { enhanceDescription, aiChat, getAgentsStatus } from "../api/aiApi";

const STATUS_STYLE = {
  IMPLEMENTED: { label: "IMPLEMENTED", color: "#10b981", bg: "rgba(16,185,129,0.14)", border: "rgba(16,185,129,0.3)" },
  PARTIAL:     { label: "RULE-BASED FALLBACK", color: "#f59e0b", bg: "rgba(245,158,11,0.14)", border: "rgba(245,158,11,0.3)" },
  UNAVAILABLE: { label: "NOT IMPLEMENTED", color: "#94a3b8", bg: "rgba(148,163,184,0.14)", border: "rgba(148,163,184,0.3)" },
};

const AGENT_ICONS = {
  1: "💬", 2: "👁️", 3: "✍️", 4: "🔗", 5: "🧠", 6: "🔐", 7: "🔔", 8: "📊",
};

function DemoChat() {
  const [messages, setMessages] = useState([
    { role: "ai", text: "Hi! Ask me how to describe an item you lost or found." }
  ]);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);

  const send = async (e) => {
    e.preventDefault();
    if (!input.trim()) return;
    const userMsg = input.trim();
    setInput("");
    setMessages(prev => [...prev, { role: "user", text: userMsg }]);
    setLoading(true);
    try {
      const res = await aiChat(userMsg, "lost_item_reporting");
      setMessages(prev => [...prev, { role: "ai", text: res.data.reply, mode: res.data.mode }]);
    } catch (err) {
      setMessages(prev => [...prev, { role: "ai", text: err.response?.data?.message || "Assistant service is currently unavailable." }]);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ height: 280, display: "flex", flexDirection: "column", background: "rgba(0,0,0,0.35)", borderRadius: 14, overflow: "hidden", border: "1px solid rgba(255,255,255,0.07)" }}>
      <div style={{ flex: 1, overflowY: "auto", padding: 14, display: "flex", flexDirection: "column", gap: 10 }}>
        {messages.map((m, i) => (
          <div key={i} style={{ display: "flex", justifyContent: m.role === "user" ? "flex-end" : "flex-start" }}>
            <div style={{ maxWidth: "82%", padding: "9px 13px", borderRadius: 12, background: m.role === "user" ? "rgba(99,102,241,0.45)" : "rgba(255,255,255,0.07)", color: "#f1f5f9", fontSize: 13, lineHeight: 1.5 }}>
              {m.text}
              {m.mode && <div style={{ fontSize: 10, color: "#94a3b8", marginTop: 4 }}>Source: {m.mode}</div>}
            </div>
          </div>
        ))}
      </div>
      <form onSubmit={send} style={{ padding: 10, borderTop: "1px solid rgba(255,255,255,0.07)", display: "flex", gap: 8 }}>
        <input value={input} onChange={e => setInput(e.target.value)} placeholder="Type your message..." className="form-input" style={{ padding: "8px 12px" }} />
        <button type="submit" disabled={loading} className="btn-primary btn-sm">→</button>
      </form>
    </div>
  );
}

function DemoEnhance() {
  const [input, setInput] = useState("black backpack");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const enhance = async () => {
    if (!input.trim()) return;
    setLoading(true);
    setError("");
    try {
      const res = await enhanceDescription(input, "Bag/Backpack", "Black");
      setResult(res.data);
    } catch (err) {
      setError(err.response?.data?.message || "Enhancement service unavailable.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ background: "rgba(0,0,0,0.35)", borderRadius: 14, padding: 16, border: "1px solid rgba(255,255,255,0.07)" }}>
      <input value={input} onChange={e => setInput(e.target.value)} className="form-input" style={{ marginBottom: 10 }} />
      <button onClick={enhance} disabled={loading} className="btn-primary btn-sm" style={{ width: "100%", justifyContent: "center", marginBottom: 10 }}>
        {loading ? "Formatting..." : "✨ Test Description Helper"}
      </button>
      {error && <div style={{ fontSize: 12, color: "#fca5a5" }}>{error}</div>}
      {result && (
        <div style={{ padding: 12, background: "rgba(139,92,246,0.1)", border: "1px solid rgba(139,92,246,0.25)", borderRadius: 10 }}>
          <div style={{ fontSize: 10, color: "#a78bfa", fontWeight: 700, marginBottom: 6 }}>Source: {result.source}</div>
          <p style={{ fontSize: 13, color: "#e2e8f0", margin: 0, lineHeight: 1.6 }}>{result.enhancedDescription}</p>
        </div>
      )}
    </div>
  );
}

function AIAgentsPage() {
  const [agents, setAgents] = useState([]);
  const [geminiConfigured, setGeminiConfigured] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [expandedId, setExpandedId] = useState(null);

  useEffect(() => {
    getAgentsStatus()
      .then(res => {
        setAgents(Array.isArray(res.data?.agents) ? res.data.agents : []);
        setGeminiConfigured(Boolean(res.data?.geminiConfigured));
      })
      .catch(err => setError(err.response?.data?.message || "Failed to load agent status from backend."))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#070c1a" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          <div style={{ marginBottom: 28 }}>
            <div className="badge badge-cyan" style={{ marginBottom: 12 }}>🤖 Live Capability Status</div>
            <h1 style={{ fontSize: 28, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 8 }}>AI &amp; Automation Modules</h1>
            <p style={{ color: "#64748b", fontSize: 14, maxWidth: 640 }}>
              Real implementation status reported by the backend. Gemini API is currently{" "}
              <strong style={{ color: geminiConfigured ? "#6ee7b7" : "#fcd34d" }}>
                {geminiConfigured ? "CONFIGURED" : "NOT CONFIGURED (rule-based fallbacks active)"}
              </strong>.
            </p>
          </div>

          {error && (
            <div role="alert" style={{ marginBottom: 20, padding: "12px 16px", background: "rgba(239,68,68,0.12)", border: "1px solid rgba(239,68,68,0.3)", borderRadius: 12, color: "#fca5a5", fontSize: 13 }}>
              {error}
            </div>
          )}

          {loading ? (
            <div style={{ textAlign: "center", padding: 60, color: "#64748b" }}>Loading module status...</div>
          ) : (
            <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(300px,1fr))", gap: 18 }}>
              {agents.map(agent => {
                const st = STATUS_STYLE[agent.status] || STATUS_STYLE.UNAVAILABLE;
                const hasDemo = agent.id === 1 || agent.id === 3;
                return (
                  <div key={agent.id} className="glass-card" style={{ padding: 22 }}>
                    <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 10, marginBottom: 12 }}>
                      <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
                        <div style={{ width: 42, height: 42, borderRadius: 12, background: st.bg, border: `1px solid ${st.border}`, display: "flex", alignItems: "center", justifyContent: "center", fontSize: 20 }}>
                          {AGENT_ICONS[agent.id] || "🤖"}
                        </div>
                        <div>
                          <div style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9" }}>{agent.name}</div>
                          <div style={{ fontSize: 10, color: "#64748b", marginTop: 2 }}>{agent.mode}</div>
                        </div>
                      </div>
                      <span style={{ padding: "3px 9px", borderRadius: 16, fontSize: 10, fontWeight: 700, color: st.color, background: st.bg, border: `1px solid ${st.border}` }}>
                        {st.label}
                      </span>
                    </div>
                    <p style={{ fontSize: 13, color: "#94a3b8", lineHeight: 1.6, marginBottom: hasDemo ? 12 : 0 }}>{agent.description}</p>
                    {hasDemo && (
                      <>
                        <button onClick={() => setExpandedId(expandedId === agent.id ? null : agent.id)} className="btn-secondary btn-sm">
                          {expandedId === agent.id ? "Hide Helper Test" : "Try Helper"}
                        </button>
                        {expandedId === agent.id && (
                          <div style={{ marginTop: 12 }}>
                            {agent.id === 1 ? <DemoChat /> : <DemoEnhance />}
                          </div>
                        )}
                      </>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </main>
    </div>
  );
}

export default AIAgentsPage;
