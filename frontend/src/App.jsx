
import { useEffect, useState } from "react";
import "./App.css";

import Login from "./pages/Login";
import AdminDashboard from "./pages/AdminDashboard";
import CustomerDashboard from "./pages/CustomerDashboard";

function App() {
    const [user, setUser] = useState(null);
    const [checkingSession, setCheckingSession] = useState(true);

    // Check whether the user is already logged in
    useEffect(() => {
        async function checkSession() {
            try {
                const response = await fetch("/api/auth/me", {
                    credentials: "include"
                });

                if (!response.ok) {
                    throw new Error("No active session");
                }

                const data = await response.json();

                setUser(data);

            } catch {
                setUser(null);
            } finally {
                setCheckingSession(false);
            }
        }

        checkSession();
    }, []);

    // Handle successful login
    function handleLogin(userData) {
        setUser(userData);
    }

    // Handle logout
    async function handleLogout() {
        try {
            await fetch("/api/auth/logout", {
                method: "POST",
                credentials: "include"
            });
        } catch (error) {
            console.error("Logout request failed:", error);
        } finally {
            setUser(null);
        }
    }

    // Loading screen
    if (checkingSession) {
        return (
            <div className="app-loading">
                Checking login session...
            </div>
        );
    }

    // Show Login Page
    if (!user) {
        return <Login onLogin={handleLogin} />;
    }

    // Show Admin Dashboard
    if (user.role === "ADMIN") {
        return (
            <AdminDashboard onBack={handleLogout} />
        );
    }

    // Show Customer Dashboard
    if (user.role === "CUSTOMER" && user.customerCode) {
        return (
            <CustomerDashboard
                onBack={handleLogout}
                customerCode={user.customerCode}
            />
        );
    }

    return (
        <div className="app-loading">
            Invalid user account configuration.
            <button onClick={handleLogout}>Logout</button>
        </div>
    );
}

export default App;
