import { useEffect, useState } from "react";
import { submitClaim } from "../api/claimApi";

export const MIN_VERIFICATION_LENGTH = 10;
export const MAX_VERIFICATION_LENGTH = 3000;

export const CLAIM_STATUS_CONFIG = {
  PENDING:  { color: "#f59e0b", bg: "rgba(245,158,11,0.15)", border: "rgba(245,158,11,0.3)", label: "PENDING" },
  APPROVED: { color: "#10b981", bg: "rgba(16,185,129,0.15)", border: "rgba(16,185,129,0.3)", label: "APPROVED" },
  REJECTED: { color: "#ef4444", bg: "rgba(239,68,68,0.15)", border: "rgba(239,68,68,0.3)", label: "REJECTED" },
};

/**
 * Returns the most relevant claim the user has submitted for a found item.
 * Active claims (PENDING/APPROVED) always take precedence; otherwise returns the latest claim.
 */
export function getClaimForFoundItem(claims, foundItemId) {
  if (!Array.isArray(claims) || foundItemId == null) return null;

  const matching = claims.filter((c) => c.foundItem?.id === foundItemId);
  if (matching.length === 0) return null;

  const active = matching.find((c) => c.status === "APPROVED" || c.status === "PENDING");
  if (active) return active;

  return matching.reduce((latest, current) => {
    const latestTime = latest.createdAt ? new Date(latest.createdAt).getTime() : 0;
    const currentTime = current.createdAt ? new Date(current.createdAt).getTime() : 0;
    if (currentTime !== latestTime) {
      return currentTime > latestTime ? current : latest;
    }
    return (current.id || 0) > (latest.id || 0) ? current : latest;
  });
}

/**
 * Returns true if the found item is no longer open for new claims.
 */
export function isItemUnavailableForClaim(foundItem) {
  if (!foundItem?.status) return false;
  const status = foundItem.status.toUpperCase();
  return status === "CLAIMED" || status === "RETURNED";
}

function ClaimModal({ isOpen, foundItem, previousClaim = null, onClose, onSuccess, onConflict }) {
  const [verificationDetails, setVerificationDetails] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  // Reset form state whenever the modal opens for an item
  useEffect(() => {
    if (isOpen) {
      setVerificationDetails("");
      setError("");
      setSubmitting(false);
    }
  }, [isOpen, foundItem?.id]);

  // Allow closing via Escape key when not submitting
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === "Escape" && !submitting) {
        onClose?.();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [isOpen, submitting, onClose]);

  if (!isOpen || !foundItem) return null;

  const isResubmission = previousClaim?.status === "REJECTED";
  const trimmedLength = verificationDetails.trim().length;

  const handleClose = () => {
    if (submitting) return;
    onClose?.();
  };

  const handleBackdropClick = (e) => {
    if (e.target === e.currentTarget && !submitting) {
      onClose?.();
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const trimmed = verificationDetails.trim();

    if (!trimmed) {
      setError("Please enter ownership verification details.");
      return;
    }
    if (trimmed.length < MIN_VERIFICATION_LENGTH) {
      setError(`Please provide at least ${MIN_VERIFICATION_LENGTH} characters of ownership verification details.`);
      return;
    }
    if (trimmed.length > MAX_VERIFICATION_LENGTH) {
      setError(`Ownership verification details cannot exceed ${MAX_VERIFICATION_LENGTH} characters.`);
      return;
    }

    setError("");
    setSubmitting(true);
    try {
      const res = await submitClaim(foundItem.id, trimmed);
      setVerificationDetails("");
      onSuccess?.(res.data);
      onClose?.();
    } catch (err) {
      const status = err.response?.status;
      const message =
        err.response?.data?.message ||
        "Failed to submit claim request. Please try again.";
      setError(message);
      if (status === 409) {
        onConflict?.(message);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="claim-modal-title"
      onClick={handleBackdropClick}
      style={{
        position: "fixed",
        top: 0,
        left: 0,
        right: 0,
        bottom: 0,
        background: "rgba(7, 12, 26, 0.82)",
        backdropFilter: "blur(12px)",
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        zIndex: 9999,
        padding: 20,
      }}
    >
      <div
        className="glass-card animate-fade-in"
        style={{
          maxWidth: 560,
          width: "100%",
          padding: 28,
          background: "#0a0f1e",
          border: "1px solid rgba(255, 255, 255, 0.08)",
          boxShadow: "var(--shadow-lg)",
          borderRadius: 20,
          maxHeight: "90vh",
          overflowY: "auto",
          transform: "none",
        }}
      >
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            marginBottom: 20,
          }}
        >
          <h2
            id="claim-modal-title"
            style={{
              fontSize: 18,
              fontWeight: 800,
              color: "#f1f5f9",
              fontFamily: "'Space Grotesk',sans-serif",
              display: "flex",
              alignItems: "center",
              gap: 10,
            }}
          >
            📋 {isResubmission ? "Resubmit Claim Request" : "Submit Claim Request"}
          </h2>
          <button
            type="button"
            onClick={handleClose}
            disabled={submitting}
            aria-label="Close claim modal"
            style={{
              background: "none",
              border: "none",
              color: "#64748b",
              fontSize: 22,
              lineHeight: 1,
              cursor: submitting ? "not-allowed" : "pointer",
              padding: "2px 6px",
            }}
          >
            ×
          </button>
        </div>

        {/* Previous rejection notice */}
        {isResubmission && (
          <div
            style={{
              background: "rgba(239,68,68,0.1)",
              border: "1px solid rgba(239,68,68,0.28)",
              borderRadius: 12,
              padding: "12px 14px",
              marginBottom: 16,
              fontSize: 12,
              color: "#fca5a5",
              lineHeight: 1.5,
            }}
          >
            <div style={{ fontWeight: 700, marginBottom: previousClaim.adminRemarks ? 4 : 0 }}>
              Your previous claim was rejected. You may submit stronger proof of ownership below.
            </div>
            {previousClaim.adminRemarks && (
              <div style={{ color: "#fecaca" }}>Admin remarks: {previousClaim.adminRemarks}</div>
            )}
          </div>
        )}

        {/* Found Item Details Summary */}
        <div
          style={{
            background: "rgba(255, 255, 255, 0.03)",
            border: "1px solid rgba(255,255,255,0.06)",
            borderRadius: 12,
            padding: "14px 16px",
            marginBottom: 18,
          }}
        >
          <div
            style={{
              fontSize: 11,
              fontWeight: 700,
              color: "#6ee7b7",
              textTransform: "uppercase",
              letterSpacing: "0.6px",
              marginBottom: 8,
            }}
          >
            Item to Claim
          </div>
          <div style={{ fontSize: 15, fontWeight: 700, color: "#f1f5f9", marginBottom: 8 }}>
            {foundItem.itemName}
          </div>
          <div style={{ display: "flex", flexDirection: "column", gap: 4, fontSize: 12, color: "#94a3b8" }}>
            {foundItem.category && <div>📂 Category: {foundItem.category}</div>}
            {foundItem.color && <div>🎨 Color: {foundItem.color}</div>}
            {foundItem.location && <div>📍 Found Location: {foundItem.location}</div>}
            {foundItem.foundDate && (
              <div>📅 Found Date: {new Date(foundItem.foundDate).toLocaleDateString()}</div>
            )}
          </div>
        </div>

        {/* Review disclaimer */}
        <div
          style={{
            background: "rgba(99,102,241,0.08)",
            border: "1px solid rgba(99,102,241,0.2)",
            borderRadius: 10,
            padding: "10px 12px",
            marginBottom: 18,
            fontSize: 12,
            color: "#a5b4fc",
            lineHeight: 1.5,
          }}
        >
          ℹ️ All claims are submitted with <strong>PENDING</strong> status and must be reviewed and approved by an authorized administrator before handover.
        </div>

        <form onSubmit={handleSubmit} noValidate>
          <div style={{ marginBottom: 16 }}>
            <div
              style={{
                display: "flex",
                justifyContent: "space-between",
                alignItems: "center",
                marginBottom: 7,
              }}
            >
              <label htmlFor="claim-verification-details" className="form-label" style={{ color: "#94a3b8", marginBottom: 0 }}>
                Ownership Verification Details *
              </label>
              <span
                style={{
                  fontSize: 11,
                  color:
                    verificationDetails.length > MAX_VERIFICATION_LENGTH
                      ? "#fca5a5"
                      : "#64748b",
                }}
              >
                {verificationDetails.length} / {MAX_VERIFICATION_LENGTH}
              </span>
            </div>
            <textarea
              id="claim-verification-details"
              className="form-input"
              value={verificationDetails}
              onChange={(e) => {
                setVerificationDetails(e.target.value);
                if (error) setError("");
              }}
              placeholder="Provide details only the owner would know (e.g. brand/model, unique stickers or scratches, contents of the bag/wallet, lock screen wallpaper, serial number, purchase receipt details)."
              rows={5}
              disabled={submitting}
              maxLength={MAX_VERIFICATION_LENGTH + 50}
              style={{
                resize: "vertical",
                borderColor: error ? "rgba(239,68,68,0.55)" : undefined,
              }}
            />
            <div style={{ fontSize: 11, color: "#64748b", marginTop: 6 }}>
              Minimum {MIN_VERIFICATION_LENGTH} characters ({trimmedLength} entered).
            </div>
          </div>

          {error && (
            <div
              role="alert"
              style={{
                marginBottom: 16,
                padding: "10px 14px",
                background: "rgba(239,68,68,0.12)",
                border: "1px solid rgba(239,68,68,0.32)",
                borderRadius: 10,
                fontSize: 13,
                color: "#fca5a5",
                lineHeight: 1.4,
              }}
            >
              {error}
            </div>
          )}

          <div style={{ display: "flex", gap: 12, justifyContent: "flex-end" }}>
            <button
              type="button"
              onClick={handleClose}
              disabled={submitting}
              className="btn-secondary"
              style={{ padding: "10px 20px" }}
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="btn-primary"
              style={{ padding: "10px 24px" }}
            >
              {submitting ? (
                <>
                  <div className="spinner" style={{ borderTopColor: "#fff" }} />
                  Submitting...
                </>
              ) : isResubmission ? (
                "Resubmit Claim"
              ) : (
                "Submit Claim Request"
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default ClaimModal;
