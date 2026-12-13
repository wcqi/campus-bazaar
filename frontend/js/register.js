/**
 * 注册页逻辑：前端校验、调用 POST /api/auth/register，成功后保存登录态并跳转首页。
 */
(function () {
  const { showAlert, hideAlert, updateHealthBadge } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const pageAlertEl = document.getElementById("pageAlert");
  const registerFormEl = document.getElementById("registerForm");
  const usernameInputEl = document.getElementById("usernameInput");
  const nicknameInputEl = document.getElementById("nicknameInput");
  const passwordInputEl = document.getElementById("passwordInput");
  const confirmPasswordInputEl = document.getElementById("confirmPasswordInput");
  const studentIdInputEl = document.getElementById("studentIdInput");
  const contactInputEl = document.getElementById("contactInput");
  const submitBtnEl = document.getElementById("submitBtn");

  updateHealthBadge(healthBadgeEl);

  registerFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();
    hideAlert(pageAlertEl);

    const username = usernameInputEl.value.trim();
    const nickname = nicknameInputEl.value.trim();
    const password = passwordInputEl.value;
    const confirmPassword = confirmPasswordInputEl.value;

    if (!/^[a-zA-Z0-9_]{3,30}$/.test(username)) {
      showAlert(pageAlertEl, "用户名需为 3~30 位字母、数字或下划线", "error");
      return;
    }
    if (!nickname) {
      showAlert(pageAlertEl, "请输入展示昵称", "error");
      return;
    }
    if (password.length < 6 || password.length > 32) {
      showAlert(pageAlertEl, "密码长度需在 6~32 位之间", "error");
      return;
    }
    if (password !== confirmPassword) {
      showAlert(pageAlertEl, "两次输入的密码不一致", "error");
      return;
    }

    submitBtnEl.disabled = true;
    submitBtnEl.textContent = "正在注册...";

    try {
      await window.CampusApi.register({
        username,
        password,
        nickname,
        studentId: studentIdInputEl.value.trim(),
        contact: contactInputEl.value.trim(),
      });
      window.location.href = "../index.html";
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
      submitBtnEl.disabled = false;
      submitBtnEl.textContent = "注册并登录";
    }
  });
})();
