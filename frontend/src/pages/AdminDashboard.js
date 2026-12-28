import { useCallback, useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import StatsCard from "../components/StatsCard";
import { getAnalytics } from "../api/analyticsApi";
import { getAllUsers, deleteUser } from "../api/userApi";
import { findMatches } from "../api/matchApi";
import { getAllClaims, updateClaimStatus, markClaimReturned } from "../api/claimApi";
import { getAgentsStatus } from "../api/aiApi";

const STATUS_BADGE = {
  IMPLEMENTED: { cls: "badge-success", label: "IMPLEMENTED" },
  PARTIAL:     { cls: "badge-warning", label: "RULE-BASED" },
  UNAVAILABLE: { cls: "badge-danger",  label: "UNAVAILABLE" },
};

function AdminDashboard() {
  const location = useLocation();
  const navigate = useNavigate();

  const activeTab = location.pathname === "/admin/users"
    ? "users"
    : location.pathname === "/admin/claims"
    ? "claims"
    : "overview";

  const [analytics, setAnalytics] = useState({});
  const [users, setUsers] = useState([]);
  const [claims, setClaims] = useState([]);
  const [agents, setAgents] = useState([]);
  const [userSearch, setUserSearch] = useState("");
  const [claimFilter, setClaimFilter] = useState("ALL");
  const [remarksByClaim, setRemarksByClaim] = useState({});
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [runningMatch, setRunningMatch] = useState(false);
  const [busyClaimId, setBusyClaimId] = useState(null);
  const [busyUserId, setBusyUserId] = useState(null);
  const [toast, setToast] = useState(null);

  const showToast = useCallback((msg, type = "success") => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3500);
  }, []);

  const loadAll = useCallback(async () => {
    setLoadError("");
    try {
      const [aRes, uRes, cRes, agRes] = await Promise.allSettled([
        getAnalytics(), getAllUsers(), getAllClaims(), getAgentsStatus(),
      ]);
      if (aRes.status === "fulfilled") setAnalytics(aRes.value.data || {});
      if (uRes.status === "fulfilled") setUsers(Array.isArray(uRes.value.data) ? uRes.value.data : []);
      if (cRes.status === "fulfilled") setClaims(Array.isArray(cRes.value.data) ? cRes.value.data : []);
      if (agRes.status === "fulfilled") setAgents(Array.isArray(agRes.value.data?.agents) ? agRes.value.data.agents : []);
      if (aRes.status === "rejected" || uRes.status === "rejected" || cRes.status === "rejected") {
        setLoadError("Some administrator data could not be loaded.");
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { loadAll(); }, [loadAll]);

  const triggerMatching = async () => {
    setRunningMatch(true);
    try {
      const res = await findMatches();
      showToast(`Found ${res.data?.data ?? 0} new potential matches`, "success");
      await loadAll();
    } catch (err) {
      showToast(err.response?.data?.message || "Matching run failed", "error");
    } finally {
      setRunningMatch(false);
    }
  };

  const handleClaimAction = async (id, status) => {
    setBusyClaimId(id);
    try {
      const remarks = (remarksByClaim[id] || "").trim() || (status === "APPROVED" ? "Approved by administrator" : "Rejected by administrator");
      await updateClaimStatus(id, status, remarks);
      showToast(`Claim ${status.toLowerCase()} successfully`, "success");
      setRemarksByClaim(prev => ({ ...prev, [id]: "" }));
      await loadAll();
    } catch (err) {
      showToast(err.response?.data?.message || "Claim update failed", "error");
    } finally {
      setBusyClaimId(null);
    }
  };

  const handleMarkReturned = async (id) => {
    setBusyClaimId(id);
    try {
      const remarks = (remarksByClaim[id] || "").trim() || "Item handed over to verified owner";
      await markClaimReturned(id, remarks);
      showToast("Item marked as returned", "success");
      await loadAll();
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to mark item returned", "error");
    } finally {
      setBusyClaimId(null);
    }
  };

  const handleDeleteUser = async (user) => {
    if (!window.confirm(`Delete student account "${user.name}"? This only succeeds if they have no associated items, claims, or notifications.`)) {
      return;
    }
    setBusyUserId(user.id);
    try {
      await deleteUser(user.id);
      showToast("User deleted", "success");
      await loadAll();
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to delete user", "error");
    } finally {
      setBusyUserId(null);
    }
  };

  const a = analytics;
  const filteredUsers = users.filter(u => {
    const q = userSearch.trim().toLowerCase();
    if (!q) return true;
    return [u.name, u.email, u.regNo, u.role].some(v => v?.toLowerCase().includes(q));
  });
  const filteredClaims = claimFilter === "ALL" ? claims : claims.filter(c => c.status === claimFilter);

  const TABS = [
    { id: "overview", label: "Overview", path: "/admin" },
    { id: "users",    label: `Users (${users.length})`, path: "/admin/users" },
    { id: "claims",   label: `Claims (${claims.length})`, path: "/admin/claims" },
  ];

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#0a0f1e" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          {/* Header */}
          <div style={{ marginBottom: 24 }}>
            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 16 }}>
              <div>
                <div className="badge badge-warning" style={{ marginBottom: 8 }}>⚡ Admin Panel</div>
                <h1 style={{ fontSize: 28, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 6 }}>System Dashboard</h1>
                <p style={{ color: "#64748b", fontSize: 14 }}>Real-time statistics, user management, and claim verification.</p>
              </div>
              <button onClick={triggerMatching} disabled={runningMatch} style={{ padding: "12px 24px", background: runningMatch ? "rgba(99,102,241,0.3)" : "linear-gradient(135deg,#6366f1,#8b5cf6)", color: "white", border: "none", borderRadius: 12, fontSize: 14, fontWeight: 700, cursor: runningMatch ? "not-allowed" : "pointer", display: "flex", alignItems: "center", gap: 8 }}>
                {runningMatch ? <><div className="spinner" />Scanning...</> : <>🤖 Run Matching</>}
              </button>
            </div>
          </div>

          {/* Section Tabs */}
          <div style={{ display: "flex", gap: 8, marginBottom: 24, flexWrap: "wrap" }}>
            {TABS.map(tab => (
              <button
                key={tab.id}
                onClick={() => navigate(tab.path)}
                style={{
                  padding: "9px 18px",
                  background: activeTab === tab.id ? "rgba(99,102,241,0.22)" : "rgba(255,255,255,0.04)",
                  color: activeTab === tab.id ? "#c7d2fe" : "#64748b",
                  border: `1px solid ${activeTab === tab.id ? "rgba(99,102,241,0.45)" : "rgba(255,255,255,0.08)"}`,
                  borderRadius: 10,
                  fontSize: 13,
                  fontWeight: 600,
                  cursor: "pointer",
                }}
              >
                {tab.label}
              </button>
            ))}
          </div>

          {loadError && (
            <div role="alert" style={{ marginBottom: 20, padding: "12px 16px", background: "rgba(239,68,68,0.12)", border: "1px solid rgba(239,68,68,0.3)", borderRadius: 12, color: "#fca5a5", fontSize: 13 }}>
              {loadError}
            </div>
          )}

          {/* Overview Tab */}
          {activeTab === "overview" && (
            <>
              <div className="stats-grid animate-fade-in">
                <StatsCard icon="👥" label="Total Users" value={loading ? "—" : a.totalUsers || 0} color="#6366f1" delay={0} />
                <StatsCard icon="📦" label="Lost Items" value={loading ? "—" : a.totalLostItems || 0} sublabel={`${a.openLostItems || 0} open`} color="#f59e0b" delay={80} />
                <StatsCard icon="🔍" label="Found Items" value={loading ? "—" : a.totalFoundItems || 0} sublabel={`${a.openFoundItems || 0} open`} color="#10b981" delay={160} />
                <StatsCard icon="🤖" label="Potential Matches" value={loading ? "—" : a.totalMatches || 0} sublabel={`${a.confirmedMatches || 0} confirmed`} color="#8b5cf6" delay={240} />
                <StatsCard icon="📋" label="Claims" value={loading ? "—" : a.totalClaims || 0} sublabel={`${a.pendingClaims || 0} pending`} color="#22d3ee" delay={320} />
                <StatsCard icon="✅" label="Recovery Rate" value={loading ? "—" : `${a.recoveryRate || 0}%`} sublabel={`${a.recoveredItems || 0} recovered`} color="#10b981" delay={400} />
              </div>

              <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(300px,1fr))", gap: 24, marginBottom: 28 }}>
                {/* Actual AI / Module Status */}
                <div className="glass-card" style={{ padding: 0, overflow: "hidden" }}>
                  <div style={{ padding: "20px 24px", borderBottom: "1px solid rgba(255,255,255,0.06)" }}>
                    <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>🤖 System Capability Status</h3>
                  </div>
                  <div style={{ padding: "8px 0" }}>
                    {agents.map(agent => {
                      const sb = STATUS_BADGE[agent.status] || STATUS_BADGE.UNAVAILABLE;
                      return (
                        <div key={agent.id} style={{ padding: "10px 24px", display: "flex", alignItems: "center", gap: 12, borderBottom: "1px solid rgba(255,255,255,0.03)" }}>
                          <div style={{ flex: 1 }}>
                            <div style={{ fontSize: 13, fontWeight: 600, color: "#f1f5f9" }}>{agent.name}</div>
                            <div style={{ fontSize: 11, color: "#64748b" }}>{agent.description}</div>
                          </div>
                          <span className={`badge ${sb.cls}`} style={{ fontSize: 10 }}>{sb.label}</span>
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Live Database Breakdown */}
                <div className="glass-card" style={{ padding: 24 }}>
                  <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 20 }}>📊 Live Database Metrics</h3>
                  {[
                    { label: "Recovery Rate", value: a.recoveryRate || 0, color: "#10b981" },
                    { label: "Avg Match Similarity", value: a.avgMatchConfidence || 0, color: "#6366f1" },
                    { label: "Claim Approval Rate", value: a.claimApprovalRate || 0, color: "#8b5cf6" },
                    { label: "Items with Photos", value: a.itemsWithImagesPct || 0, color: "#22d3ee" },
                  ].map((item, i) => (
                    <div key={i} style={{ marginBottom: 18 }}>
                      <div style={{ display: "flex", justifyContent: "space-between", marginBottom: 6 }}>
                        <span style={{ fontSize: 12, color: "#94a3b8", fontWeight: 500 }}>{item.label}</span>
                        <span style={{ fontSize: 12, color: "#f1f5f9", fontWeight: 700 }}>{item.value}%</span>
                      </div>
                      <div style={{ height: 8, background: "rgba(255,255,255,0.06)", borderRadius: 4, overflow: "hidden" }}>
                        <div style={{ height: "100%", width: `${Math.min(100, Math.max(0, item.value))}%`, background: `linear-gradient(90deg,${item.color},${item.color}99)`, borderRadius: 4, transition: "width 0.8s ease" }} />
                      </div>
                    </div>
                  ))}
                  <div style={{ marginTop: 20, padding: 14, background: "rgba(16,185,129,0.08)", border: "1px solid rgba(16,185,129,0.15)", borderRadius: 12, fontSize: 12, color: "#94a3b8" }}>
                    Claimed items: <strong style={{ color: "#f1f5f9" }}>{a.claimedFoundItems || 0}</strong> · Returned items: <strong style={{ color: "#6ee7b7" }}>{a.returnedFoundItems || 0}</strong> · Recovered lost items: <strong style={{ color: "#6ee7b7" }}>{a.recoveredItems || 0}</strong>
                  </div>
                </div>
              </div>
            </>
          )}

          {/* Users Tab (all users + search + safe delete) */}
          {(activeTab === "users" || activeTab === "overview") && (
            <div className="glass-card" style={{ padding: 0, overflow: "hidden", marginBottom: 28 }}>
              <div style={{ padding: "20px 24px", borderBottom: "1px solid rgba(255,255,255,0.06)", display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap" }}>
                <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>👥 Registered Users</h3>
                <div style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
                  <input
                    value={userSearch}
                    onChange={e => setUserSearch(e.target.value)}
                    placeholder="Filter users..."
                    className="form-input"
                    style={{ width: 200, padding: "7px 12px", fontSize: 12 }}
                  />
                  <span className="badge badge-primary">{filteredUsers.length} shown</span>
                </div>
              </div>
              <div style={{ overflowX: "auto" }}>
                <table className="data-table" style={{ minWidth: 680 }}>
                  <thead><tr><th>#</th><th>Name</th><th>Email</th><th>Reg. No</th><th>Role</th><th>Joined</th><th>Action</th></tr></thead>
                  <tbody>
                    {filteredUsers.length === 0 ? (
                      <tr><td colSpan={7} style={{ textAlign: "center", color: "#64748b", padding: 28 }}>No users match your filter.</td></tr>
                    ) : filteredUsers.map((u, i) => (
                      <tr key={u.id}>
                        <td style={{ color: "#475569", fontWeight: 600 }}>{i + 1}</td>
                        <td style={{ color: "#f1f5f9", fontWeight: 500 }}>{u.name}</td>
                        <td>{u.email}</td>
                        <td>{u.regNo || "—"}</td>
                        <td><span className={`badge ${u.role === "ADMIN" ? "badge-warning" : "badge-primary"}`} style={{ fontSize: 10 }}>{u.role}</span></td>
                        <td>{u.createdAt ? new Date(u.createdAt).toLocaleDateString() : "—"}</td>
                        <td>
                          {u.role !== "ADMIN" ? (
                            <button
                              onClick={() => handleDeleteUser(u)}
                              disabled={busyUserId === u.id}
                              className="btn-danger"
                              style={{ padding: "5px 10px", fontSize: 11 }}
                            >
                              {busyUserId === u.id ? "..." : "Delete"}
                            </button>
                          ) : (
                            <span style={{ fontSize: 11, color: "#475569" }}>Protected</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Claims Tab (all claims, filterable, custom remarks, approve/reject/return) */}
          {(activeTab === "claims" || activeTab === "overview") && (
            <div className="glass-card" style={{ padding: 0, overflow: "hidden" }}>
              <div style={{ padding: "20px 24px", borderBottom: "1px solid rgba(255,255,255,0.06)", display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap" }}>
                <h3 style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif" }}>📋 Claim Requests</h3>
                <div style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
                  {["ALL", "PENDING", "APPROVED", "REJECTED"].map(f => (
                    <button
                      key={f}
                      onClick={() => setClaimFilter(f)}
                      style={{
                        padding: "5px 12px",
                        background: claimFilter === f ? "rgba(99,102,241,0.2)" : "rgba(255,255,255,0.04)",
                        color: claimFilter === f ? "#a5b4fc" : "#64748b",
                        border: `1px solid ${claimFilter === f ? "rgba(99,102,241,0.4)" : "rgba(255,255,255,0.08)"}`,
                        borderRadius: 16,
                        fontSize: 11,
                        fontWeight: 600,
                        cursor: "pointer",
                      }}
                    >
                      {f}
                    </button>
                  ))}
                </div>
              </div>
              {filteredClaims.length === 0 ? (
                <div style={{ padding: 36, textAlign: "center", color: "#64748b", fontSize: 13 }}>No claims found for this filter.</div>
              ) : (
                <div>
                  {filteredClaims.map((claim, i) => (
                    <div key={claim.id} style={{ padding: "18px 24px", borderBottom: i < filteredClaims.length - 1 ? "1px solid rgba(255,255,255,0.05)" : "none", display: "flex", flexDirection: "column", gap: 10 }}>
                      <div style={{ display: "flex", alignItems: "flex-start", justifyContent: "space-between", gap: 14, flexWrap: "wrap" }}>
                        <div style={{ flex: 1, minWidth: 240 }}>
                          <div style={{ fontSize: 14, fontWeight: 700, color: "#f1f5f9", marginBottom: 4 }}>
                            #{claim.id} · {claim.claimant?.name || "Unknown"} ({claim.claimant?.email || "—"}) → "{claim.foundItem?.itemName || "Unknown item"}"
                          </div>
                          <div style={{ fontSize: 12, color: "#64748b", marginBottom: 6 }}>
                            Item status: <strong style={{ color: "#cbd5e1" }}>{claim.foundItem?.status || "OPEN"}</strong>
                            {claim.claimant?.regNo && ` · Reg: ${claim.claimant.regNo}`}
                            {claim.createdAt && ` · Submitted: ${new Date(claim.createdAt).toLocaleDateString()}`}
                          </div>
                          <div style={{ fontSize: 12, color: "#cbd5e1", background: "rgba(255,255,255,0.03)", border: "1px solid rgba(255,255,255,0.06)", borderRadius: 8, padding: "8px 12px", lineHeight: 1.5 }}>
                            {claim.verificationDetails}
                          </div>
                          {claim.adminRemarks && (
                            <div style={{ fontSize: 11, color: "#94a3b8", marginTop: 6 }}>Previous remarks: {claim.adminRemarks}</div>
                          )}
                        </div>
                        <span className={`badge ${claim.status === "APPROVED" ? "badge-success" : claim.status === "REJECTED" ? "badge-danger" : "badge-warning"}`}>
                          {claim.status}
                        </span>
                      </div>

                      {(claim.status === "PENDING" || (claim.status === "APPROVED" && claim.foundItem?.status !== "RETURNED")) && (
                        <div style={{ display: "flex", gap: 8, flexWrap: "wrap", alignItems: "center" }}>
                          <input
                            className="form-input"
                            style={{ flex: 1, minWidth: 200, padding: "8px 12px", fontSize: 12 }}
                            placeholder="Optional admin remarks..."
                            value={remarksByClaim[claim.id] || ""}
                            onChange={e => setRemarksByClaim(prev => ({ ...prev, [claim.id]: e.target.value }))}
                          />
                          {claim.status === "PENDING" && (
                            <>
                              <button onClick={() => handleClaimAction(claim.id, "APPROVED")} disabled={busyClaimId === claim.id} className="btn-success" style={{ padding: "8px 14px", fontSize: 12 }}>
                                ✅ Approve
                              </button>
                              <button onClick={() => handleClaimAction(claim.id, "REJECTED")} disabled={busyClaimId === claim.id} className="btn-danger" style={{ padding: "8px 14px", fontSize: 12 }}>
                                ❌ Reject
                              </button>
                            </>
                          )}
                          {claim.status === "APPROVED" && claim.foundItem?.status !== "RETURNED" && (
                            <button onClick={() => handleMarkReturned(claim.id)} disabled={busyClaimId === claim.id} className="btn-primary" style={{ padding: "8px 14px", fontSize: 12 }}>
                              📦 Mark Returned
                            </button>
                          )}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>
      </main>

      {toast && <div className={`toast toast-${toast.type}`}>{toast.msg}</div>}
    </div>
  );
}

export default AdminDashboard;
