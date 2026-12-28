import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Sidebar from "../components/Sidebar";
import ClaimModal, {
  CLAIM_STATUS_CONFIG,
  isItemUnavailableForClaim,
} from "../components/ClaimModal";
import { getMyClaims } from "../api/claimApi";

const STATUS_ICONS = { PENDING: "⏳", APPROVED: "✅", REJECTED: "❌" };

function ClaimsPage() {
  const navigate = useNavigate();
  const [claims, setClaims] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [expandedId, setExpandedId] = useState(null);
  const [resubmitClaim, setResubmitClaim] = useState(null);
  const [toast, setToast] = useState(null);

  const showToast = useCallback((msg, type = "success") => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3500);
  }, []);

  const loadClaims = useCallback(async () => {
    setError("");
    try {
      const res = await getMyClaims();
      setClaims(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load your claims. Please try again.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  // Identify latest claim per foundItem to decide if resubmission is permitted
  const hasActiveClaimForItem = (foundItemId) =>
    claims.some(c => c.foundItem?.id === foundItemId && (c.status === "PENDING" || c.status === "APPROVED"));

  return (
    <div style={{ display: "flex", minHeight: "100vh", background: "#0a0f1e" }}>
      <Sidebar />
      <main className="main-with-sidebar">
        <div className="page-content">
          <div style={{ marginBottom: 28, animation: "fadeIn 0.5s ease both" }}>
            <h1 style={{ fontSize: 26, fontWeight: 800, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 6 }}>📋 My Claims</h1>
            <p style={{ color: "#64748b", fontSize: 14 }}>Track the status of your item claims and resubmit rejected requests with stronger proof.</p>
          </div>

          {error && (
            <div role="alert" style={{ marginBottom: 20, padding: "14px 18px", background: "rgba(239,68,68,0.12)", border: "1px solid rgba(239,68,68,0.3)", borderRadius: 12, color: "#fca5a5", fontSize: 13, display: "flex", justifyContent: "space-between", alignItems: "center", gap: 12, flexWrap: "wrap" }}>
              <span>{error}</span>
              <button onClick={loadClaims} className="btn-secondary btn-sm">Retry</button>
            </div>
          )}

          {loading ? (
            <div style={{ textAlign: "center", padding: "60px", color: "#64748b" }}>Loading claims...</div>
          ) : !error && claims.length === 0 ? (
            <div style={{ textAlign: "center", padding: "80px 0" }}>
              <div style={{ fontSize: 56, marginBottom: 16 }}>📋</div>
              <h3 style={{ fontSize: 18, fontWeight: 700, color: "#f1f5f9", fontFamily: "'Space Grotesk',sans-serif", marginBottom: 8 }}>No claims yet</h3>
              <p style={{ color: "#64748b", fontSize: 14, marginBottom: 24 }}>Search found items or confirm a match to submit a claim request.</p>
              <button onClick={() => navigate("/search")} className="btn-primary" style={{ padding: "10px 24px", fontSize: 14 }}>🔎 Search Found Items</button>
            </div>
          ) : (
            <div className="glass-card" style={{ padding: 0, overflow: "hidden" }}>
              {claims.map((claim, i) => {
                const sc = CLAIM_STATUS_CONFIG[claim.status] || CLAIM_STATUS_CONFIG.PENDING;
                const isExpanded = expandedId === claim.id;
                const details = claim.verificationDetails || "";
                const isLong = details.length > 200;
                const canResubmit =
                  claim.status === "REJECTED" &&
                  claim.foundItem &&
                  !isItemUnavailableForClaim(claim.foundItem) &&
                  !hasActiveClaimForItem(claim.foundItem.id);

                return (
                  <div key={claim.id} style={{ padding: "20px 24px", borderBottom: i < claims.length - 1 ? "1px solid rgba(255,255,255,0.05)" : "none", display: "flex", gap: 20, alignItems: "flex-start", flexWrap: "wrap" }}>
                    <div style={{ width: 44, height: 44, borderRadius: 12, background: sc.bg, border: `1px solid ${sc.border}`, display: "flex", alignItems: "center", justifyContent: "center", fontSize: 20, flexShrink: 0 }}>
                      {STATUS_ICONS[claim.status] || "⏳"}
                    </div>
                    <div style={{ flex: 1, minWidth: 220 }}>
                      <div style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", marginBottom: 4 }}>
                        Claim for "{claim.foundItem?.itemName || "Unknown item"}"
                      </div>
                      <div style={{ fontSize: 12, color: "#64748b", marginBottom: 8 }}>
                        Submitted on {new Date(claim.createdAt).toLocaleDateString()}
                        {claim.foundItem?.status && ` · Item status: ${claim.foundItem.status}`}
                        {claim.adminRemarks && ` · Admin: ${claim.adminRemarks}`}
                      </div>
                      {details && (
                        <div style={{ fontSize: 12, color: "#94a3b8", padding: "8px 12px", background: "rgba(255,255,255,0.03)", borderRadius: 8, border: "1px solid rgba(255,255,255,0.06)", lineHeight: 1.5 }}>
                          {isExpanded || !isLong ? details : `${details.substring(0, 200)}...`}
                          {isLong && (
                            <button
                              type="button"
                              onClick={() => setExpandedId(isExpanded ? null : claim.id)}
                              style={{ marginLeft: 8, background: "none", border: "none", color: "#818cf8", fontSize: 11, fontWeight: 600, cursor: "pointer" }}
                            >
                              {isExpanded ? "Show less" : "Show more"}
                            </button>
                          )}
                        </div>
                      )}
                      {canResubmit && (
                        <button
                          type="button"
                          onClick={() => setResubmitClaim(claim)}
                          className="btn-success btn-sm"
                          style={{ marginTop: 10 }}
                        >
                          📋 Resubmit Claim
                        </button>
                      )}
                    </div>
                    <div style={{ padding: "6px 14px", background: sc.bg, border: `1px solid ${sc.border}`, borderRadius: 20, fontSize: 12, fontWeight: 700, color: sc.color, flexShrink: 0 }}>
                      {claim.status}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </main>

      <ClaimModal
        isOpen={Boolean(resubmitClaim)}
        foundItem={resubmitClaim?.foundItem}
        previousClaim={resubmitClaim}
        onClose={() => setResubmitClaim(null)}
        onSuccess={async () => {
          showToast("🎉 Resubmitted claim request with PENDING status!", "success");
          await loadClaims();
        }}
        onConflict={async (msg) => {
          showToast(msg || "Claim could not be resubmitted", "error");
          await loadClaims();
        }}
      />

      {toast && <div className={`toast toast-${toast.type}`}>{toast.msg}</div>}
    </div>
  );
}

export default ClaimsPage;
