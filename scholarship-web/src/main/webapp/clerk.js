
let applications = [];
let selectedApplicationId = null;

// ======================================
// Load Applications from Database
// ======================================

async function loadApplications() {
    const table = document.getElementById("applicationTable");

    table.innerHTML = `
        <tr>
            <td colspan="6">Loading applications...</td>
        </tr>
    `;

    try {
        const response = await fetch("clerk-applications");
        const result = await response.json();

        if (!response.ok || !result.success) {
            throw new Error(
                result.message || "Unable to fetch applications."
            );
        }

        applications = result.applications || [];

        renderApplications();

    } catch (error) {
        console.error("Error loading applications:", error);

        table.innerHTML = `
            <tr>
                <td colspan="6">
                    Unable to load applications. Please refresh.
                </td>
            </tr>
        `;

        updateCounts();
    }
}


// ======================================
// Get Unique Application ID
// ======================================

function getApplicationId(app) {
    return app.registrationId || app.id;
}


// ======================================
// Display Applications
// ======================================

function renderApplications() {
    const table = document.getElementById("applicationTable");

    const search = document.getElementById("searchInput")
        .value.toLowerCase().trim();

    const filter = document.getElementById("statusFilter").value;

    const filtered = applications.filter(app => {
        const name = (app.name || "").toLowerCase();
        const usn = (app.usn || "").toLowerCase();
        const scholarship = (app.scholarship || "").toLowerCase();

        const matchesSearch =
            name.includes(search) ||
            usn.includes(search) ||
            scholarship.includes(search);

        const matchesStatus =
            filter === "All" || app.status === filter;

        return matchesSearch && matchesStatus;
    });

    table.innerHTML = "";

    if (filtered.length === 0) {
        table.innerHTML = `
            <tr>
                <td colspan="6">
                    No matching applications found.
                </td>
            </tr>
        `;
    } else {
        filtered.forEach(app => {
            const row = document.createElement("tr");

            const values = [
                getApplicationId(app) || "N/A",
                app.name || "N/A",
                app.scholarship || "Not selected",
                app.eligibility || "Not Checked",
                app.status || "Pending"
            ];

            values.forEach((value, index) => {
                const cell = document.createElement("td");

                if (index === 4) {
                    const status = document.createElement("span");

                    status.className =
                        "status status-" +
                        String(value).toLowerCase().replace(/\s+/g, "-");

                    status.textContent = value;

                    cell.appendChild(status);
                } else {
                    cell.textContent = value;
                }

                row.appendChild(cell);
            });

            // Review Button
            const actionCell = document.createElement("td");
            const reviewButton = document.createElement("button");

            reviewButton.className = "action-button";
            reviewButton.textContent = "Review";

            reviewButton.addEventListener("click", function () {
                reviewApplication(getApplicationId(app));
            });

            actionCell.appendChild(reviewButton);
            row.appendChild(actionCell);

            table.appendChild(row);
        });
    }

    updateCounts();
}


// ======================================
// Update Dashboard Statistics
// ======================================

function updateCounts() {
    document.getElementById("totalCount").textContent =
        applications.length;

    document.getElementById("pendingCount").textContent =
        applications.filter(app =>
            app.status === "Pending"
        ).length;

    document.getElementById("approvedCount").textContent =
        applications.filter(app =>
            app.status === "Approved"
        ).length;

    document.getElementById("rejectedCount").textContent =
        applications.filter(app =>
            app.status === "Rejected"
        ).length;
}


// ======================================
// Enable / Disable Decision Buttons
// ======================================

function updateDecisionButtons(app) {
    const approveButton =
        document.getElementById("approveApplicationButton");

    const rejectButton =
        document.getElementById("rejectApplicationButton");

    const canDecide =
        app && app.status === "Pending";

    approveButton.disabled = !canDecide;
    rejectButton.disabled = !canDecide;
}


// ======================================
// Review Selected Application
// ======================================

function reviewApplication(registrationId) {
    const app = applications.find(item =>
        String(getApplicationId(item)) === String(registrationId)
    );

    if (!app) {
        return;
    }

    selectedApplicationId = getApplicationId(app);

    document.getElementById("reviewMessage").textContent =
        "Reviewing application for " + app.name;

    const details = document.getElementById("reviewDetails");

    details.innerHTML = "";

    const fields = [
        ["Application ID", getApplicationId(app)],
        ["USN", app.usn],
        ["Student Name", app.name],
        ["Scholarship", app.scholarship || "Not selected"],
        ["Academic Year", app.academicYear || "Not entered"],
        [
            "Marks",
            app.marks == null ? "Not entered" : app.marks + "%"
        ],
        [
            "Attendance",
            app.attendance == null
                ? "Not entered"
                : app.attendance + "%"
        ],
        [
            "Family Income",
            app.familyIncome == null
                ? "Not entered"
                : "₹" + app.familyIncome
        ],
        ["Eligibility", app.eligibility || "Not Checked"],
        ["Application Status", app.status || "Pending"]
    ];

    fields.forEach(([label, value]) => {
        const paragraph = document.createElement("p");
        const strong = document.createElement("strong");

        strong.textContent = label + ": ";

        paragraph.appendChild(strong);
        paragraph.appendChild(
            document.createTextNode(
                value == null ? "Not available" : String(value)
            )
        );

        details.appendChild(paragraph);
    });

    document.getElementById("decisionMessage").textContent = "";

    updateDecisionButtons(app);

    document.getElementById("review").scrollIntoView({
        behavior: "smooth"
    });
}


// ======================================
// Approve or Reject Application
// ======================================

async function updateApplicationDecision(decision) {
    const message =
        document.getElementById("decisionMessage");

    if (selectedApplicationId == null) {
        message.textContent =
            "Please select an application first.";

        return;
    }

    const app = applications.find(item =>
        String(getApplicationId(item)) ===
        String(selectedApplicationId)
    );

    if (!app) {
        message.textContent =
            "Selected application could not be found.";

        return;
    }

    if (app.status !== "Pending") {
        message.textContent =
            "This application has already been processed.";

        updateDecisionButtons(app);

        return;
    }

    const decisionText =
        decision === "Approved" ? "approve" : "reject";

    const confirmed = confirm(
        "Are you sure you want to " +
        decisionText +
        " this application for " +
        app.name +
        "?"
    );

    if (!confirmed) {
        return;
    }

    const approveButton =
        document.getElementById("approveApplicationButton");

    const rejectButton =
        document.getElementById("rejectApplicationButton");

    approveButton.disabled = true;
    rejectButton.disabled = true;

    message.textContent = "Saving clerk decision...";

    try {
        const response = await fetch("clerk-decision", {
            method: "POST",

            headers: {
                "Content-Type":
                    "application/x-www-form-urlencoded"
            },

            body: new URLSearchParams({
                registrationId: String(selectedApplicationId),
                decision: decision
            }).toString()
        });

        const result = await response.json();

        if (!response.ok || !result.success) {
            throw new Error(
                result.message ||
                "Unable to save the application decision."
            );
        }

        message.textContent =
            "Application " +
            decision.toLowerCase() +
            " successfully.";

        // Reload updated applications from database
        await loadApplications();

        // Review the same application again
        reviewApplication(selectedApplicationId);

        document.getElementById("decisionMessage").textContent =
            "Application " +
            decision.toLowerCase() +
            " successfully.";

    } catch (error) {
        console.error("Application decision error:", error);

        message.textContent =
            error.message ||
            "Unable to save the decision. Please try again.";

        updateDecisionButtons(app);
    }
}


// ======================================
// Approve and Reject Button Listeners
// ======================================

document
    .getElementById("approveApplicationButton")
    .addEventListener("click", function () {
        updateApplicationDecision("Approved");
    });

document
    .getElementById("rejectApplicationButton")
    .addEventListener("click", function () {
        updateApplicationDecision("Rejected");
    });


// ======================================
// Academic Records: Save to MySQL
// ======================================

const academicRecordForm =
    document.getElementById("academicRecordForm");

if (academicRecordForm) {
    academicRecordForm.addEventListener("submit", async function (event) {
        event.preventDefault();

        const message =
            document.getElementById("recordMessage");

        const formData = new FormData(academicRecordForm);

        message.textContent = "Saving academic record...";
        message.style.color = "#6844bd";

        try {
            const response = await fetch("academic-record", {
                method: "POST",

                headers: {
                    "Content-Type":
                        "application/x-www-form-urlencoded"
                },

                body: new URLSearchParams(formData).toString()
            });

            const result = await response.json();

            message.textContent = result.message;

            message.style.color =
                result.success ? "green" : "red";

            if (result.success) {
                academicRecordForm.reset();

                await loadApplications();
            }

        } catch (error) {
            message.textContent =
                "Unable to connect to the server. Please try again.";

            message.style.color = "red";

            console.error(error);
        }
    });
}


// ======================================
// Status Filter
// ======================================

const statusFilter =
    document.getElementById("statusFilter");

statusFilter.innerHTML = `
    <option value="All">All Application Statuses</option>
    <option value="Pending">Pending</option>
    <option value="Approved">Approved</option>
    <option value="Rejected">Rejected</option>
`;


// ======================================
// Dashboard Labels and Messages
// ======================================

const panelDescription =
    document.querySelector(".panel-heading p");

if (panelDescription) {
    panelDescription.textContent =
        "Live scholarship applications fetched from the database.";
}


// ======================================
// Search Listener
// ======================================

document.getElementById("searchInput").addEventListener(
    "input",
    renderApplications
);

statusFilter.addEventListener(
    "change",
    renderApplications
);


// ======================================
// Initial Database Loading
// ======================================

loadApplications();
