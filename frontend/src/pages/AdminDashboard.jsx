
import { useEffect, useState } from "react";
import "./AdminDashboard.css";

const API = "/api";

function formatMoney(value) {
    return "₹" + Number(value || 0).toLocaleString("en-IN", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
    });
}

function formatDate(value) {
    return value ? new Date(value).toLocaleString("en-IN") : "-";
}

async function apiRequest(url, options = {}) {
    const response = await fetch(url, {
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

function AdminDashboard({ onBack }) {
    const [activeTab, setActiveTab] = useState("Overview");

    const [customers, setCustomers] = useState([]);
    const [accounts, setAccounts] = useState([]);
    const [failedTransactions, setFailedTransactions] = useState([]);

    const [transactions, setTransactions] = useState([]);
    const [selectedAccount, setSelectedAccount] = useState("");

    const [dailyReports, setDailyReports] = useState([]);
    const [topAccounts, setTopAccounts] = useState([]);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");

    const [search, setSearch] = useState("");
    const [showCustomerForm, setShowCustomerForm] = useState(false);
    const [showAccountForm, setShowAccountForm] = useState(false);

    async function loadDashboard() {
        setLoading(true);
        setError("");

        try {
            const [customerData, accountData, failedData] = await Promise.all([
                apiRequest(`${API}/customers`),
                apiRequest(`${API}/accounts`),
                apiRequest(`${API}/transactions/failed?limit=100`),
            ]);

            setCustomers(customerData);
            setAccounts(accountData);
            setFailedTransactions(failedData);

            setSelectedAccount((current) => {
                if (current) return current;
                return accountData.length ? accountData[0].accountNumber : "";
            });
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    async function loadTransactions(accountNumber) {
        if (!accountNumber) {
            setTransactions([]);
            return;
        }

        setLoading(true);
        setError("");

        try {
            const data = await apiRequest(
                `${API}/accounts/${encodeURIComponent(accountNumber)}/transactions`
            );
            setTransactions(data);
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    async function loadReports() {
        setLoading(true);
        setError("");

        try {
            const [dailyData, topData] = await Promise.all([
                apiRequest(`${API}/reports/daily-summary`),
                apiRequest(`${API}/reports/top-accounts`),
            ]);

            setDailyReports(dailyData);
            setTopAccounts(topData);
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        loadDashboard();
    }, []);

    useEffect(() => {
        if (activeTab === "Transactions" && selectedAccount) {
            loadTransactions(selectedAccount);
        }
    }, [activeTab, selectedAccount]);

    useEffect(() => {
        if (activeTab === "Reports") {
            loadReports();
        }
    }, [activeTab]);

    async function createCustomer(event) {
        event.preventDefault();

        const form = event.currentTarget;
        const formData = new FormData(form);
        const customer = Object.fromEntries(formData.entries());

        try {
            await apiRequest(`${API}/customers`, {
                method: "POST",
                body: JSON.stringify(customer),
            });

            setMessage("Customer registered successfully!");
            setShowCustomerForm(false);
            form.reset();
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        }
    }

    async function createAccount(event) {
        event.preventDefault();

        const form = event.currentTarget;
        const formData = new FormData(form);
        const account = Object.fromEntries(formData.entries());

        account.balance = Number(account.balance);

        try {
            await apiRequest(`${API}/accounts`, {
                method: "POST",
                body: JSON.stringify(account),
            });

            setMessage("Account created successfully!");
            setShowAccountForm(false);
            form.reset();
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        }
    }

    async function updateAccountStatus(accountNumber, status) {
        try {
            await apiRequest(
                `${API}/accounts/${encodeURIComponent(accountNumber)}/status`,
                {
                    method: "PATCH",
                    body: JSON.stringify({ status }),
                }
            );

            setMessage("Account status updated!");
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        }
    }

    const filteredCustomers = customers.filter((customer) => {
        const text = search.toLowerCase();

        return (
            customer.fullName?.toLowerCase().includes(text) ||
            customer.customerCode?.toLowerCase().includes(text) ||
            customer.email?.toLowerCase().includes(text)
        );
    });

    const totalBalance = accounts.reduce(
        (sum, account) => sum + Number(account.balance || 0),
        0
    );

    const navigation = [
        "Overview",
        "Customers",
        "Accounts",
        "Transactions",
        "Failed Transactions",
        "Reports",
    ];

    return (
        <div className="admin-layout">

            {/* Sidebar */}
            <aside className="admin-sidebar">

                <div className="admin-brand">
                    <span className="admin-brand-icon">B</span>
                    <div>
                        <h2>Banking System</h2>
                        <p>Administration</p>
                    </div>
                </div>

                <p className="sidebar-heading">MAIN MENU</p>

                <div className="admin-navigation">
                    {navigation.map((item, index) => (
                        <button
                            key={item}
                            className={activeTab === item ? "active-nav" : ""}
                            onClick={() => {
                                setActiveTab(item);
                                setError("");
                                setMessage("");
                            }}
                        >
                            <span>{["⌂", "♙", "▣", "⇄", "⚠", "▤"][index]}</span>
                            {item}
                        </button>
                    ))}
                </div>

                <button className="back-home-button" onClick={onBack}>
                    ← Back to Home
                </button>

                <p className="sidebar-footer">Banking System © 2026</p>

            </aside>

            {/* Main content */}
            <main className="admin-main">

                <header className="admin-header">
                    <div>
                        <h1>{activeTab}</h1>
                        <p>Welcome to your banking administration panel.</p>
                    </div>

                    <div className="admin-header-actions">
                        <span className="admin-label">ADMIN</span>
                        <button
                            className="refresh-button"
                            onClick={() => {
                                setMessage("");
                                if (activeTab === "Reports") {
                                    loadReports();
                                } else {
                                    loadDashboard();
                                }
                            }}
                        >
                            ↻ Refresh
                        </button>
                    </div>
                </header>

                {error && (
                    <div className="admin-alert error-alert">
                        {error}
                        <button onClick={() => setError("")}>×</button>
                    </div>
                )}

                {message && (
                    <div className="admin-alert success-alert">
                        {message}
                        <button onClick={() => setMessage("")}>×</button>
                    </div>
                )}

                {loading && (
                    <p className="loading-text">Loading banking data...</p>
                )}

                {/* Overview */}
                {activeTab === "Overview" && (
                    <section>

                        <div className="admin-stats">

                            <div className="admin-stat-card">
                                <p>Total Customers</p>
                                <h2>{customers.length}</h2>
                                <span>Registered customers</span>
                            </div>

                            <div className="admin-stat-card">
                                <p>Total Accounts</p>
                                <h2>{accounts.length}</h2>
                                <span>Bank accounts</span>
                            </div>

                            <div className="admin-stat-card">
                                <p>Total Balance</p>
                                <h2>{formatMoney(totalBalance)}</h2>
                                <span>Combined account balance</span>
                            </div>

                            <div className="admin-stat-card">
                                <p>Failed Transactions</p>
                                <h2>{failedTransactions.length}</h2>
                                <span>Latest 100 failure records</span>
                            </div>

                        </div>

                        <div className="admin-panel">
                            <div className="panel-heading">
                                <div>
                                    <h2>Quick Actions</h2>
                                    <p>Manage your banking operations.</p>
                                </div>
                            </div>

                            <div className="quick-actions">
                                <button onClick={() => setShowCustomerForm(true)}>
                                    + Register Customer
                                </button>

                                <button onClick={() => setShowAccountForm(true)}>
                                    + Create Account
                                </button>

                                <button onClick={() => setActiveTab("Transactions")}>
                                    View Transactions →
                                </button>

                                <button onClick={() => setActiveTab("Reports")}>
                                    View Reports →
                                </button>
                            </div>
                        </div>

                        <div className="admin-panel">
                            <div className="panel-heading">
                                <h2>Recent Accounts</h2>
                                <button onClick={() => setActiveTab("Accounts")}>
                                    View All →
                                </button>
                            </div>

                            <AccountTable
                                accounts={accounts.slice(0, 5)}
                            />
                        </div>

                    </section>
                )}

                {/* Customers */}
                {activeTab === "Customers" && (
                    <section className="admin-panel">

                        <div className="panel-heading">
                            <div>
                                <h2>Customer Management</h2>
                                <p>{customers.length} registered customers</p>
                            </div>

                            <button onClick={() => setShowCustomerForm(true)}>
                                + Add Customer
                            </button>
                        </div>

                        <input
                            className="admin-search"
                            placeholder="Search by name, customer code or email..."
                            value={search}
                            onChange={(e) => setSearch(e.target.value)}
                        />

                        <div className="table-wrapper">
                            <table>
                                <thead>
                                <tr>
                                    <th>Customer Code</th>
                                    <th>Full Name</th>
                                    <th>Email</th>
                                    <th>Phone</th>
                                    <th>Address</th>
                                    <th>Status</th>
                                </tr>
                                </thead>

                                <tbody>
                                {filteredCustomers.map((customer) => (
                                    <tr key={customer.id}>
                                        <td>{customer.customerCode}</td>
                                        <td>{customer.fullName}</td>
                                        <td>{customer.email}</td>
                                        <td>{customer.phone}</td>
                                        <td>{customer.address || "-"}</td>
                                        <td>
                        <span className="status-badge">
                          {customer.status}
                        </span>
                                        </td>
                                    </tr>
                                ))}

                                {filteredCustomers.length === 0 && (
                                    <tr>
                                        <td colSpan="6">No customers found.</td>
                                    </tr>
                                )}
                                </tbody>
                            </table>
                        </div>

                    </section>
                )}

                {/* Accounts */}
                {activeTab === "Accounts" && (
                    <section className="admin-panel">

                        <div className="panel-heading">
                            <div>
                                <h2>Account Management</h2>
                                <p>View and manage all bank accounts.</p>
                            </div>

                            <button onClick={() => setShowAccountForm(true)}>
                                + Create Account
                            </button>
                        </div>

                        <AccountTable
                            accounts={accounts}
                            showStatusControl={true}
                            onStatusChange={updateAccountStatus}
                        />

                    </section>
                )}

                {/* Transactions */}
                {activeTab === "Transactions" && (
                    <section className="admin-panel">

                        <div className="panel-heading">
                            <div>
                                <h2>Transaction History</h2>
                                <p>Select an account to see its transactions.</p>
                            </div>
                        </div>

                        <label className="admin-field-label">
                            Select Account
                        </label>

                        <select
                            className="admin-select"
                            value={selectedAccount}
                            onChange={(e) => setSelectedAccount(e.target.value)}
                        >
                            <option value="">Choose an account</option>

                            {accounts.map((account) => (
                                <option
                                    key={account.id}
                                    value={account.accountNumber}
                                >
                                    {account.accountNumber} - {account.accountHolderName}
                                </option>
                            ))}
                        </select>

                        <TransactionTable transactions={transactions} />

                    </section>
                )}

                {/* Failed Transactions */}
                {activeTab === "Failed Transactions" && (
                    <section className="admin-panel">

                        <div className="panel-heading">
                            <div>
                                <h2>Failed Transactions</h2>
                                <p>Latest failed and rejected transaction records.</p>
                            </div>
                        </div>

                        <div className="table-wrapper">
                            <table>
                                <thead>
                                <tr>
                                    <th>Transaction ID</th>
                                    <th>Account</th>
                                    <th>Type</th>
                                    <th>Amount</th>
                                    <th>Status</th>
                                    <th>Reason</th>
                                    <th>Date</th>
                                </tr>
                                </thead>

                                <tbody>
                                {failedTransactions.map((txn) => (
                                    <tr key={txn.id}>
                                        <td>{txn.transactionId}</td>
                                        <td>{txn.accountNumber}</td>
                                        <td>{txn.transactionType}</td>
                                        <td>{formatMoney(txn.amount)}</td>
                                        <td>
                        <span className="status-badge failed">
                          {txn.status}
                        </span>
                                        </td>
                                        <td>{txn.failureReason || "-"}</td>
                                        <td>{formatDate(txn.failedAt)}</td>
                                    </tr>
                                ))}

                                {failedTransactions.length === 0 && (
                                    <tr>
                                        <td colSpan="7">No failed transactions found.</td>
                                    </tr>
                                )}
                                </tbody>
                            </table>
                        </div>

                    </section>
                )}

                {/* Reports */}
                {activeTab === "Reports" && (
                    <section>

                        <div className="admin-panel">
                            <div className="panel-heading">
                                <div>
                                    <h2>Daily Transaction Summary</h2>
                                    <p>Successful transaction totals grouped by day and type.</p>
                                </div>
                            </div>

                            <div className="table-wrapper">
                                <table>
                                    <thead>
                                    <tr>
                                        <th>Date</th>
                                        <th>Transaction Type</th>
                                        <th>Count</th>
                                        <th>Total Amount</th>
                                        <th>Average Amount</th>
                                    </tr>
                                    </thead>

                                    <tbody>
                                    {dailyReports.map((report, index) => (
                                        <tr key={index}>
                                            <td>{report.transaction_day}</td>
                                            <td>{report.transaction_type}</td>
                                            <td>{report.transaction_count}</td>
                                            <td>{formatMoney(report.total_amount)}</td>
                                            <td>{formatMoney(report.avg_amount)}</td>
                                        </tr>
                                    ))}

                                    {dailyReports.length === 0 && (
                                        <tr>
                                            <td colSpan="5">No report data available.</td>
                                        </tr>
                                    )}
                                    </tbody>
                                </table>
                            </div>
                        </div>

                        <div className="admin-panel">
                            <div className="panel-heading">
                                <div>
                                    <h2>Top 10 Accounts</h2>
                                    <p>Accounts ranked by transaction volume.</p>
                                </div>
                            </div>

                            <div className="table-wrapper">
                                <table>
                                    <thead>
                                    <tr>
                                        <th>Account Number</th>
                                        <th>Account Holder</th>
                                        <th>Transactions</th>
                                        <th>Successful Volume</th>
                                        <th>Status</th>
                                    </tr>
                                    </thead>

                                    <tbody>
                                    {topAccounts.map((account, index) => (
                                        <tr key={index}>
                                            <td>{account.account_number}</td>
                                            <td>{account.account_holder_name}</td>
                                            <td>{account.total_transactions}</td>
                                            <td>{formatMoney(account.total_successful_volume)}</td>
                                            <td>{account.account_status}</td>
                                        </tr>
                                    ))}

                                    {topAccounts.length === 0 && (
                                        <tr>
                                            <td colSpan="5">No report data available.</td>
                                        </tr>
                                    )}
                                    </tbody>
                                </table>
                            </div>
                        </div>

                    </section>
                )}

            </main>

            {/* Register Customer Form */}
            {showCustomerForm && (
                <div className="modal-backdrop">
                    <form className="admin-modal" onSubmit={createCustomer}>

                        <div className="modal-heading">
                            <h2>Register New Customer</h2>
                            <button type="button" onClick={() => setShowCustomerForm(false)}>
                                ×
                            </button>
                        </div>

                        <label>Customer Code (Optional)</label>
                        <input name="customerCode" placeholder="Auto-generated if empty" />

                        <label>Full Name</label>
                        <input name="fullName" required placeholder="Enter full name" />

                        <label>Email</label>
                        <input name="email" type="email" required placeholder="Enter email" />

                        <label>Phone</label>
                        <input name="phone" required placeholder="Enter phone number" />

                        <label>Address</label>
                        <input name="address" placeholder="Enter address" />

                        <button type="submit">Register Customer</button>

                    </form>
                </div>
            )}

            {/* Create Account Form */}
            {showAccountForm && (
                <div className="modal-backdrop">
                    <form className="admin-modal" onSubmit={createAccount}>

                        <div className="modal-heading">
                            <h2>Create New Account</h2>
                            <button type="button" onClick={() => setShowAccountForm(false)}>
                                ×
                            </button>
                        </div>

                        <label>Select Customer</label>
                        <select name="customerCode" required defaultValue="">
                            <option value="" disabled>Choose customer</option>
                            {customers.map((customer) => (
                                <option key={customer.id} value={customer.customerCode}>
                                    {customer.fullName} ({customer.customerCode})
                                </option>
                            ))}
                        </select>

                        <label>Account Holder Name</label>
                        <input name="accountHolderName" required placeholder="Account holder name" />

                        <label>Account Number</label>
                        <input
                            name="accountNumber"
                            required
                            minLength="6"
                            maxLength="18"
                            pattern="[0-9]+"
                            placeholder="6 to 18 digit number"
                        />

                        <label>Account Type</label>
                        <select name="accountType" defaultValue="SAVINGS">
                            <option value="SAVINGS">Savings</option>
                            <option value="CURRENT">Current</option>
                        </select>

                        <label>Opening Balance</label>
                        <input
                            name="balance"
                            type="number"
                            min="0"
                            step="0.01"
                            required
                            placeholder="Enter opening balance"
                        />

                        <button type="submit">Create Account</button>

                    </form>
                </div>
            )}

        </div>
    );
}

function AccountTable({ accounts, showStatusControl, onStatusChange }) {
    return (
        <div className="table-wrapper">
            <table>
                <thead>
                <tr>
                    <th>Account Number</th>
                    <th>Holder Name</th>
                    <th>Customer Code</th>
                    <th>Account Type</th>
                    <th>Balance</th>
                    <th>Status</th>
                </tr>
                </thead>

                <tbody>
                {accounts.map((account) => (
                    <tr key={account.id}>
                        <td>{account.accountNumber}</td>
                        <td>{account.accountHolderName}</td>
                        <td>{account.customerCode || "-"}</td>
                        <td>{account.accountType}</td>
                        <td>{formatMoney(account.balance)}</td>
                        <td>
                            {showStatusControl ? (
                                <select
                                    className="status-select"
                                    value={account.status}
                                    onChange={(e) =>
                                        onStatusChange(account.accountNumber, e.target.value)
                                    }
                                >
                                    <option value="ACTIVE">ACTIVE</option>
                                    <option value="INACTIVE">INACTIVE</option>
                                    <option value="FROZEN">FROZEN</option>
                                    <option value="CLOSED">CLOSED</option>
                                </select>
                            ) : (
                                <span className="status-badge">{account.status}</span>
                            )}
                        </td>
                    </tr>
                ))}

                {accounts.length === 0 && (
                    <tr>
                        <td colSpan="6">No accounts found.</td>
                    </tr>
                )}
                </tbody>
            </table>
        </div>
    );
}

function TransactionTable({ transactions }) {
    return (
        <div className="table-wrapper">
            <table>
                <thead>
                <tr>
                    <th>Transaction ID</th>
                    <th>Type</th>
                    <th>Amount</th>
                    <th>Target Account</th>
                    <th>Status</th>
                    <th>Balance After</th>
                    <th>Date</th>
                </tr>
                </thead>

                <tbody>
                {transactions.map((txn) => (
                    <tr key={txn.id}>
                        <td>{txn.transactionId}</td>
                        <td>{txn.transactionType}</td>
                        <td>{formatMoney(txn.amount)}</td>
                        <td>{txn.targetAccountNumber || "-"}</td>
                        <td>
                <span className={`status-badge ${txn.status?.toLowerCase()}`}>
                  {txn.status}
                </span>
                        </td>
                        <td>{formatMoney(txn.balanceAfter)}</td>
                        <td>{formatDate(txn.transactionDate)}</td>
                    </tr>
                ))}

                {transactions.length === 0 && (
                    <tr>
                        <td colSpan="7">No transactions found for this account.</td>
                    </tr>
                )}
                </tbody>
            </table>
        </div>
    );
}

export default AdminDashboard;
