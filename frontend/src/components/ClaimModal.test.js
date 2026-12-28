import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import ClaimModal, {
  getClaimForFoundItem,
  isItemUnavailableForClaim,
} from "./ClaimModal";
import { submitClaim } from "../api/claimApi";

jest.mock("../api/claimApi", () => ({
  submitClaim: jest.fn(),
}));

const sampleItem = {
  id: 101,
  itemName: "Silver MacBook Air",
  category: "Electronics",
  color: "Silver",
  location: "Library",
  foundDate: "2026-12-20",
  status: "OPEN",
};

beforeEach(() => {
  jest.clearAllMocks();
});

describe("ClaimModal helpers", () => {
  test("getClaimForFoundItem prioritizes PENDING/APPROVED over older REJECTED claims", () => {
    const claims = [
      { id: 1, status: "REJECTED", createdAt: "2026-12-20T10:00:00", foundItem: { id: 101 } },
      { id: 2, status: "PENDING", createdAt: "2026-12-21T10:00:00", foundItem: { id: 101 } },
      { id: 3, status: "APPROVED", createdAt: "2026-12-19T10:00:00", foundItem: { id: 202 } },
    ];
    expect(getClaimForFoundItem(claims, 101).id).toBe(2);
    expect(getClaimForFoundItem(claims, 202).id).toBe(3);
    expect(getClaimForFoundItem(claims, 999)).toBeNull();
  });

  test("getClaimForFoundItem returns latest REJECTED claim when none are active", () => {
    const claims = [
      { id: 1, status: "REJECTED", createdAt: "2026-12-18T10:00:00", foundItem: { id: 101 } },
      { id: 2, status: "REJECTED", createdAt: "2026-12-22T10:00:00", foundItem: { id: 101 } },
    ];
    expect(getClaimForFoundItem(claims, 101).id).toBe(2);
  });

  test("isItemUnavailableForClaim checks CLAIMED and RETURNED statuses", () => {
    expect(isItemUnavailableForClaim({ status: "OPEN" })).toBe(false);
    expect(isItemUnavailableForClaim({ status: "CLAIMED" })).toBe(true);
    expect(isItemUnavailableForClaim({ status: "RETURNED" })).toBe(true);
    expect(isItemUnavailableForClaim(null)).toBe(false);
  });
});

describe("ClaimModal component", () => {
  test("validates empty and too-short verification details before calling API", async () => {
    render(<ClaimModal isOpen={true} foundItem={sampleItem} onClose={jest.fn()} />);

    fireEvent.click(screen.getByRole("button", { name: /Submit Claim Request/i }));
    expect(screen.getByRole("alert")).toHaveTextContent(/enter ownership verification details/i);
    expect(submitClaim).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Ownership Verification Details/i), {
      target: { value: "short" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Submit Claim Request/i }));
    expect(screen.getByRole("alert")).toHaveTextContent(/at least 10 characters/i);
    expect(submitClaim).not.toHaveBeenCalled();
  });

  test("submits trimmed verification details and calls onSuccess and onClose", async () => {
    const createdClaim = { id: 12, status: "PENDING", foundItem: sampleItem };
    submitClaim.mockResolvedValue({ data: createdClaim });
    const onSuccess = jest.fn();
    const onClose = jest.fn();

    render(
      <ClaimModal
        isOpen={true}
        foundItem={sampleItem}
        onClose={onClose}
        onSuccess={onSuccess}
      />
    );

    fireEvent.change(screen.getByLabelText(/Ownership Verification Details/i), {
      target: { value: "  Serial number C02XYZ123 with a blue sticker on lid.  " },
    });
    fireEvent.click(screen.getByRole("button", { name: /Submit Claim Request/i }));

    await waitFor(() => {
      expect(submitClaim).toHaveBeenCalledWith(
        101,
        "Serial number C02XYZ123 with a blue sticker on lid."
      );
      expect(onSuccess).toHaveBeenCalledWith(createdClaim);
      expect(onClose).toHaveBeenCalled();
    });
  });

  test("shows resubmission notice and admin remarks for a rejected previous claim", () => {
    const previousClaim = {
      id: 9,
      status: "REJECTED",
      adminRemarks: "Please include the serial number",
    };

    render(
      <ClaimModal
        isOpen={true}
        foundItem={sampleItem}
        previousClaim={previousClaim}
        onClose={jest.fn()}
      />
    );

    expect(screen.getByText(/Resubmit Claim Request/i)).toBeInTheDocument();
    expect(screen.getByText(/Please include the serial number/i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Resubmit Claim/i })).toBeInTheDocument();
  });

  test("displays conflict error inline and triggers onConflict callback without closing", async () => {
    submitClaim.mockRejectedValue({
      response: {
        status: 409,
        data: { message: "You already have a pending or approved claim for this item" },
      },
    });
    const onConflict = jest.fn();
    const onClose = jest.fn();

    render(
      <ClaimModal
        isOpen={true}
        foundItem={sampleItem}
        onClose={onClose}
        onConflict={onConflict}
      />
    );

    fireEvent.change(screen.getByLabelText(/Ownership Verification Details/i), {
      target: { value: "Has a scratch near the hinge and my initials." },
    });
    fireEvent.click(screen.getByRole("button", { name: /Submit Claim Request/i }));

    await waitFor(() => {
      expect(screen.getByRole("alert")).toHaveTextContent(
        /already have a pending or approved claim/i
      );
      expect(onConflict).toHaveBeenCalled();
      expect(onClose).not.toHaveBeenCalled();
    });
  });
});
