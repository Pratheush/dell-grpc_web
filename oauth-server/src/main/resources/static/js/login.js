document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("loginForm");
    const username = document.getElementById("username");
    const password = document.getElementById("password");
    const loginBtn = document.getElementById("loginBtn");

    function toggleButton() {
        if (username.value.trim() && password.value.trim()) {
            if (loginBtn.classList.contains("hidden")) {
                loginBtn.classList.remove("hidden");
                loginBtn.classList.add("fade-in");
            }
        } else {
            loginBtn.classList.add("hidden");
            loginBtn.classList.remove("fade-in");
        }
    }

    username.addEventListener("input", toggleButton);
    password.addEventListener("input", toggleButton);

    form.addEventListener("submit", (event) => {
        if (password.value.trim().length < 6) {
            event.preventDefault();
            alert("Password must be at least 6 characters long.");
        }
    });

    // Fade-in error/logout bars if Thymeleaf renders them
    const errorBar = document.querySelector(".error-bar");
    const logoutBar = document.querySelector(".logout-bar");

    if (errorBar) errorBar.classList.add("fade-in");
    if (logoutBar) logoutBar.classList.add("fade-in");
});
