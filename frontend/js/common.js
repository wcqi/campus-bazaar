/**
 * 前端公共工具函数：状态中文映射、XSS 转义、金额格式化、顶部登录导航渲染与权限辅助。
 */
(function (global) {
  const STATUS_TEXT = {
    ON_SALE: "在售",
    RESERVED: "已预订",
    SOLD: "已售出",
    OFF_SHELF: "已下架",
  };

  const INTENT_STATUS_TEXT = {
    PENDING: "待卖家确认",
    ACCEPTED: "卖家已同意",
    REJECTED: "卖家已拒绝",
    CANCELLED: "买家已取消",
    COMPLETED: "交易已完成",
  };

  function isSubPage() {
    return global.location.pathname.includes("/pages/");
  }

  function pageUrl(pageName) {
    return isSubPage() ? pageName : `pages/${pageName}`;
  }

  function homeUrl() {
    return isSubPage() ? "../index.html" : "index.html";
  }

  /** HTML 特殊字符转义，防止 XSS 注入。 */
  function escapeHtml(value) {
    if (value === null || value === undefined) {
      return "";
    }
    return String(value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function formatStatus(status) {
    return STATUS_TEXT[status] || status || "未知";
  }

  function formatIntentStatus(status) {
    return INTENT_STATUS_TEXT[status] || status || "未知";
  }

  function formatPrice(price) {
    const num = Number(price);
    return Number.isFinite(num) ? num.toFixed(2) : "0.00";
  }

  function showAlert(element, message, type = "info") {
    if (!element) {
      return;
    }
    element.className = `alert alert-${type}`;
    element.textContent = message;
    element.classList.remove("hidden");
  }

  function hideAlert(element) {
    if (!element) {
      return;
    }
    element.classList.add("hidden");
  }

  async function updateHealthBadge(badgeEl) {
    if (!badgeEl) {
      return;
    }
    try {
      const res = await global.CampusApi.checkHealth();
      const dbUp = res.data && res.data.database === "UP";
      badgeEl.className = dbUp ? "status-pill ok" : "status-pill err";
      badgeEl.textContent = dbUp ? "● 后端与数据库已连接" : "● 数据库未就绪";
    } catch (err) {
      badgeEl.className = "status-pill err";
      badgeEl.textContent = "● 后端未连接";
    }
  }

  /** 渲染导航栏的用户登录状态区域（登录/注册 或 昵称/我的发布/退出）。 */
  function renderAuthNav(containerEl) {
    if (!containerEl) {
      return;
    }
    const user = global.CampusApi.getCurrentUser();
    const token = global.CampusApi.getToken();

    if (!user || !token) {
      const loginTarget = `${pageUrl("login.html")}?redirect=${encodeURIComponent(global.location.href)}`;
      containerEl.innerHTML = `
        <a class="nav-link" href="${loginTarget}">登录</a>
        <a class="btn btn-secondary btn-sm" href="${pageUrl("register.html")}">注册</a>`;
      return;
    }

    const adminTag = user.role === "ADMIN" ? `<span class="role-tag">管理员</span>` : "";
    const adminLink = user.role === "ADMIN"
      ? `<a class="nav-link" href="${pageUrl("admin.html")}">管理后台</a>`
      : "";
    containerEl.innerHTML = `
      <a class="nav-link" href="${pageUrl("favorites.html")}">我的收藏</a>
      <a class="nav-link" href="${pageUrl("intents.html")}">购买意向</a>
      <a class="nav-link" href="${pageUrl("my-products.html")}">我的发布</a>
      ${adminLink}
      <span class="user-chip">${escapeHtml(user.nickname || user.username)}${adminTag}</span>
      <button type="button" id="logoutNavBtn" class="btn btn-secondary btn-sm">退出</button>`;

    const logoutBtn = containerEl.querySelector("#logoutNavBtn");
    logoutBtn.addEventListener("click", async () => {
      await global.CampusApi.logout();
      global.location.reload();
    });
  }

  /** 若本地已有 Token，向后端核实一次登录状态（服务重启导致内存会话失效时自动清理）。 */
  async function syncAuthSession(containerEl) {
    renderAuthNav(containerEl);
    if (!global.CampusApi.getToken()) {
      return null;
    }
    try {
      const res = await global.CampusApi.getMe();
      renderAuthNav(containerEl);
      return res.data;
    } catch (err) {
      renderAuthNav(containerEl);
      return null;
    }
  }

  /** 判断当前登录用户是否有权管理指定商品（卖家本人或管理员）。 */
  function isOwnerOrAdmin(product, user) {
    if (!product || !user) {
      return false;
    }
    return Number(product.sellerId) === Number(user.id) || user.role === "ADMIN";
  }

  function buildLoginUrl(redirectTarget) {
    const target = redirectTarget || global.location.href;
    return `${pageUrl("login.html")}?redirect=${encodeURIComponent(target)}`;
  }

  function buildCategoryMap(categories) {
    const map = new Map();
    for (const cat of categories || []) {
      map.set(Number(cat.id), cat.name);
    }
    return map;
  }

  function renderMediaHtml(imageUrl, title, categoryName) {
    const safeCat = escapeHtml(categoryName || "校园闲置");
    const placeholderHtml = `
      <div class="thumb-placeholder">
        <span class="icon">🛍️</span>
        <span class="cat-label">${safeCat}</span>
      </div>`;

    if (!imageUrl || !String(imageUrl).trim()) {
      return placeholderHtml;
    }
    const safeUrl = escapeHtml(String(imageUrl).trim());
    const safeTitle = escapeHtml(title || "商品图片");
    return `
      <img src="${safeUrl}" alt="${safeTitle}"
           onerror="this.style.display='none'; this.nextElementSibling.style.display='block';" />
      <div class="thumb-placeholder" style="display:none;">
        <span class="icon">🛍️</span>
        <span class="cat-label">${safeCat}</span>
      </div>`;
  }

  global.CampusCommon = {
    STATUS_TEXT,
    INTENT_STATUS_TEXT,
    homeUrl,
    pageUrl,
    escapeHtml,
    formatStatus,
    formatIntentStatus,
    formatPrice,
    showAlert,
    hideAlert,
    updateHealthBadge,
    renderAuthNav,
    syncAuthSession,
    isOwnerOrAdmin,
    buildLoginUrl,
    buildCategoryMap,
    renderMediaHtml,
  };
})(window);
