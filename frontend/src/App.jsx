
import { useState } from "react";
import "./App.css";
import AdminDashboard from "./pages/AdminDashboard";
import CustomerDashboard from "./pages/CustomerDashboard";

function App() {
  const [selectedPortal, setSelectedPortal] = useState("");

  return (
      <div className="app">

        {!selectedPortal ? (
            <>
              <nav className="navbar">
                <div className="logo">
                  <span className="logo-icon">B</span>
                  <span>Banking System</span>
                </div>
                <span className="nav-label">Secure Banking Platform</span>
              </nav>

              <main className="home-container">

                <section className="welcome-section">
                  <p className="small-heading">WELCOME TO YOUR BANK</p>
                  <h1>
                    Banking made
                    <span> simple and secure.</span>
                  </h1>
                  <p className="welcome-description">
                    Manage accounts, transfer money and keep track
                    of your transactions with ease.
                  </p>
                </section>

                <section className="portal-section">
                  <h2>Choose your portal</h2>
                  <p>Select how you want to access the banking system.</p>

                  <div className="portal-cards">

                    <div className="portal-card">
                      <div className="card-icon">🛡️</div>
                      <h3>Admin Portal</h3>
                      <p>
                        Manage customers, accounts, transactions,
                        reports and banking operations.
                      </p>
                      <button onClick={() => setSelectedPortal("Admin")}>
                        Enter Admin Portal →
                      </button>
                    </div>

                    <div className="portal-card">
                      <div className="card-icon">💳</div>
                      <h3>Customer Portal</h3>
                      <p>
                        Check balance, deposit, withdraw,
                        transfer money and view transactions.
                      </p>
                      <button onClick={() => setSelectedPortal("Customer")}>
                        Enter Customer Portal →
                      </button>
                    </div>

                  </div>
                </section>

                <footer>
                  Banking Transaction Processing System © 2026
                </footer>

              </main>
            </>
        ) : selectedPortal === "Admin" ? (
            <AdminDashboard onBack={() => setSelectedPortal("")} />
        ) : (
            <CustomerDashboard onBack={() => setSelectedPortal("")} />
        )}

      </div>
  );
}

export default App;
