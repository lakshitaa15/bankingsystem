
import { useState } from "react";
import "./Login.css";

function Login({ onLogin }) {
    const [mode, setMode] = useState("login");

    const [username, setUsername] = useState("");
    const [password, setPassword] = useState("");

    const [accountNumber, setAccountNumber] = useState("");
    const [otp, setOtp] = useState("");
    const [newPassword, setNewPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");

    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");
    const [loading, setLoading] = useState(false);

    async function handleLogin(event) {
        event.preventDefault();

        setError("");
        setSuccess("");
        setLoading(true);

        try {
            const response = await fetch("/api/auth/login", {
                method: "POST",
                credentials: "include",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    username: username.trim(),
                    password
                })
            });

            const data = await response.json();

            if (!response.ok) {
                throw new Error(data.message || "Invalid account number or password");
            }

            if (data.role !== "ADMIN" && data.role !== "CUSTOMER") {
                throw new Error("Invalid user role");
            }

            onLogin(data);

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    async function handleActivation(event) {
        event.preventDefault();

        setError("");
        setSuccess("");
        setLoading(true);

        try {
            const response = await fetch("/api/auth/activate", {
                method: "POST",
                credentials: "include",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    accountNumber: accountNumber.trim(),
                    otp: otp.trim(),
                    password: newPassword,
                    confirmPassword
                })
            });

            const data = await response.json();

            if (!response.ok) {
                throw new Error(data.message || "Account activation failed");
            }

            setUsername(accountNumber.trim());
            setPassword("");
            setOtp("");
            setNewPassword("");
            setConfirmPassword("");

            setSuccess("Account activated successfully! You can now log in using your account number and new password.");

            setMode("login");

        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    function changeMode(newMode) {
        setMode(newMode);
        setError("");
        setSuccess("");
    }

    return (
        <div className="login-page">
            <div className="login-container">

                <div className="login-brand">
                    <div className="login-logo">B</div>
                    <h2>Banking System</h2>
                    <p>Secure Banking Platform</p>
                </div>

                <div className="login-content">

                    {mode === "login" ? (
                        <>
                            <h1>Welcome Back!</h1>
                            <p>Login to access your banking account.</p>

                            {error && (
                                <div className="login-error">{error}</div>
                            )}

                            {success && (
                                <div className="login-success">{success}</div>
                            )}

                            <form onSubmit={handleLogin}>

                                <label>Account Number / Admin Username</label>
                                <input
                                    type="text"
                                    value={username}
                                    onChange={(e) => setUsername(e.target.value)}
                                    placeholder="Enter account number or admin username"
                                    required
                                />

                                <label>Password</label>
                                <input
                                    type="password"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                    placeholder="Enter your password"
                                    required
                                />

                                <button type="submit" disabled={loading}>
                                    {loading ? "Signing in..." : "Sign In"}
                                </button>

                            </form>

                            <p style={{ marginTop: "20px" }}>
                                First time here?{" "}
                                <button
                                    type="button"
                                    onClick={() => changeMode("activate")}
                                    style={{
                                        background: "none",
                                        border: "none",
                                        color: "#4f46e5",
                                        cursor: "pointer",
                                        fontWeight: "bold",
                                        padding: 0
                                    }}
                                >
                                    Activate Account
                                </button>
                            </p>
                        </>
                    ) : (
                        <>
                            <h1>Activate Account</h1>
                            <p>Verify your OTP and create your password.</p>

                            {error && (
                                <div className="login-error">{error}</div>
                            )}

                            <form onSubmit={handleActivation}>

                                <label>Account Number</label>
                                <input
                                    type="text"
                                    value={accountNumber}
                                    onChange={(e) => setAccountNumber(e.target.value)}
                                    placeholder="Enter your account number"
                                    required
                                />

                                <label>6-Digit Activation OTP</label>
                                <input
                                    type="text"
                                    inputMode="numeric"
                                    maxLength={6}
                                    pattern="[0-9]{6}"
                                    value={otp}
                                    onChange={(e) =>
                                        setOtp(e.target.value.replace(/\D/g, "").slice(0, 6))
                                    }
                                    placeholder="Enter OTP provided by admin"
                                    required
                                />

                                <label>Create Password</label>
                                <input
                                    type="password"
                                    minLength={12}
                                    maxLength={72}
                                    value={newPassword}
                                    onChange={(e) => setNewPassword(e.target.value)}
                                    placeholder="Minimum 12 characters"
                                    required
                                />

                                <label>Confirm Password</label>
                                <input
                                    type="password"
                                    minLength={12}
                                    maxLength={72}
                                    value={confirmPassword}
                                    onChange={(e) => setConfirmPassword(e.target.value)}
                                    placeholder="Re-enter your password"
                                    required
                                />

                                <button type="submit" disabled={loading}>
                                    {loading ? "Activating..." : "Activate Account"}
                                </button>

                            </form>

                            <p style={{ marginTop: "20px" }}>
                                Already activated?{" "}
                                <button
                                    type="button"
                                    onClick={() => changeMode("login")}
                                    style={{
                                        background: "none",
                                        border: "none",
                                        color: "#4f46e5",
                                        cursor: "pointer",
                                        fontWeight: "bold",
                                        padding: 0
                                    }}
                                >
                                    Back to Login
                                </button>
                            </p>
                        </>
                    )}

                </div>

                <div className="login-footer">
                    Banking Transaction Processing System © 2026
                </div>

            </div>
        </div>
    );
}

export default Login;
