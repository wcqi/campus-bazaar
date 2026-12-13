/**
 * 前端公共工具函数：状态中文映射、XSS 转义、金额/时间格式化、顶部状态检查。
 */
(function (global) {
  const STATUS_TEXT = {
    ON_SALE: "在售",
    RESERVED: "已预订",
    SOLD: "已售出",
    OFF_SHELF: "已下架",
  };

  /** HTML 特殊字符转义，防止商品标题/描述中的标签注入页面。 */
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

  /** 将后端英文状态码转为页面展示的中文标签。 */
  function formatStatus(status) {
    return STATUS_TEXT[status] || status || "未知";
  }

  /** 统一金额显示为两位小数，例如 45.00。 */
  function formatPrice(price) {
    const num = Number(price);
    return Number.isFinite(num) ? num.toFixed(2) : "0.00";
  }

  /** 在页面横幅区域展示提示信息（info / success / error）。 */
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

  /** 探测 /api/health 并更新导航栏右上角连接状态徽章。 */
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

  /** 构造分类 id -> name 查找表，方便在商品卡片和详情中显示中文分类名。 */
  function buildCategoryMap(categories) {
    const map = new Map();
    for (const cat of categories || []) {
      map.set(Number(cat.id), cat.name);
    }
    return map;
  }

  /** 构建带容错的图片区域 HTML（无图片或加载失败时显示整洁的分类占位图）。 */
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
    escapeHtml,
    formatStatus,
    formatPrice,
    showAlert,
    hideAlert,
    updateHealthBadge,
    buildCategoryMap,
    renderMediaHtml,
  };
})(window);
