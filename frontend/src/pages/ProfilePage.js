import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import { getMyLostItems } from "../api/lostItemApi";
import { getMyFoundItems } from "../api/foundItemApi";
import { getMyClaims } from "../api/claimApi";
import { getCurrentUser, updateCurrentUser } from "../api/userApi";
import { getAgentsStatus } from "../api/aiApi";

const STATUS_BADGE = {
  IMPLEMENTED: { color: "#10b981", label: "ACTIVE" },
  PARTIAL:     { color: "#f59e0b", label: "RULE-BASED" },
  UNAVAILABLE: { color: "#94a3b8", label: "PLANNED" },
};

function ProfilePage() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState({
    name: localStorage.getItem("userName") || "User",
    email: localStorage.getItem("userEmail") || "",
    regNo: "",
    phone: "",
    role: localStorage.getItem("role") || "STUDENT",
  });
  const [form, setForm] = useState({ name: "", regNo: "", phone: "" });
  const [stats, setStats] = useState({ lost: 0, found: 0, claims: 0 });
  const [agents, setAgents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [editMode, setEditMode] = useState(false);
  const [error, setError] = useState("");
  const [toast, setToast] = useState(null);

  const showToast = (msg, type = "success") => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3500);
  };

  useEffect(() => {
    Promise.allSettled([
      getCurrentUser(),
      getMyLostItems(),
      getMyFoundItems(),
      getMyClaims(),
      getAgentsStatus(),
    ])
      .then(([u, l, f, c, a]) => {
        if (u.status === "fulfilled" && u.value?.data) {
          const data = u.value.data;
          setProfile({
            name: data.name || "",
            email: data.email || "",
            regNo: data.regNo || "",
            phone: data.phone || "",
            role: data.role || "STUDENT",
          });
          setForm({
            name: data.name || "",
            regNo: data.regNo || "",
            phone: data.phone || "",
          });
          localStorage.setItem("userName", data.name || "");
          localStorage.setItem("userEmail", data.email || "");
          localStorage.setItem("role", data.role || "STUDENT");
        } else {
          setError("Could not load full profile details from server.");
        }
        setStats({
          lost:   l.status === "fulfilled" && Array.isArray(l.value.data) ? l.value.data.length : 0,
          found:  f.status === "fulfilled" && Array.isArray(f.value.data) ? f.value.data.length : 0,
          claims: c.status === "fulfilled" && Array.isArray(c.value.data) ? c.value.data.length : 0,
        });
        if (a.status === "fulfilled" && Array.isArray(a.value.data?.agents)) {
          setAgents(a.value.data.agents);
        }
      })
      .finally(() => setLoading(false));
  }, []);

  const handleSave = async () => {
    if (form.name.trim().length < 2) {
      showToast("Name must be at least 2 characters", "error");
      return;
    }
    setSaving(true);
    try {
      const res = await updateCurrentUser({
        name: form.name.trim(),
        regNo: form.regNo.trim(),
        phone: form.phone.trim(),
      });
      const updated = res.data;
      setProfile((prev) => ({
        ...prev,
        name: updated.name || form.name.trim(),
        regNo: updated.regNo || "",
        phone: updated.phone || "",
      }));
      localStorage.setItem("userName", updated.name || form.name.trim());
      setEditMode(false);
      showToast("Profile updated successfully", "success");
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to save profile changes", "error");
    } finally {
      setSaving(false);
    }
  };

  const initials = (profile.name || "U")
    .split(" ")
    .filter(Boolean)
    .map(w => w[0])
    .join("")
    .toUpperCase()
    .slice(0, 2);
  const isAdmin = profile.role === "ADMIN";

  const ACTIVITIES = [
    { icon: "📦", label: "Lost items reported", value: stats.lost, color: "#6366f1" },
    { icon: "🔍", label: "Found items reported", value: stats.found, color: "#10b981" },
    { icon: "📋", label: "Claims submitted", value: stats.claims, color: "#f59e0b" },
  ];

  const QUICK_LINKS = [
    { icon: "📦", label: "My Lost Items",    path: "/lost-items",   color: "#6366f1" },
    { icon: "🔍", label: "My Found Items",   path: "/found-items",  color: "#10b981" },
    { icon: "🤖", label: "AI Matches",       path: "/matches",      color: "#8b5cf6" },
    { icon: "📋", label: "My Claims",        path: "/claims",       color: "#f59e0b" },
    { icon: "🔔", label: "Notifications",    path: "/notifications",color: "#22d3ee" },
    { icon: "🧠", label: "AI Agents",        path: "/ai-agents",    color: "#ec4899" },
  ];

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#0a0f1e" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          {error && (
            <div role="alert" style={{ marginBottom: 18, padding: "12px 16px", background: "rgba(239,68,68,0.12)", border: "1px solid rgba(239,68,68,0.3)", borderRadius: 12, color: "#fca5a5", fontSize: 13 }}>
              {error}
            </div>
          )}

          <div className="glass-card animate-fade-in" style={{ padding: 0, overflow: "hidden", marginBottom: 28 }}>
            <div style={{ height: 120, background: "linear-gradient(135deg,#6366f1 0%,#8b5cf6 50%,#22d3ee 100%)", position: "relative", overflow: "hidden" }}>
              <div style={{ position: "absolute", width: 200, height: 200, borderRadius: "50%", background: "rgba(255,255,255,0.05)", top: -60, right: -40 }} />
              <div style={{ position: "absolute", width: 120, height: 120, borderRadius: "50%", background: "rgba(255,255,255,0.07)", bottom: -30, left: 60 }} />
            </div>

            <div style={{ padding: "0 32px 28px", marginTop: -48, position: "relative" }}>
              <div style={{ display: "flex", alignItems: "flex-end", gap: 20, flexWrap: "wrap" }}>
                <div style={{
                  width: 80, height: 80, borderRadius: "50%",
                  background: "linear-gradient(135deg,#6366f1,#8b5cf6)",
                  border: "4px solid #0a0f1e",
                  display: "flex", alignItems: "center", justifyContent: "center",
                  fontSize: 28, fontWeight: 800, color: "white",
                  fontFamily: "'Space Grotesk',sans-serif",
                  flexShrink: 0
                }}>
                  {initials}
                </div>

                <div style={{ flex: 1, paddingBottom: 4, minWidth: 220 }}>
                  {editMode ? (
                    <div style={{ display: "grid", gap: 10, maxWidth: 420 }}>
                      <input
                        value={form.name}
                        onChange={e => setForm({ ...form, name: e.target.value })}
                        placeholder="Full name"
                        className="form-input"
                      />
                      <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 8 }}>
                        <input
                          value={form.regNo}
                          onChange={e => setForm({ ...form, regNo: e.target.value })}
                          placeholder="Reg. No"
                          className="form-input"
                        />
                        <input
                          value={form.phone}
                          onChange={e => setForm({ ...form, phone: e.target.value })}
                          placeholder="Phone"
                          className="form-input"
                        />
                      </div>
                      <div style={{ display: "flex", gap: 8 }}>
                        <button onClick={handleSave} disabled={saving} className="btn-primary" style={{ padding: "8px 18px", fontSize: 13 }}>
                          {saving ? "Saving..." : "Save Changes"}
                        </button>
                        <button onClick={() => { setForm({ name: profile.name, regNo: profile.regNo, phone: profile.phone }); setEditMode(false); }} className="btn-secondary" style={{ padding: "8px 18px", fontSize: 13 }}>
                          Cancel
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div style={{ display: "flex", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
                      <h1 style={{ fontSize: 22, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>{profile.name}</h1>
                      <button onClick={() => setEditMode(true)} style={{ padding: "4px 12px", background: "rgba(99,102,241,0.15)", color: "#a5b4fc", border: "1px solid rgba(99,102,241,0.3)", borderRadius: 20, fontSize: 12, cursor: "pointer", fontWeight: 600 }}>✏️ Edit Profile</button>
                    </div>
                  )}
                  <div style={{ display: "flex", alignItems: "center", gap: 10, marginTop: 6, flexWrap: "wrap" }}>
                    {profile.email && <span style={{ fontSize: 13, color: "#64748b" }}>📧 {profile.email}</span>}
                    <span className={`badge ${isAdmin ? "badge-warning" : "badge-primary"}`} style={{ fontSize: 11 }}>
                      {isAdmin ? "⚡ Admin" : "👤 Student"}
                    </span>
                  </div>
                </div>

                <button
                  onClick={() => { localStorage.clear(); navigate("/"); }}
                  className="btn-danger"
                  style={{ padding: "10px 20px", fontSize: 13 }}
                >
                  🚪 Sign Out
                </button>
              </div>
            </div>
          </div>

          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(200px,1fr))", gap: 16, marginBottom: 28 }}>
            {ACTIVITIES.map((a, i) => (
              <div key={i} className="glass-card animate-fade-in-2" style={{ padding: "22px 24px", textAlign: "center" }}>
                <div style={{ fontSize: 28, marginBottom: 10 }}>{a.icon}</div>
                <div style={{ fontSize: 32, fontWeight: 800, color: a.color, fontFamily: "'Space Grotesk',sans-serif" }}>
                  {loading ? "—" : a.value}
                </div>
                <div style={{ fontSize: 12, color: "#64748b", marginTop: 6 }}>{a.label}</div>
              </div>
            ))}
          </div>

          <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(300px,1fr))", gap: 24, marginBottom: 28 }}>
            <div className="glass-card animate-fade-in-3" style={{ padding: 24 }}>
              <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 20 }}>
                👤 Account Information
              </h3>
              {[
                { label: "Full Name", value: profile.name },
                { label: "Email",     value: profile.email || "Not set" },
                { label: "Reg. No",   value: profile.regNo || "Not set" },
                { label: "Phone",     value: profile.phone || "Not set" },
                { label: "Role",      value: isAdmin ? "Administrator" : "Student" },
              ].map((row, i) => (
                <div key={i} style={{ display: "flex", justifyContent: "space-between", alignItems: "center", padding: "12px 0", borderBottom: i < 4 ? "1px solid rgba(255,255,255,0.05)" : "none" }}>
                  <span style={{ fontSize: 13, color: "#64748b", fontWeight: 500 }}>{row.label}</span>
                  <span style={{ fontSize: 13, color: "#f1f5f9", fontWeight: 600 }}>{row.value}</span>
                </div>
              ))}
            </div>

            <div className="glass-card animate-fade-in-3" style={{ padding: 24 }}>
              <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 20 }}>
                ⚡ Quick Access
              </h3>
              <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 10 }}>
                {QUICK_LINKS.map((link, i) => (
                  <div
                    key={i}
                    onClick={() => navigate(link.path)}
                    style={{
                      padding: "14px 12px", background: `${link.color}10`, border: `1px solid ${link.color}25`,
                      borderRadius: 12, cursor: "pointer", transition: "all 0.2s", textAlign: "center"
                    }}
                  >
                    <div style={{ fontSize: 20, marginBottom: 6 }}>{link.icon}</div>
                    <div style={{ fontSize: 12, fontWeight: 600, color: "#94a3b8" }}>{link.label}</div>
                  </div>
                ))}
              </div>
            </div>
          </div>

          {agents.length > 0 && (
            <div className="glass-card animate-fade-in-4" style={{ padding: 24 }}>
              <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 16 }}>
                🤖 System Capabilities Status
              </h3>
              <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(200px,1fr))", gap: 12 }}>
                {agents.map((agent) => {
                  const badge = STATUS_BADGE[agent.status] || STATUS_BADGE.UNAVAILABLE;
                  return (
                    <div key={agent.id} style={{ display: "flex", alignItems: "center", gap: 10, padding: "10px 14px", background: "rgba(255,255,255,0.03)", borderRadius: 10, border: "1px solid rgba(255,255,255,0.06)" }}>
                      <div style={{ width: 8, height: 8, borderRadius: "50%", background: badge.color, flexShrink: 0 }} />
                      <span style={{ fontSize: 12, color: "#94a3b8", fontWeight: 500 }}>{agent.name}</span>
                      <span style={{ marginLeft: "auto", fontSize: 10, fontWeight: 700, color: badge.color }}>{badge.label}</span>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      </main>
      {toast && <div className={`toast toast-${toast.type}`}>{toast.msg}</div>}
    </div>
  );
}

export default ProfilePage;
