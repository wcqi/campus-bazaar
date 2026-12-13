/**
 * 登录页逻辑：校验输入、调用 POST /api/auth/login、保存 Token 并跳转回原页面。
 */
(function () {
  const { showAlert, hideAlert, updateHealthBadge } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const pageAlertEl = document.getElementById("pageAlert");
  const loginFormEl = document.getElementById("loginForm");
  const usernameInputEl = document.getElementById("usernameInput");
  const passwordInputEl = document.getElementById("passwordInput");
  const submitBtnEl = document.getElementById("submitBtn");

  const params = new URLSearchParams(window.location.search);
  const redirectUrl = params.get("redirect") || "../index.html";

  updateHealthBadge(healthBadgeEl);

  for (const btn of document.querySelectorAll(".quick-fill")) {
    btn.addEventListener("click", () => {
      usernameInputEl.value = btn.dataset.user || "";
      passwordInputEl.value = "123456";
      hideAlert(pageAlertEl);
    });
  }

  loginFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();
    hideAlert(pageAlertEl);

    const username = usernameInputEl.value.trim();
    const password = passwordInputEl.value;

    if (!username || !password) {
      showAlert(pageAlertEl, "请输入用户名和密码", "error");
      return;
    }

    submitBtnEl.disabled = true;
    submitBtnEl.textContent = "正在登录...";

    try {
      await window.CampusApi.login({ username, password });
      window.location.href = redirectUrl;
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
      submitBtnEl.disabled = false;
      submitBtnEl.textContent = "立即登录";
    }
  });
})();
