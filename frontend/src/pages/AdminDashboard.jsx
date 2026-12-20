
import { useEffect, useState } from "react";
import "./AdminDashboard.css";

const API = "/api";

async function apiRequest(url, options = {}) {
    const response = await fetch(`${API}${url}`, {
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
            data?.message ||
            data?.error ||
            (typeof data === "string" ? data : null) ||
            `Request failed (${response.status})`
        );
    }

    return data;
}

function formatMoney(value) {
    return "₹" + Number(value || 0).toLocaleString("en-IN", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
    });
}

function formatDate(value) {
    if (!value) return "N/A";

    const date = new Date(value);

    return Number.isNaN(date.getTime())
        ? value
        : date.toLocaleString("en-IN");
}

function StatusBadge({ status }) {
    const value = String(status || "UNKNOWN").toLowerCase();

    return (
        <span className={`status-badge ${value}`}>
            {status || "UNKNOWN"}
        </span>
    );
}

function getFailureDetails(item) {
    const category =
        item.errorCategory ||
        item.error_category ||
        item.errorCode ||
        item.error_code ||
        "UNKNOWN";

    const reason =
        item.failureReason ||
        item.failure_reason ||
        item.reason ||
        item.errorMessage ||
        item.error_message ||
        item.message ||
        "No failure description provided";

    return {
        category: String(category).trim().toUpperCase(),
        reason: String(reason).trim(),
    };
}

const failureLabels = {
    INSUFFICIENT_BALANCE: "Insufficient Balance",
    ACCOUNT_INACTIVE: "Account Inactive / Frozen",
    DUPLICATE_TRANSACTION: "Duplicate Transaction",
    VALIDATION_ERROR: "Validation Error",
};

function AdminDashboard({ onBack }) {
    const [activeTab, setActiveTab] = useState("Overview");

    const [customers, setCustomers] = useState([]);
    const [accounts, setAccounts] = useState([]);
    const [transactions, setTransactions] = useState([]);
    const [failedTransactions, setFailedTransactions] = useState([]);

    const [reports, setReports] = useState({
        topAccounts: [],
        failedByReason: [],
        dailySummary: [],
        activeAccounts: [],
    });

    const [selectedReport, setSelectedReport] = useState(null);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [showCustomerForm, setShowCustomerForm] = useState(false);
    const [showAccountForm, setShowAccountForm] = useState(false);
    const [showOtp, setShowOtp] = useState(false);
    const [otpResult, setOtpResult] = useState(null);

    const [customerSearch, setCustomerSearch] = useState("");
    const [accountSearch, setAccountSearch] = useState("");
    const [transactionSearch, setTransactionSearch] = useState("");

    const [customerForm, setCustomerForm] = useState({
        customerCode: "",
        fullName: "",
        email: "",
        phone: "",
        address: "",
    });

    const [accountForm, setAccountForm] = useState({
        customerCode: "",
        accountHolderName: "",
        accountNumber: "",
        accountType: "SAVINGS",
        balance: "0",
        status: "ACTIVE",
    });

    const [submitting, setSubmitting] = useState(false);

    async function loadDashboard() {
        setLoading(true);
        setError("");

        try {
            const [customerData, accountData, failedData] =
                await Promise.all([
                    apiRequest("/customers"),
                    apiRequest("/accounts"),
                    apiRequest("/transactions/failed?limit=100"),
                ]);

            setCustomers(
                Array.isArray(customerData) ? customerData : []
            );

            setAccounts(
                Array.isArray(accountData) ? accountData : []
            );

            setFailedTransactions(
                Array.isArray(failedData) ? failedData : []
            );
        } catch (err) {
            setError(err.message || "Unable to load dashboard.");
        } finally {
            setLoading(false);
        }
    }

    async function loadTransactions() {
        setError("");

        try {
            const historyResults = await Promise.all(
                accounts.map(async (account) => {
                    try {
                        const result = await apiRequest(
                            `/accounts/${encodeURIComponent(
                                account.accountNumber
                            )}/transactions`
                        );

                        return Array.isArray(result) ? result : [];
                    } catch (err) {
                        console.error(
                            "Transaction history unavailable:",
                            account.accountNumber,
                            err
                        );

                        return [];
                    }
                })
            );

            const allTransactions = historyResults.flat().filter(Boolean);

            const uniqueTransactions = Array.from(
                new Map(
                    allTransactions.map((transaction) => [
                        transaction.transactionId || transaction.id,
                        transaction,
                    ])
                ).values()
            );

            uniqueTransactions.sort(
                (a, b) =>
                    new Date(b.transactionDate || 0) -
                    new Date(a.transactionDate || 0)
            );

            setTransactions(uniqueTransactions);
        } catch (err) {
            setError(err.message || "Unable to load transactions.");
        }
    }

    async function loadReports() {
        try {
            const [
                topAccounts,
                failedByReason,
                dailySummary,
                activeAccounts,
            ] = await Promise.all([
                apiRequest("/reports/top-accounts"),
                apiRequest("/reports/failed-by-reason"),
                apiRequest("/reports/daily-summary"),
                apiRequest("/reports/active-accounts?minTransactions=10"),
            ]);

            setReports({
                topAccounts: Array.isArray(topAccounts) ? topAccounts : [],
                failedByReason: Array.isArray(failedByReason) ? failedByReason : [],
                dailySummary: Array.isArray(dailySummary) ? dailySummary : [],
                activeAccounts: Array.isArray(activeAccounts) ? activeAccounts : [],
            });
        } catch (err) {
            setError(err.message || "Unable to load reports.");
        }
    }

    useEffect(() => {
        loadDashboard();
    }, []);

    useEffect(() => {
        if (activeTab === "Transactions") {
            loadTransactions();
        }

        if (activeTab === "Reports") {
            loadReports();
        }
    }, [activeTab, accounts]);

    function showMessage(message) {
        setSuccess(message);
        setError("");
    }

    async function handleCreateCustomer(event) {
        event.preventDefault();
        setSubmitting(true);
        setError("");
        setSuccess("");

        try {
            const payload = {
                customerCode: customerForm.customerCode.trim() || null,
                fullName: customerForm.fullName.trim(),
                email: customerForm.email.trim(),
                phone: customerForm.phone.trim(),
                address: customerForm.address.trim(),
            };

            await apiRequest("/customers", {
                method: "POST",
                body: JSON.stringify(payload),
            });

            setShowCustomerForm(false);

            setCustomerForm({
                customerCode: "",
                fullName: "",
                email: "",
                phone: "",
                address: "",
            });

            showMessage("Customer created successfully.");
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        } finally {
            setSubmitting(false);
        }
    }

    async function handleCreateAccount(event) {
        event.preventDefault();
        setSubmitting(true);
        setError("");
        setSuccess("");

        try {
            const customer = customers.find(
                (item) => item.customerCode === accountForm.customerCode
            );

            if (!customer) {
                throw new Error("Please select a valid customer.");
            }

            const payload = {
                customerCode: accountForm.customerCode,
                customerId: customer.id,
                accountHolderName: accountForm.accountHolderName.trim(),
                accountNumber: accountForm.accountNumber.trim(),
                accountType: accountForm.accountType,
                balance: Number(accountForm.balance),
                status: accountForm.status,
            };

            await apiRequest("/accounts", {
                method: "POST",
                body: JSON.stringify(payload),
            });

            setShowAccountForm(false);

            setAccountForm({
                customerCode: "",
                accountHolderName: "",
                accountNumber: "",
                accountType: "SAVINGS",
                balance: "0",
                status: "ACTIVE",
            });

            showMessage("Account created successfully.");
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        } finally {
            setSubmitting(false);
        }
    }

    async function handleStatusChange(accountNumber, status) {
        setError("");
        setSuccess("");

        try {
            await apiRequest(
                `/accounts/${encodeURIComponent(accountNumber)}/status`,
                {
                    method: "PATCH",
                    body: JSON.stringify({ status }),
                }
            );

            showMessage("Account status updated.");
            await loadDashboard();
        } catch (err) {
            setError(err.message);
        }
    }

    async function handleGenerateOtp(customerCode) {
        setError("");
        setSuccess("");
        setOtpResult(null);

        try {
            const result = await apiRequest(
                `/admin/customer-logins/${encodeURIComponent(customerCode)}`,
                { method: "POST" }
            );

            setOtpResult(result);
            setShowOtp(true);
        } catch (err) {
            setError(err.message);
        }
    }

    const filteredCustomers = customers.filter((customer) => {
        const search = customerSearch.toLowerCase();

        return (
            String(customer.fullName || "").toLowerCase().includes(search) ||
            String(customer.customerCode || "").toLowerCase().includes(search) ||
            String(customer.email || "").toLowerCase().includes(search) ||
            String(customer.phone || "").toLowerCase().includes(search)
        );
    });

    const filteredAccounts = accounts.filter((account) => {
        const search = accountSearch.toLowerCase();

        return (
            String(account.accountNumber || "").toLowerCase().includes(search) ||
            String(account.accountHolderName || "").toLowerCase().includes(search) ||
            String(account.customerCode || "").toLowerCase().includes(search) ||
            String(account.accountType || "").toLowerCase().includes(search) ||
            String(account.status || "").toLowerCase().includes(search)
        );
    });

    const filteredTransactions = transactions.filter((transaction) => {
        const search = transactionSearch.toLowerCase();

        return (
            String(transaction.transactionId || "").toLowerCase().includes(search) ||
            String(transaction.accountNumber || "").toLowerCase().includes(search) ||
            String(transaction.targetAccountNumber || "").toLowerCase().includes(search) ||
            String(transaction.transactionType || "").toLowerCase().includes(search) ||
            String(transaction.status || "").toLowerCase().includes(search)
        );
    });

    /*
     * Group failed transaction records by errorCategory only.
     * Individual account numbers and transaction IDs in failureReason
     * will no longer create separate rows.
     */
    const failedReasonGroups = Object.values(
        failedTransactions.reduce((groups, transaction) => {
            const { category } = getFailureDetails(transaction);

            if (!groups[category]) {
                groups[category] = {
                    category,
                    label: failureLabels[category] || category,
                    count: 0,
                };
            }

            groups[category].count += Number(
                transaction.failureCount ||
                transaction.failure_count ||
                1
            );

            return groups;
        }, {})
    ).sort((a, b) => b.count - a.count);

    const totalBalance = accounts.reduce(
        (total, account) => total + Number(account.balance || 0),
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

    const reportCards = [
        {
            key: "topAccounts",
            title: "Top 10 Accounts",
            description: "Accounts ranked by transaction volume.",
            icon: "🏦",
            data: reports.topAccounts,
        },
        {
            key: "failedByReason",
            title: "Failed Transactions",
            description: "Failed transactions grouped by reason.",
            icon: "⚠️",
            data: reports.failedByReason,
        },
        {
            key: "dailySummary",
            title: "Daily Transaction Summary",
            description: "Daily transaction totals and activity.",
            icon: "📊",
            data: reports.dailySummary,
        },
        {
            key: "activeAccounts",
            title: "High Activity Accounts",
            description: "Accounts with more than 10 transactions.",
            icon: "📈",
            data: reports.activeAccounts,
        },
        {
            key: "customerHistory",
            title: "Customer Transaction History",
            description: "Complete transaction history by customer or account.",
            icon: "🧾",
            data: transactions,
        },
    ];

    if (loading) {
        return (
            <div className="admin-layout">
                <main className="admin-main">
                    <p className="loading-text">Loading admin dashboard...</p>
                </main>
            </div>
        );
    }

    return (
        <div className="admin-layout">
            <aside className="admin-sidebar">
                <div className="admin-brand">
                    <div className="admin-brand-icon">B</div>
                    <h2>Banking System</h2>
                </div>

                <p className="sidebar-heading">ADMIN MENU</p>

                <nav className="admin-navigation">
                    {navigation.map((item) => (
                        <button
                            key={item}
                            className={activeTab === item ? "active-nav" : ""}
                            onClick={() => {
                                setActiveTab(item);
                                setError("");
                                setSuccess("");
                                setSelectedReport(null);
                            }}
                        >
                            {item}
                        </button>
                    ))}
                </nav>

                <div className="sidebar-footer">
                    <button className="back-home-button" onClick={onBack}>
                        Logout
                    </button>
                </div>
            </aside>

            <main className="admin-main">
                <header className="admin-header">
                    <div>
                        <p className="admin-label">ADMIN PANEL</p>
                        <h1>{activeTab}</h1>
                    </div>

                    <div className="admin-header-actions">
                        <button className="refresh-button" onClick={loadDashboard}>
                            Refresh
                        </button>
                    </div>
                </header>

                {error && (
                    <div className="admin-alert error-alert">{error}</div>
                )}

                {success && (
                    <div className="admin-alert success-alert">{success}</div>
                )}

                {activeTab === "Overview" && (
                    <>
                        <section className="admin-stats">
                            <div className="admin-stat-card">
                                <h3>Total Customers</h3>
                                <h2>{customers.length}</h2>
                            </div>
                            <div className="admin-stat-card">
                                <h3>Total Accounts</h3>
                                <h2>{accounts.length}</h2>
                            </div>
                            <div className="admin-stat-card">
                                <h3>Total Balance</h3>
                                <h2>{formatMoney(totalBalance)}</h2>
                            </div>
                            <div className="admin-stat-card">
                                <h3>Transactions Loaded</h3>
                                <h2>{transactions.length}</h2>
                            </div>
                            <div className="admin-stat-card">
                                <h3>Failed Transactions</h3>
                                <h2>{failedTransactions.length}</h2>
                            </div>
                        </section>

                        <section className="admin-panel">
                            <div className="panel-heading">
                                <h2>Quick Actions</h2>
                            </div>
                            <div className="quick-actions">
                                <button onClick={() => setShowCustomerForm(true)}>
                                    Create Customer
                                </button>
                                <button onClick={() => setShowAccountForm(true)}>
                                    Create Account
                                </button>
                                <button onClick={() => setActiveTab("Customers")}>
                                    View Customers
                                </button>
                                <button onClick={() => setActiveTab("Reports")}>
                                    View Reports
                                </button>
                            </div>
                        </section>

                        <section className="admin-panel">
                            <div className="panel-heading">
                                <h2>Recent Transactions</h2>
                                <button onClick={() => setActiveTab("Transactions")}>
                                    View All
                                </button>
                            </div>
                            <TransactionTable transactions={transactions.slice(0, 5)} />
                            {transactions.length === 0 && (
                                <p className="empty-hint">
                                    Open Transactions to load transaction history.
                                </p>
                            )}
                        </section>
                    </>
                )}

                {activeTab === "Customers" && (
                    <section className="admin-panel">
                        <div className="panel-heading">
                            <h2>All Customers</h2>
                            <button onClick={() => setShowCustomerForm(true)}>
                                + Create Customer
                            </button>
                        </div>

                        <input
                            className="admin-search"
                            placeholder="Search by name, code, email or phone..."
                            value={customerSearch}
                            onChange={(e) => setCustomerSearch(e.target.value)}
                        />

                        <div className="table-wrapper">
                            <table>
                                <thead>
                                <tr>
                                    <th>Customer Code</th>
                                    <th>Full Name</th>
                                    <th>Email</th>
                                    <th>Phone</th>
                                    <th>Status</th>
                                    <th>Created At</th>
                                    <th>Action</th>
                                </tr>
                                </thead>
                                <tbody>
                                {filteredCustomers.map((customer) => (
                                    <tr key={customer.id}>
                                        <td>{customer.customerCode}</td>
                                        <td>{customer.fullName}</td>
                                        <td>{customer.email}</td>
                                        <td>{customer.phone}</td>
                                        <td><StatusBadge status={customer.status} /></td>
                                        <td>{formatDate(customer.createdAt)}</td>
                                        <td>
                                            <button
                                                className="generate-otp-button"
                                                type="button"
                                                onClick={() => handleGenerateOtp(customer.customerCode)}
                                            >
                                                Generate OTP
                                            </button>
                                        </td>
                                    </tr>
                                ))}
                                {filteredCustomers.length === 0 && (
                                    <tr><td colSpan="7">No customers found.</td></tr>
                                )}
                                </tbody>
                            </table>
                        </div>
                    </section>
                )}

                {activeTab === "Accounts" && (
                    <section className="admin-panel">
                        <div className="panel-heading">
                            <h2>All Accounts</h2>
                            <button
                                onClick={() => setShowAccountForm(true)}
                                disabled={customers.length === 0}
                            >
                                + Create Account
                            </button>
                        </div>

                        <input
                            className="admin-search"
                            placeholder="Search accounts..."
                            value={accountSearch}
                            onChange={(e) => setAccountSearch(e.target.value)}
                        />

                        <AccountTable
                            accounts={filteredAccounts}
                            onStatusChange={handleStatusChange}
                        />
                    </section>
                )}

                {activeTab === "Transactions" && (
                    <section className="admin-panel">
                        <div className="panel-heading">
                            <h2>Transaction History</h2>
                            <span>{transactions.length} loaded</span>
                        </div>

                        <input
                            className="admin-search"
                            placeholder="Search transaction ID, account or type..."
                            value={transactionSearch}
                            onChange={(e) => setTransactionSearch(e.target.value)}
                        />

                        <TransactionTable transactions={filteredTransactions} />
                    </section>
                )}

                {activeTab === "Failed Transactions" && (
                    <section className="admin-panel">
                        <div className="panel-heading">
                            <div>
                                <h2>Failed Transactions by Category</h2>
                                <p>
                                    {failedTransactions.length} failed transaction records
                                    grouped by error category
                                </p>
                            </div>
                        </div>

                        <div className="table-wrapper">
                            <table>
                                <thead>
                                <tr>
                                    <th>Error Category</th>
                                    <th>Description</th>
                                    <th>Total Failures</th>
                                </tr>
                                </thead>
                                <tbody>
                                {failedReasonGroups.map((group) => (
                                    <tr key={group.category}>
                                        <td>
                                            <strong>{group.category}</strong>
                                        </td>
                                        <td>{group.label}</td>
                                        <td>
                                                <span className="status-badge failed">
                                                    {group.count}
                                                </span>
                                        </td>
                                    </tr>
                                ))}

                                {failedReasonGroups.length === 0 && (
                                    <tr>
                                        <td colSpan="3">
                                            No failed transactions found.
                                        </td>
                                    </tr>
                                )}
                                </tbody>
                            </table>
                        </div>
                    </section>
                )}

                {activeTab === "Reports" && (
                    <section className="reports-section">
                        <div className="reports-intro">
                            <h2>Reports & Analytics</h2>
                            <p>Explore banking transaction reports and customer activity.</p>
                        </div>

                        <div className="reports-grid">
                            {reportCards.map((report) => (
                                <button
                                    type="button"
                                    className="report-card"
                                    key={report.key}
                                    onClick={() => {
                                        if (report.key === "customerHistory") {
                                            setActiveTab("Transactions");
                                            return;
                                        }
                                        setSelectedReport(report);
                                    }}
                                >
                                    <span className="report-icon">{report.icon}</span>
                                    <h3>{report.title}</h3>
                                    <p>{report.description}</p>
                                    <span className="report-card-action">
                                        View Report →
                                    </span>
                                </button>
                            ))}
                        </div>
                    </section>
                )}
            </main>

            {selectedReport && (
                <div
                    className="report-detail-overlay"
                    onMouseDown={(event) => {
                        if (event.target === event.currentTarget) {
                            setSelectedReport(null);
                        }
                    }}
                >
                    <section
                        className="report-detail-modal"
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="report-modal-title"
                    >
                        <div className="report-detail-header">
                            <div>
                                <span className="report-modal-eyebrow">
                                    BANKING ANALYTICS
                                </span>
                                <h2 id="report-modal-title">{selectedReport.title}</h2>
                                <p>{selectedReport.description}</p>
                            </div>

                            <button
                                type="button"
                                aria-label="Close report"
                                onClick={() => setSelectedReport(null)}
                            >
                                ×
                            </button>
                        </div>

                        <ReportTable rows={selectedReport.data} />

                        <button
                            type="button"
                            className="report-close-button"
                            onClick={() => setSelectedReport(null)}
                        >
                            Back to Reports
                        </button>
                    </section>
                </div>
            )}

            {showCustomerForm && (
                <div
                    className="modal-backdrop"
                    onMouseDown={(e) => {
                        if (e.target === e.currentTarget) setShowCustomerForm(false);
                    }}
                >
                    <div className="admin-modal">
                        <div className="modal-heading">
                            <h2>Create Customer</h2>
                            <button type="button" onClick={() => setShowCustomerForm(false)}>×</button>
                        </div>

                        <form onSubmit={handleCreateCustomer}>
                            <label className="admin-field-label">Customer Code (optional)</label>
                            <input
                                className="admin-search"
                                value={customerForm.customerCode}
                                onChange={(e) => setCustomerForm({ ...customerForm, customerCode: e.target.value })}
                            />

                            <label className="admin-field-label">Full Name *</label>
                            <input
                                className="admin-search"
                                required
                                value={customerForm.fullName}
                                onChange={(e) => setCustomerForm({ ...customerForm, fullName: e.target.value })}
                            />

                            <label className="admin-field-label">Email *</label>
                            <input
                                className="admin-search"
                                type="email"
                                required
                                value={customerForm.email}
                                onChange={(e) => setCustomerForm({ ...customerForm, email: e.target.value })}
                            />

                            <label className="admin-field-label">Phone *</label>
                            <input
                                className="admin-search"
                                required
                                value={customerForm.phone}
                                onChange={(e) => setCustomerForm({ ...customerForm, phone: e.target.value })}
                            />

                            <label className="admin-field-label">Address</label>
                            <input
                                className="admin-search"
                                value={customerForm.address}
                                onChange={(e) => setCustomerForm({ ...customerForm, address: e.target.value })}
                            />

                            <button type="submit" disabled={submitting}>
                                {submitting ? "Creating..." : "Create Customer"}
                            </button>
                        </form>
                    </div>
                </div>
            )}

            {showAccountForm && (
                <div
                    className="modal-backdrop"
                    onMouseDown={(e) => {
                        if (e.target === e.currentTarget) setShowAccountForm(false);
                    }}
                >
                    <div className="admin-modal">
                        <div className="modal-heading">
                            <h2>Create Account</h2>
                            <button type="button" onClick={() => setShowAccountForm(false)}>×</button>
                        </div>

                        <form onSubmit={handleCreateAccount}>
                            <label className="admin-field-label">Select Customer *</label>
                            <select
                                className="admin-select"
                                required
                                value={accountForm.customerCode}
                                onChange={(e) => {
                                    const selected = customers.find(
                                        (c) => c.customerCode === e.target.value
                                    );
                                    setAccountForm({
                                        ...accountForm,
                                        customerCode: e.target.value,
                                        accountHolderName: selected?.fullName || "",
                                    });
                                }}
                            >
                                <option value="">Select customer</option>
                                {customers.map((customer) => (
                                    <option key={customer.id} value={customer.customerCode}>
                                        {customer.fullName} ({customer.customerCode})
                                    </option>
                                ))}
                            </select>

                            <label className="admin-field-label">Account Holder Name *</label>
                            <input
                                className="admin-search"
                                required
                                value={accountForm.accountHolderName}
                                onChange={(e) => setAccountForm({ ...accountForm, accountHolderName: e.target.value })}
                            />

                            <label className="admin-field-label">Account Number *</label>
                            <input
                                className="admin-search"
                                required
                                minLength="6"
                                maxLength="18"
                                pattern="[0-9]+"
                                value={accountForm.accountNumber}
                                onChange={(e) => setAccountForm({ ...accountForm, accountNumber: e.target.value })}
                            />

                            <label className="admin-field-label">Account Type</label>
                            <select
                                className="admin-select"
                                value={accountForm.accountType}
                                onChange={(e) => setAccountForm({ ...accountForm, accountType: e.target.value })}
                            >
                                <option value="SAVINGS">SAVINGS</option>
                                <option value="CURRENT">CURRENT</option>
                            </select>

                            <label className="admin-field-label">Initial Balance *</label>
                            <input
                                className="admin-search"
                                type="number"
                                min="0"
                                step="0.01"
                                required
                                value={accountForm.balance}
                                onChange={(e) => setAccountForm({ ...accountForm, balance: e.target.value })}
                            />

                            <label className="admin-field-label">Status</label>
                            <select
                                className="admin-select"
                                value={accountForm.status}
                                onChange={(e) => setAccountForm({ ...accountForm, status: e.target.value })}
                            >
                                <option value="ACTIVE">ACTIVE</option>
                                <option value="INACTIVE">INACTIVE</option>
                                <option value="FROZEN">FROZEN</option>
                                <option value="CLOSED">CLOSED</option>
                            </select>

                            <button type="submit" disabled={submitting}>
                                {submitting ? "Creating..." : "Create Account"}
                            </button>
                        </form>
                    </div>
                </div>
            )}

            {showOtp && otpResult && (
                <div
                    className="modal-backdrop otp-modal-backdrop"
                    onMouseDown={(event) => {
                        if (event.target === event.currentTarget) setShowOtp(false);
                    }}
                >
                    <section
                        className="admin-modal otp-modal"
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="otp-modal-title"
                    >
                        <div className="otp-modal-icon">✓</div>

                        <div className="modal-heading otp-modal-heading">
                            <div>
                                <p className="otp-eyebrow">CUSTOMER ACCESS</p>
                                <h2 id="otp-modal-title">Login created successfully</h2>
                                <p className="otp-modal-subtitle">
                                    Activation details generated.
                                </p>
                            </div>

                            <button
                                type="button"
                                className="otp-modal-close"
                                aria-label="Close OTP modal"
                                onClick={() => setShowOtp(false)}
                            >
                                ×
                            </button>
                        </div>

                        <div className="otp-details">
                            <div className="otp-detail-row">
                                <span>Customer Code</span>
                                <strong>{otpResult.customerCode || "—"}</strong>
                            </div>

                            <div className="otp-detail-row">
                                <span>Username</span>
                                <strong>{otpResult.username || "—"}</strong>
                            </div>

                            <div className="otp-detail-row">
                                <span>Role</span>
                                <strong>{otpResult.role || "CUSTOMER"}</strong>
                            </div>

                            <div className="otp-code-panel">
                                <span>Activation OTP</span>
                                <strong className="otp-code">
                                    {otpResult.activationOtp || otpResult.otp || "Not returned"}
                                </strong>
                                <small>
                                    Use this code to activate customer access.
                                </small>
                            </div>
                        </div>

                        {otpResult.message && (
                            <p className="otp-result-message">{otpResult.message}</p>
                        )}

                        <button
                            type="button"
                            className="otp-modal-done"
                            onClick={() => setShowOtp(false)}
                        >
                            Done
                        </button>
                    </section>
                </div>
            )}
        </div>
    );
}

function AccountTable({ accounts = [], onStatusChange }) {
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
                    <th>Update Status</th>
                </tr>
                </thead>
                <tbody>
                {accounts.map((account) => (
                    <tr key={account.id}>
                        <td>{account.accountNumber}</td>
                        <td>{account.accountHolderName}</td>
                        <td>{account.customerCode}</td>
                        <td>{account.accountType}</td>
                        <td>{formatMoney(account.balance)}</td>
                        <td><StatusBadge status={account.status} /></td>
                        <td>
                            <select
                                className="status-select"
                                value={account.status}
                                onChange={(e) => onStatusChange(account.accountNumber, e.target.value)}
                            >
                                <option value="ACTIVE">ACTIVE</option>
                                <option value="INACTIVE">INACTIVE</option>
                                <option value="FROZEN">FROZEN</option>
                                <option value="CLOSED">CLOSED</option>
                            </select>
                        </td>
                    </tr>
                ))}
                {accounts.length === 0 && (
                    <tr><td colSpan="7">No accounts found.</td></tr>
                )}
                </tbody>
            </table>
        </div>
    );
}

function TransactionTable({ transactions = [] }) {
    return (
        <div className="table-wrapper">
            <table>
                <thead>
                <tr>
                    <th>Transaction ID</th>
                    <th>Type</th>
                    <th>Account</th>
                    <th>Target Account</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Balance After</th>
                    <th>Date</th>
                </tr>
                </thead>
                <tbody>
                {transactions.map((transaction) => (
                    <tr key={transaction.transactionId || transaction.id}>
                        <td>{transaction.transactionId || transaction.id}</td>
                        <td>{transaction.transactionType}</td>
                        <td>{transaction.accountNumber}</td>
                        <td>{transaction.targetAccountNumber || "N/A"}</td>
                        <td>{formatMoney(transaction.amount)}</td>
                        <td><StatusBadge status={transaction.status} /></td>
                        <td>{formatMoney(transaction.balanceAfter)}</td>
                        <td>{formatDate(transaction.transactionDate)}</td>
                    </tr>
                ))}
                {transactions.length === 0 && (
                    <tr><td colSpan="8">No transactions found.</td></tr>
                )}
                </tbody>
            </table>
        </div>
    );
}

function ReportTable({ rows = [] }) {
    const columns = rows.length > 0 ? Object.keys(rows[0]) : [];

    return (
        <div className="report-table-panel">
            <div className="table-wrapper report-table-wrapper">
                <table>
                    <thead>
                    <tr>
                        {columns.map((column) => (
                            <th key={column}>{column}</th>
                        ))}
                    </tr>
                    </thead>
                    <tbody>
                    {rows.map((row, index) => (
                        <tr key={index}>
                            {columns.map((column) => (
                                <td key={column}>
                                    {row[column] == null ? "N/A" : String(row[column])}
                                </td>
                            ))}
                        </tr>
                    ))}
                    {rows.length === 0 && (
                        <tr>
                            <td colSpan={Math.max(columns.length, 1)}>
                                No report data available.
                            </td>
                        </tr>
                    )}
                    </tbody>
                </table>
            </div>
        </div>
    );
}

export default AdminDashboard;
