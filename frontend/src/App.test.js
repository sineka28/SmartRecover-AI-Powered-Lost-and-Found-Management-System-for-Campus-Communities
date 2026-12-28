import { render, screen } from "@testing-library/react";
import LandingPage from "./pages/LandingPage";

jest.mock("react-router-dom", () => ({
  useNavigate: () => jest.fn(),
}), { virtual: true });

test("renders SmartRecover landing page headline and actions", () => {
  render(<LandingPage />);
  expect(screen.getByText(/Recover What's Lost/i)).toBeInTheDocument();
  expect(screen.getAllByRole("button", { name: /Sign In/i }).length).toBeGreaterThanOrEqual(1);
  expect(screen.getByRole("button", { name: /Get Started/i })).toBeInTheDocument();
});
