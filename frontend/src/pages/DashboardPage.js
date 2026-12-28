import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import StatsCard from "../components/StatsCard";
import { getMyLostItems } from "../api/lostItemApi";
import { getMyFoundItems } from "../api/foundItemApi";
import { getAllMatches } from "../api/matchApi";
import { getUnreadCount, getMyNotifications } from "../api/notificationApi";
import { getMyAnalytics } from "../api/analyticsApi";

const STATUS_MAP = {
  OPEN:      { cls: "badge-warning", label: "Open" },
  MATCHED:   { cls: "badge-primary", label: "Matched" },
  RECOVERED: { cls: "badge-success", label: "Recovered" },
  PENDING:   { cls: "badge-warning", label: "Pending" },
  CONFIRMED: { cls: "badge-success", label: "Confirmed" },
  REJECTED:  { cls: "badge-danger",  label: "Rejected" },
};

const NOTIF_ICONS = { MATCH: "🤖", CLAIM: "📋", INFO: "ℹ️", ALERT: "⚠️" };
const NOTIF_COLORS = { MATCH: "#6366f1", CLAIM: "#f59e0b", INFO: "#22d3ee", ALERT: "#ef4444" };

const QUICK_ACTIONS = [
  { icon: "📦", title: "Report Lost",   desc: "Lost something on campus?", path: "/lost-items",  color: "#6366f1" },
  { icon: "🔍", title: "Report Found",  desc: "Found something? Help reunite it.", path: "/found-items", color: "#10b981" },
  { icon: "🤖", title: "AI Matches",    desc: "Review your potential matches.", path: "/matches",     color: "#8b5cf6" },
  { icon: "🔎", title: "Search Items",  desc: "Search campus lost & found items.", path: "/search",  color: "#22d3ee" },
];

function SkeletonLine({ w = "100%", h = 14, mb = 0 }) {
  return <div className="skeleton" style={{ width: w, height: h, marginBottom: mb, borderRadius: 6 }} />;
}

function DashboardPage() {
  const navigate = useNavigate();
  const userName = localStorage.getItem("userName") || "Student";
  const [stats, setStats] = useState({ lostCount: 0, foundCount: 0, matchCount: 0, notifications: 0, recoveryRate: 0 });
  const [recentLost, setRecentLost] = useState([]);
  const [recentMatches, setRecentMatches] = useState([]);
  const [recentNotifications, setRecentNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");

  const hour = new Date().getHours();
  const greeting = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";

  useEffect(() => {
    const loadData = async () => {
      try {
        const [lostRes, foundRes, matchRes, notifCountRes, notifRes, analyticsRes] = await Promise.allSettled([
          getMyLostItems(), getMyFoundItems(), getAllMatches(),
          getUnreadCount(), getMyNotifications(), getMyAnalytics(),
        ]);
        const anyFailed = [lostRes, foundRes, matchRes, notifCountRes, notifRes, analyticsRes].some(r => r.status === "rejected");
        if (anyFailed) {
          setLoadError("Some dashboard data could not be loaded.");
        }
        const lostItems  = lostRes.status  === "fulfilled" && Array.isArray(lostRes.value.data)  ? lostRes.value.data  : [];
        const foundItems = foundRes.status === "fulfilled" && Array.isArray(foundRes.value.data) ? foundRes.value.data : [];
        const matches    = matchRes.status === "fulfilled" && Array.isArray(matchRes.value.data) ? matchRes.value.data : [];
        const notifCount = notifCountRes.status === "fulfilled" ? notifCountRes.value.data.count || 0 : 0;
        const notifs     = notifRes.status === "fulfilled" && Array.isArray(notifRes.value.data) ? notifRes.value.data : [];
        const analytics  = analyticsRes.status === "fulfilled" ? analyticsRes.value.data || {} : {};
        setStats({
          lostCount: lostItems.length,
          foundCount: foundItems.length,
          matchCount: matches.length,
          notifications: notifCount,
          recoveryRate: analytics.recoveryRate || 0,
        });
        setRecentLost(lostItems.slice(0, 4));
        setRecentMatches(matches.slice(0, 4));
        setRecentNotifications(notifs.slice(0, 5));
      } finally {
        setLoading(false);
      }
    };
    loadData();
  }, []);

  const getStatusBadge = (status) => {
    const b = STATUS_MAP[status] || { cls: "badge-primary", label: status };
    return <span className={`badge ${b.cls}`}>{b.label}</span>;
  };

  const matchColor = (pct) => pct >= 80 ? "#10b981" : pct >= 60 ? "#f59e0b" : "#ef4444";

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#070c1a" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          <div style={{ marginBottom: 30, animation: "fadeIn 0.5s ease both" }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 16 }}>
              <div>
                <div style={{ fontSize: 12, fontWeight: 600, color: "#6366f1", letterSpacing: "1px", textTransform: "uppercase", marginBottom: 5 }}>{greeting}</div>
                <h1 style={{ fontSize: 26, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 4 }}>
                  Welcome back, {userName.split(" ")[0]} 👋
                </h1>
                <p style={{ color: "#64748b", fontSize: 14 }}>Here's what's happening with your lost &amp; found items today.</p>
              </div>
              <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
                <button onClick={() => navigate("/lost-items")} className="btn-primary btn-sm">📦 Report Lost</button>
                <button onClick={() => navigate("/found-items")} className="btn-success btn-sm">🔍 Report Found</button>
              </div>
            </div>
          </div>

          {loadError && (
            <div role="alert" style={{ marginBottom: 18, padding: "12px 16px", background: "rgba(245,158,11,0.12)", border: "1px solid rgba(245,158,11,0.3)", borderRadius: 12, color: "#fcd34d", fontSize: 13 }}>
              {loadError}
            </div>
          )}

          <div className="stats-grid">
            <StatsCard icon="📦" label="Lost Items Reported" value={loading ? "—" : stats.lostCount} sublabel="by you" color="#6366f1" delay={0} />
            <StatsCard icon="🔍" label="Found Items Reported" value={loading ? "—" : stats.foundCount} sublabel="by you" color="#10b981" delay={80} />
            <StatsCard icon="🤖" label="My Matches" value={loading ? "—" : stats.matchCount} sublabel="involving your items" color="#8b5cf6" delay={160} />
            <StatsCard icon="🔔" label="Unread Alerts" value={loading ? "—" : stats.notifications} sublabel="awaiting review" color="#f59e0b" delay={240} />
          </div>

          <div className="glass-card animate-fade-in-2" style={{ padding: "22px 26px", marginBottom: 24 }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", marginBottom: 16 }}>
              <div>
                <div style={{ fontSize: 13, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 3 }}>📊 Campus Recovery Rate</div>
                <div style={{ fontSize: 12, color: "#64748b" }}>Calculated from recovered lost items across the campus</div>
              </div>
              <div style={{ textAlign: "right" }}>
                <div style={{ fontSize: 32, fontWeight: 900, fontFamily: "'Space Grotesk',sans-serif", background: "linear-gradient(135deg,#818cf8,#a78bfa)", WebkitBackgroundClip: "text", WebkitTextFillColor: "transparent", backgroundClip: "text" }}>{stats.recoveryRate}%</div>
                <div style={{ fontSize: 11, color: "#64748b", fontWeight: 600 }}>Live database metric</div>
              </div>
            </div>
            <div className="progress-bar" style={{ height: 8 }}>
              <div className="progress-fill" style={{ "--target-width": `${stats.recoveryRate}%`, width: `${stats.recoveryRate}%` }} />
            </div>
          </div>

          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(300px,1fr))", gap: 20, marginBottom: 20 }}>
            <div className="glass-card animate-fade-in-2" style={{ padding: 0, overflow: "hidden" }}>
              <div className="panel-header">
                <h3 style={{ fontSize: 14, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>📦 My Lost Items</h3>
                <button onClick={() => navigate("/lost-items")} style={{ fontSize: 12, color: "#818cf8", background: "none", border: "none", cursor: "pointer", fontWeight: 600 }}>View all →</button>
              </div>
              {loading ? (
                <div style={{ padding: "18px 22px", display: "flex", flexDirection: "column", gap: 12 }}>
                  {[1,2,3].map(i => <SkeletonLine key={i} h={40} />)}
                </div>
              ) : recentLost.length === 0 ? (
                <div style={{ padding: "36px 22px", textAlign: "center" }}>
                  <div style={{ fontSize: 40, marginBottom: 10 }}>📭</div>
                  <p style={{ color: "#475569", fontSize: 13, marginBottom: 14 }}>No lost items reported yet</p>
                  <button onClick={() => navigate("/lost-items")} className="btn-primary btn-sm">+ Report Lost Item</button>
                </div>
              ) : (
                <div>
                  {recentLost.map((item, i) => (
                    <div key={item.id} style={{ padding: "13px 22px", borderBottom: i < recentLost.length - 1 ? "1px solid rgba(255,255,255,0.04)" : "none", display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12 }}>
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <div style={{ fontSize: 14, fontWeight: 600, color: "#f1f5f9", marginBottom: 2, whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>{item.itemName}</div>
                        <div style={{ fontSize: 11, color: "#64748b" }}>📍 {item.location || "Unknown location"}</div>
                      </div>
                      {getStatusBadge(item.status)}
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="glass-card animate-fade-in-3" style={{ padding: 0, overflow: "hidden" }}>
              <div className="panel-header">
                <h3 style={{ fontSize: 14, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>🤖 Potential Matches</h3>
                <button onClick={() => navigate("/matches")} style={{ fontSize: 12, color: "#a78bfa", background: "none", border: "none", cursor: "pointer", fontWeight: 600 }}>View all →</button>
              </div>
              {loading ? (
                <div style={{ padding: "18px 22px", display: "flex", flexDirection: "column", gap: 12 }}>
                  {[1,2,3].map(i => <SkeletonLine key={i} h={40} />)}
                </div>
              ) : recentMatches.length === 0 ? (
                <div style={{ padding: "36px 22px", textAlign: "center" }}>
                  <div style={{ fontSize: 40, marginBottom: 10 }}>🤖</div>
                  <p style={{ color: "#475569", fontSize: 13 }}>No matches yet — report items to check for matches!</p>
                </div>
              ) : (
                <div>
                  {recentMatches.map((match, i) => {
                    const pct = Math.round(match.matchPercentage || 0);
                    const c = matchColor(pct);
                    return (
                      <div key={match.id} style={{ padding: "13px 22px", borderBottom: i < recentMatches.length - 1 ? "1px solid rgba(255,255,255,0.04)" : "none", display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12 }}>
                        <div style={{ flex: 1, minWidth: 0 }}>
                          <div style={{ fontSize: 13, fontWeight: 600, color: "#f1f5f9", marginBottom: 2, whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
                            {match.lostItem?.itemName || "Unknown"} ↔ {match.foundItem?.itemName || "Unknown"}
                          </div>
                          <div style={{ fontSize: 11, color: "#64748b" }}>Match #{match.id}</div>
                        </div>
                        <div style={{ textAlign: "right", flexShrink: 0 }}>
                          <div style={{ fontSize: 18, fontWeight: 800, color: c, fontFamily: "'Space Grotesk',sans-serif" }}>{pct}%</div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>

          <div className="glass-card animate-fade-in-4" style={{ padding: 0, overflow: "hidden", marginBottom: 24 }}>
            <div className="panel-header">
              <h3 style={{ fontSize: 14, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>🔔 Recent Notifications</h3>
              <button onClick={() => navigate("/notifications")} style={{ fontSize: 12, color: "#fcd34d", background: "none", border: "none", cursor: "pointer", fontWeight: 600 }}>View all →</button>
            </div>
            {recentNotifications.length === 0 ? (
              <div style={{ padding: "28px 22px", textAlign: "center", color: "#475569", fontSize: 13 }}>
                You're all caught up! 🎉
              </div>
            ) : (
              <div>
                {recentNotifications.map((n, i) => {
                  const nColor = NOTIF_COLORS[n.type] || "#6366f1";
                  return (
                    <div
                      key={n.id}
                      onClick={() => navigate(n.link || "/notifications")}
                      style={{ padding: "13px 22px", borderBottom: i < recentNotifications.length - 1 ? "1px solid rgba(255,255,255,0.04)" : "none", display: "flex", alignItems: "flex-start", gap: 13, cursor: "pointer" }}
                    >
                      <div style={{ width: 34, height: 34, borderRadius: 9, background: `${nColor}14`, border: `1px solid ${nColor}25`, display: "flex", alignItems: "center", justifyContent: "center", fontSize: 14, flexShrink: 0, marginTop: 1 }}>
                        {NOTIF_ICONS[n.type] || "🔔"}
                      </div>
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <p style={{ fontSize: 13, color: n.isRead ? "#64748b" : "#e2e8f0", lineHeight: 1.5, fontWeight: n.isRead ? 400 : 500, margin: 0 }}>{n.message}</p>
                      </div>
                      {!n.isRead && <div style={{ width: 7, height: 7, borderRadius: "50%", background: "#6366f1", flexShrink: 0, marginTop: 5 }} />}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(180px,1fr))", gap: 14 }} className="animate-fade-in-4">
            {QUICK_ACTIONS.map((action, i) => (
              <div key={i} onClick={() => navigate(action.path)}
                style={{ padding: "20px 18px", background: `${action.color}0e`, border: `1px solid ${action.color}22`, borderRadius: 16, cursor: "pointer", transition: "all 0.22s", textAlign: "center" }}>
                <div style={{ fontSize: 28, marginBottom: 10 }}>{action.icon}</div>
                <div style={{ fontSize: 13, fontWeight: 700, color: "#f1f5f9", marginBottom: 4, fontFamily: "'Space Grotesk',sans-serif" }}>{action.title}</div>
                <div style={{ fontSize: 11, color: "#64748b", lineHeight: 1.4 }}>{action.desc}</div>
              </div>
            ))}
          </div>
        </div>
      </main>
    </div>
  );
}

export default DashboardPage;
