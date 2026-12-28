import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import { getMyNotifications, markAsRead, markAllAsRead } from "../api/notificationApi";

const TYPE_CONFIG = {
  MATCH: { icon: "🤖", color: "#6366f1", bg: "rgba(99,102,241,0.1)", border: "rgba(99,102,241,0.2)", label: "AI Match" },
  CLAIM: { icon: "📋", color: "#f59e0b", bg: "rgba(245,158,11,0.1)", border: "rgba(245,158,11,0.2)", label: "Claim" },
  INFO:  { icon: "ℹ️", color: "#22d3ee", bg: "rgba(34,211,238,0.1)", border: "rgba(34,211,238,0.2)", label: "Info" },
  ALERT: { icon: "⚠️", color: "#ef4444", bg: "rgba(239,68,68,0.1)", border: "rgba(239,68,68,0.2)", label: "Alert" },
};

function timeAgo(dateStr) {
  const diff = Date.now() - new Date(dateStr).getTime();
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return "Just now";
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  return `${days}d ago`;
}

function NotificationsPage() {
  const navigate = useNavigate();
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [filter, setFilter] = useState("ALL");
  const [toast, setToast] = useState(null);

  const showToast = useCallback((msg, type = "success") => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  }, []);

  const loadNotifications = useCallback(async () => {
    setError("");
    try {
      const res = await getMyNotifications();
      setNotifications(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load notifications.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  const handleNotificationClick = async (n) => {
    if (!n.isRead) {
      try {
        await markAsRead(n.id);
        setNotifications(prev => prev.map(item => item.id === n.id ? { ...item, isRead: true } : item));
      } catch (err) {
        showToast(err.response?.data?.message || "Failed to mark notification as read", "error");
      }
    }
    if (n.link && n.link.startsWith("/")) {
      navigate(n.link);
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await markAllAsRead();
      setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
      showToast("All notifications marked as read");
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to mark all read", "error");
    }
  };

  const filtered =
    filter === "ALL"
      ? notifications
      : filter === "UNREAD"
      ? notifications.filter(n => !n.isRead)
      : notifications.filter(n => n.type === filter);
  const unreadCount = notifications.filter(n => !n.isRead).length;

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#0a0f1e" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          <div style={{ marginBottom: 28, animation: "fadeIn 0.5s ease both" }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 16 }}>
              <div>
                <div style={{ display: "flex", alignItems: "center", gap: 10, marginBottom: 4 }}>
                  <h1 style={{ fontSize: 26, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>🔔 Notifications</h1>
                  {unreadCount > 0 && (
                    <span style={{ padding: "2px 10px", background: "rgba(99,102,241,0.2)", color: "#a5b4fc", border: "1px solid rgba(99,102,241,0.3)", borderRadius: 20, fontSize: 12, fontWeight: 700 }}>{unreadCount}</span>
                  )}
                </div>
                <p style={{ color: "#64748b", fontSize: 14 }}>Match alerts, claim updates, and system messages.</p>
              </div>
              {unreadCount > 0 && (
                <button onClick={handleMarkAllRead} style={{ padding: "10px 20px", background: "rgba(99,102,241,0.15)", color: "#a5b4fc", border: "1px solid rgba(99,102,241,0.3)", borderRadius: 10, fontSize: 13, fontWeight: 600, cursor: "pointer" }}>
                  ✓ Mark all read
                </button>
              )}
            </div>
          </div>

          {error && (
            <div role="alert" style={{ marginBottom: 20, padding: "14px 18px", background: "rgba(239,68,68,0.12)", border: "1px solid rgba(239,68,68,0.3)", borderRadius: 12, color: "#fca5a5", fontSize: 13, display: "flex", justifyContent: "space-between", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
              <span>{error}</span>
              <button onClick={loadNotifications} className="btn-secondary btn-sm">Retry</button>
            </div>
          )}

          <div style={{ display: "flex", gap: 8, marginBottom: 24, flexWrap: "wrap" }}>
            {["ALL", "UNREAD", "MATCH", "CLAIM", "INFO", "ALERT"].map(f => (
              <button key={f} onClick={() => setFilter(f)} style={{ padding: "7px 16px", background: filter === f ? "rgba(99,102,241,0.2)" : "rgba(255,255,255,0.04)", color: filter === f ? "#a5b4fc" : "#64748b", border: `1px solid ${filter === f ? "rgba(99,102,241,0.4)" : "rgba(255,255,255,0.07)"}`, borderRadius: 20, fontSize: 12, fontWeight: 600, cursor: "pointer" }}>
                {f}
              </button>
            ))}
          </div>

          {loading ? (
            <div style={{ textAlign: "center", padding: "60px", color: "#64748b" }}>Loading...</div>
          ) : filtered.length === 0 ? (
            <div style={{ textAlign: "center", padding: "80px 0" }}>
              <div style={{ fontSize: 56, marginBottom: 16 }}>🎉</div>
              <h3 style={{ fontSize: 18, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 8 }}>You're all caught up!</h3>
              <p style={{ color: "#64748b", fontSize: 14 }}>No {filter !== "ALL" ? filter.toLowerCase() + " " : ""}notifications yet.</p>
            </div>
          ) : (
            <div className="glass-card" style={{ padding: 0, overflow: "hidden" }}>
              {filtered.map((n, i) => {
                const config = TYPE_CONFIG[n.type] || TYPE_CONFIG.INFO;
                return (
                  <div
                    key={n.id}
                    onClick={() => handleNotificationClick(n)}
                    style={{
                      padding: "16px 24px",
                      display: "flex", alignItems: "flex-start", gap: 14,
                      borderBottom: i < filtered.length - 1 ? "1px solid rgba(255,255,255,0.04)" : "none",
                      background: n.isRead ? "transparent" : "rgba(99,102,241,0.04)",
                      cursor: "pointer",
                      transition: "all 0.2s"
                    }}
                  >
                    <div style={{ width: 40, height: 40, borderRadius: 10, background: config.bg, border: `1px solid ${config.border}`, display: "flex", alignItems: "center", justifyContent: "center", fontSize: 16, flexShrink: 0 }}>
                      {config.icon}
                    </div>
                    <div style={{ flex: 1, minWidth: 0 }}>
                      <div style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 4 }}>
                        <span style={{ fontSize: 11, fontWeight: 700, color: config.color, textTransform: "uppercase", letterSpacing: "0.5px" }}>{config.label}</span>
                        {!n.isRead && <div style={{ width: 6, height: 6, borderRadius: "50%", background: "#6366f1" }} />}
                      </div>
                      <p style={{ fontSize: 14, color: n.isRead ? "#64748b" : "#f1f5f9", lineHeight: 1.6, margin: 0, fontWeight: n.isRead ? 400 : 500 }}>{n.message}</p>
                    </div>
                    <div style={{ fontSize: 11, color: "#64748b", flexShrink: 0, marginTop: 2 }}>{timeAgo(n.createdAt)}</div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </main>

      {toast && <div className={`toast toast-${toast.type}`}>{toast.msg}</div>}
    </div>
  );
}

export default NotificationsPage;
