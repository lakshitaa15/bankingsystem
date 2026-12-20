
import { useEffect, useState } from "react";
import "./CustomerDashboard.css";

const API = "/api";

async function apiRequest(url, options = {}) {
    const response = await fetch(url, {
        credentials: "include",
        ...options,
        headers: {
            ...(options.body ? { "Content-Type": "application/json" } : {}),
            ...options.headers,
        },
    });

    const text = await response.text();
    let data = null;

    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = text;
    }

    if (!response.ok) {
        throw new Error(
            data?.message || data?.error || data || `Request failed: ${response.status}`
        );
    }

    return data;
}

function money(value) {
    return "₹" + Number(value || 0).toLocaleString("en-IN", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
    });
}

function dateFormat(value) {
    return value ? new Date(value).toLocaleString("en-IN") : "-";
}

function newTransactionId() {
    return "WEB-" + Date.now();
}

function CustomerDashboard({ onBack, customerCode }) {
    const [customer, setCustomer] = useState(null);
    const [accounts, setAccounts] = useState([]);
    const [transactions, setTransactions] = useState([]);
    const [accountNumber, setAccountNumber] = useState("");

    const [activeTab, setActiveTab] = useState("Overview");
    const [amount, setAmount] = useState("");
    const [targetAccount, setTargetAccount] = useState("");

    const [loading, setLoading] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");
    const [receipt, setReceipt] = useState(null);

    // Load only the logged-in customer's data
    async function loadCustomerData(code) {
        if (!code) return;

        setLoading(true);
        setError("");

        try {
            const [customerData, accountData, transactionData] =
                await Promise.all([
                    apiRequest(`${API}/customers/${encodeURIComponent(code)}`),
                    apiRequest(`${API}/customers/${encodeURIComponent(code)}/accounts`),
                    apiRequest(`${API}/customers/${encodeURIComponent(code)}/transactions`),
                ]);

            setCustomer(customerData);
            setAccounts(accountData);
            setTransactions(transactionData);

            setAccountNumber((previous) =>
                accountData.some((a) => a.accountNumber === previous)
                    ? previous
                    : accountData[0]?.accountNumber || ""
            );
        } catch (err) {
            setError(err.message);
            setCustomer(null);
            setAccounts([]);
            setTransactions([]);
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        if (customerCode) {
            loadCustomerData(customerCode);
        } else {
            setCustomer(null);
            setAccounts([]);
            setTransactions([]);
        }
    }, [customerCode]);

    const selectedAccount = accounts.find(
        (account) => account.accountNumber === accountNumber
    );

    const totalBalance = accounts.reduce(
        (total, account) => total + Number(account.balance || 0),
        0
    );

    async function refreshData() {
        if (customerCode) {
            await loadCustomerData(customerCode);
        }
    }

    // Deposit and Withdraw
    async function handleMoneyTransaction(event, type) {
        event.preventDefault();

        if (!selectedAccount) {
            setError("Please select an account.");
            return;
        }

        if (selectedAccount.status !== "ACTIVE") {
            setError("This account is not active.");
            return;
        }

        if (!amount || Number(amount) <= 0) {
            setError("Please enter a valid amount.");
            return;
        }

        setBusy(true);
        setError("");
        setMessage("");
        setReceipt(null);

        try {
            const transaction = await apiRequest(
                `${API}/transactions/${encodeURIComponent(accountNumber)}/${type}`,
                {
                    method: "POST",
                    body: JSON.stringify({
                        transactionId: newTransactionId(),
                        amount: Number(amount),
                    }),
                }
            );

            setReceipt(transaction);
            setMessage(
                type === "deposit"
                    ? "Money deposited successfully!"
                    : "Money withdrawn successfully!"
            );

            setAmount("");
            await refreshData();

        } catch (err) {
            setError(err.message);
        } finally {
            setBusy(false);
        }
    }

    // Transfer Money
    async function handleTransfer(event) {
        event.preventDefault();

        if (!selectedAccount || !targetAccount || !amount || Number(amount) <= 0) {
            setError("Please complete all transfer details.");
            return;
        }

        if (selectedAccount.status !== "ACTIVE") {
            setError("Your selected account is not active.");
            return;
        }

        if (accountNumber === targetAccount) {
            setError("Source and destination accounts cannot be the same.");
            return;
        }

        setBusy(true);
        setError("");
        setMessage("");
        setReceipt(null);

        try {
            const transaction = await apiRequest(`${API}/transactions/transfer`, {
                method: "POST",
                body: JSON.stringify({
                    transactionId: newTransactionId(),
                    fromAccountNumber: accountNumber,
                    toAccountNumber: targetAccount,
                    amount: Number(amount),
                }),
            });

            setReceipt(transaction);
            setMessage("Money transferred successfully!");

            setAmount("");
            setTargetAccount("");

            await refreshData();

        } catch (err) {
            setError(err.message);
        } finally {
            setBusy(false);
        }
    }

    const navigation = [
        "Overview",
        "My Accounts",
        "Deposit",
        "Withdraw",
        "Transfer",
        "Transactions",
        "My Profile",
    ];

    return (
        <div className="customer-layout">

            {/* Sidebar */}
            <aside className="customer-sidebar">

                <div className="customer-brand">
                    <span className="customer-brand-icon">B</span>
                    <div>
                        <h2>Banking System</h2>
                        <p>Customer Banking</p>
                    </div>
                </div>

                <p className="customer-menu-heading">MY BANKING</p>

                <div className="customer-navigation">
                    {navigation.map((item, index) => (
                        <button
                            key={item}
                            className={activeTab === item ? "customer-active-nav" : ""}
                            onClick={() => {
                                setActiveTab(item);
                                setError("");
                                setMessage("");
                                setReceipt(null);
                            }}
                        >
                            <span>{["⌂", "▣", "+", "−", "⇄", "▤", "♙"][index]}</span>
                            {item}
                        </button>
                    ))}
                </div>

                <button className="customer-back-button" onClick={onBack}>
                    ← Back to Home
                </button>

                <p className="customer-sidebar-footer">
                    Banking System © 2026
                </p>

            </aside>

            {/* Main content */}
            <main className="customer-main">

                <header className="customer-header">
                    <div>
                        <h1>{activeTab}</h1>
                        <p>Welcome, {customer?.fullName || "Customer"}!</p>
                    </div>
                </header>

                {error && (
                    <div className="customer-alert customer-error">
                        {error}
                        <button onClick={() => setError("")}>×</button>
                    </div>
                )}

                {message && (
                    <div className="customer-alert customer-success">
                        {message}
                        <button onClick={() => setMessage("")}>×</button>
                    </div>
                )}

                {loading && (
                    <p className="customer-loading">
                        Loading your banking details...
                    </p>
                )}

                {!loading && !customerCode && (
                    <div className="customer-panel">
                        Customer account information is missing. Please log in again.
                    </div>
                )}

                {!loading && customerCode && !customer && !error && (
                    <div className="customer-panel">
                        Loading customer information...
                    </div>
                )}

                {customer && !loading && (
                    <>

                        {/* Overview */}
                        {activeTab === "Overview" && (
                            <section>

                                <div className="customer-welcome-card">
                                    <div>
                                        <p>AVAILABLE ACCOUNT BALANCE</p>
                                        <h2>{money(totalBalance)}</h2>
                                        <span>{accounts.length} linked bank account(s)</span>
                                    </div>
                                    <span className="customer-wallet-icon">💳</span>
                                </div>

                                <div className="customer-stats">
                                    <div className="customer-stat">
                                        <p>Customer Code</p>
                                        <h3>{customer.customerCode}</h3>
                                    </div>

                                    <div className="customer-stat">
                                        <p>Total Accounts</p>
                                        <h3>{accounts.length}</h3>
                                    </div>

                                    <div className="customer-stat">
                                        <p>Transactions</p>
                                        <h3>{transactions.length}</h3>
                                    </div>
                                </div>

                                <div className="customer-panel">
                                    <div className="customer-panel-heading">
                                        <h2>Quick Actions</h2>
                                    </div>

                                    <div className="customer-quick-actions">
                                        <button onClick={() => setActiveTab("Deposit")}>
                                            + Deposit
                                        </button>
                                        <button onClick={() => setActiveTab("Withdraw")}>
                                            − Withdraw
                                        </button>
                                        <button onClick={() => setActiveTab("Transfer")}>
                                            ⇄ Transfer Money
                                        </button>
                                        <button onClick={() => setActiveTab("Transactions")}>
                                            View History →
                                        </button>
                                    </div>
                                </div>

                                <div className="customer-panel">
                                    <div className="customer-panel-heading">
                                        <h2>Recent Transactions</h2>
                                        <button onClick={() => setActiveTab("Transactions")}>
                                            View All →
                                        </button>
                                    </div>

                                    <TransactionTable
                                        transactions={transactions.slice(0, 5)}
                                    />
                                </div>

                            </section>
                        )}

                        {/* My Accounts */}
                        {activeTab === "My Accounts" && (
                            <section className="customer-panel">
                                <div className="customer-panel-heading">
                                    <h2>My Bank Accounts</h2>
                                </div>

                                <div className="customer-accounts">
                                    {accounts.map((account) => (
                                        <div className="customer-account-card" key={account.id}>
                                            <p>{account.accountType} ACCOUNT</p>
                                            <h3>{account.accountHolderName}</h3>
                                            <span>Account Number: {account.accountNumber}</span>
                                            <h2>{money(account.balance)}</h2>

                                            <span className="customer-status">
                                                {account.status}
                                            </span>

                                            <button
                                                onClick={() => {
                                                    setAccountNumber(account.accountNumber);
                                                    setActiveTab("Transactions");
                                                }}
                                            >
                                                View Transactions →
                                            </button>
                                        </div>
                                    ))}
                                </div>

                                {accounts.length === 0 && "No accounts found."}
                            </section>
                        )}

                        {/* Deposit */}
                        {activeTab === "Deposit" && (
                            <section className="customer-panel customer-form-panel">
                                <h2>Deposit Money</h2>
                                <p>Add money to your bank account.</p>

                                <MoneyForm
                                    accounts={accounts}
                                    accountNumber={accountNumber}
                                    setAccountNumber={setAccountNumber}
                                    amount={amount}
                                    setAmount={setAmount}
                                    onSubmit={(e) => handleMoneyTransaction(e, "deposit")}
                                    busy={busy}
                                    buttonText="Deposit Money"
                                />
                            </section>
                        )}

                        {/* Withdraw */}
                        {activeTab === "Withdraw" && (
                            <section className="customer-panel customer-form-panel">
                                <h2>Withdraw Money</h2>
                                <p>Withdraw money from your bank account.</p>

                                <MoneyForm
                                    accounts={accounts}
                                    accountNumber={accountNumber}
                                    setAccountNumber={setAccountNumber}
                                    amount={amount}
                                    setAmount={setAmount}
                                    onSubmit={(e) => handleMoneyTransaction(e, "withdraw")}
                                    busy={busy}
                                    buttonText="Withdraw Money"
                                />
                            </section>
                        )}

                        {/* Transfer */}
                        {activeTab === "Transfer" && (
                            <section className="customer-panel customer-form-panel">
                                <h2>Transfer Money</h2>
                                <p>Send money to another bank account.</p>

                                <form
                                    className="customer-money-form"
                                    onSubmit={handleTransfer}
                                >
                                    <label>From Account</label>
                                    <select
                                        required
                                        value={accountNumber}
                                        onChange={(e) => setAccountNumber(e.target.value)}
                                    >
                                        <option value="">Select source account</option>

                                        {accounts.map((account) => (
                                            <option
                                                key={account.id}
                                                value={account.accountNumber}
                                            >
                                                {account.accountNumber} ({money(account.balance)})
                                            </option>
                                        ))}
                                    </select>

                                    <label>Recipient Account Number</label>
                                    <input
                                        value={targetAccount}
                                        onChange={(e) => setTargetAccount(e.target.value)}
                                        required
                                        placeholder="Enter destination account number"
                                    />

                                    <label>Amount</label>
                                    <input
                                        type="number"
                                        min="0.01"
                                        step="0.01"
                                        value={amount}
                                        onChange={(e) => setAmount(e.target.value)}
                                        required
                                        placeholder="Enter amount"
                                    />

                                    <button type="submit" disabled={busy}>
                                        {busy ? "Processing..." : "Transfer Money"}
                                    </button>
                                </form>
                            </section>
                        )}

                        {/* Transactions */}
                        {activeTab === "Transactions" && (
                            <section className="customer-panel">
                                <div className="customer-panel-heading">
                                    <div>
                                        <h2>Transaction History</h2>
                                        <p>Your complete transaction history.</p>
                                    </div>
                                </div>

                                <TransactionTable transactions={transactions} />
                            </section>
                        )}

                        {/* Profile */}
                        {activeTab === "My Profile" && (
                            <section className="customer-panel">
                                <h2>My Profile</h2>

                                <div className="customer-profile">
                                    <div>
                                        <span>Full Name</span>
                                        <strong>{customer.fullName}</strong>
                                    </div>
                                    <div>
                                        <span>Customer Code</span>
                                        <strong>{customer.customerCode}</strong>
                                    </div>
                                    <div>
                                        <span>Email</span>
                                        <strong>{customer.email}</strong>
                                    </div>
                                    <div>
                                        <span>Phone</span>
                                        <strong>{customer.phone}</strong>
                                    </div>
                                    <div>
                                        <span>Address</span>
                                        <strong>{customer.address || "-"}</strong>
                                    </div>
                                    <div>
                                        <span>Customer Status</span>
                                        <strong>{customer.status}</strong>
                                    </div>
                                </div>
                            </section>
                        )}

                        {/* Transaction Receipt */}
                        {receipt && (
                            <section className="customer-panel customer-receipt">
                                <h2>Transaction Receipt</h2>
                                <p>Transaction processed successfully.</p>

                                <div className="customer-profile">
                                    <div>
                                        <span>Transaction ID</span>
                                        <strong>{receipt.transactionId}</strong>
                                    </div>
                                    <div>
                                        <span>Transaction Type</span>
                                        <strong>{receipt.transactionType}</strong>
                                    </div>
                                    <div>
                                        <span>Amount</span>
                                        <strong>{money(receipt.amount)}</strong>
                                    </div>
                                    <div>
                                        <span>Status</span>
                                        <strong>{receipt.status}</strong>
                                    </div>
                                    <div>
                                        <span>Balance After</span>
                                        <strong>{money(receipt.balanceAfter)}</strong>
                                    </div>
                                    <div>
                                        <span>Date</span>
                                        <strong>{dateFormat(receipt.transactionDate)}</strong>
                                    </div>
                                </div>
                            </section>
                        )}

                    </>
                )}

            </main>
        </div>
    );
}

function MoneyForm({
                       accounts,
                       accountNumber,
                       setAccountNumber,
                       amount,
                       setAmount,
                       onSubmit,
                       busy,
                       buttonText,
                   }) {
    return (
        <form className="customer-money-form" onSubmit={onSubmit}>

            <label>Select Account</label>
            <select
                required
                value={accountNumber}
                onChange={(e) => setAccountNumber(e.target.value)}
            >
                <option value="">Choose an account</option>

                {accounts.map((account) => (
                    <option key={account.id} value={account.accountNumber}>
                        {account.accountNumber} - {money(account.balance)}
                    </option>
                ))}
            </select>

            <label>Amount (₹)</label>
            <input
                type="number"
                min="0.01"
                step="0.01"
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                required
                placeholder="Enter amount"
            />

            <button type="submit" disabled={busy}>
                {busy ? "Processing..." : buttonText}
            </button>

        </form>
    );
}

function TransactionTable({ transactions }) {
    return (
        <div className="customer-table-wrapper">
            <table>
                <thead>
                <tr>
                    <th>Transaction ID</th>
                    <th>Type</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Balance After</th>
                    <th>Date</th>
                </tr>
                </thead>

                <tbody>
                {transactions.map((txn) => (
                    <tr key={txn.id}>
                        <td>{txn.transactionId || "-"}</td>
                        <td>{txn.transactionType}</td>
                        <td>{money(txn.amount)}</td>
                        <td>
                                <span className={`customer-status ${txn.status?.toLowerCase()}`}>
                                    {txn.status}
                                </span>
                        </td>
                        <td>{money(txn.balanceAfter)}</td>
                        <td>{dateFormat(txn.transactionDate)}</td>
                    </tr>
                ))}

                {transactions.length === 0 && (
                    <tr>
                        <td colSpan="6">No transactions found.</td>
                    </tr>
                )}
                </tbody>
            </table>
        </div>
    );
}

export default CustomerDashboard;
