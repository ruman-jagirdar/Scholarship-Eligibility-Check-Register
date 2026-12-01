
const eligibilityForm = document.getElementById("eligibilityForm");
const result = document.getElementById("result");

const registerButton =
    document.getElementById("registerForScholarshipButton");

registerButton.hidden = true;


// Check student eligibility
eligibilityForm.addEventListener("submit", async function (event) {
    event.preventDefault();

    result.textContent = "";
    registerButton.hidden = true;

    const submitButton =
        eligibilityForm.querySelector('button[type="submit"]');

    submitButton.disabled = true;
    submitButton.textContent = "Checking Eligibility...";

    result.textContent =
        "Checking your verified academic record...";

    try {
        const response = await fetch("student-check-eligibility", {
            method: "POST"
        });

        const data = await response.json();

        if (!response.ok || !data.success) {
            throw new Error(
                data.message || "Unable to check eligibility."
            );
        }

        result.textContent = "";

        const heading = document.createElement("h3");

        heading.textContent =
            "Eligibility Result: " + data.status;

        result.appendChild(heading);

        if (data.status === "ELIGIBLE") {

            result.style.color = "#287a43";

            const message = document.createElement("p");

            message.textContent =
                "Congratulations! You meet all five scholarship eligibility rules.";

            result.appendChild(message);

            // Show Register button only when eligible
            registerButton.hidden = false;
            registerButton.disabled = false;
            registerButton.textContent =
                "Register for Scholarship";

        } else {

            result.style.color = "#c62828";

            const message = document.createElement("p");

            message.textContent =
                "You do not currently meet all eligibility requirements.";

            result.appendChild(message);

            if (data.reasons && data.reasons.length > 0) {

                const reasonHeading =
                    document.createElement("p");

                reasonHeading.textContent =
                    "Reasons for not being eligible:";

                result.appendChild(reasonHeading);

                const list = document.createElement("ul");

                data.reasons.forEach(function (reason) {

                    const item = document.createElement("li");

                    item.textContent =
                        reason.code + ": " + reason.message;

                    list.appendChild(item);
                });

                result.appendChild(list);
            }
        }

    } catch (error) {

        console.error("Eligibility check error:", error);

        result.textContent = error.message;
        result.style.color = "#c62828";

    } finally {

        submitButton.disabled = false;
        submitButton.textContent = "Check My Eligibility";
    }
});


// Register for scholarship
registerButton.addEventListener("click", async function () {

    const confirmation = confirm(
        "Are you sure you want to register for this scholarship?"
    );

    if (!confirmation) {
        return;
    }

    registerButton.disabled = true;
    registerButton.textContent = "Registering...";

    result.textContent =
        "Submitting your scholarship registration...";

    try {
        const response = await fetch("student-register", {
            method: "POST"
        });

        const data = await response.json();

        if (!response.ok || !data.success) {
            throw new Error(
                data.message || "Registration failed."
            );
        }

        result.textContent = "";

        const heading = document.createElement("h3");

        heading.textContent =
            data.registered
                ? "Registration Successful!"
                : "Registration Not Completed";

        result.appendChild(heading);

        const message = document.createElement("p");

        message.textContent = data.message;

        result.appendChild(message);

        if (data.registered) {

            result.style.color = "#287a43";

            registerButton.hidden = true;

            const dashboardLink =
                document.createElement("a");

            dashboardLink.href = "dashboard.html";
            dashboardLink.textContent =
                "View My Applications";

            result.appendChild(dashboardLink);

        } else {

            result.style.color = "#c62828";

            registerButton.disabled = false;
            registerButton.textContent =
                "Register for Scholarship";
        }

    } catch (error) {

        console.error("Registration error:", error);

        result.textContent = error.message;
        result.style.color = "#c62828";

        registerButton.disabled = false;
        registerButton.textContent =
            "Register for Scholarship";
    }
});


// Reset eligibility form
eligibilityForm.addEventListener("reset", function () {

    result.textContent = "";
    result.style.color = "";

    registerButton.hidden = true;
    registerButton.disabled = false;
    registerButton.textContent =
        "Register for Scholarship";
});
