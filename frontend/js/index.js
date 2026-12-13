/**
 * 首页逻辑：加载分类、按关键词/分类/状态搜索商品并渲染商品卡片列表。
 */
(function () {
  const {
    escapeHtml,
    formatStatus,
    formatPrice,
    showAlert,
    hideAlert,
    updateHealthBadge,
    syncAuthSession,
    buildCategoryMap,
    renderMediaHtml,
  } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const authNavEl = document.getElementById("authNav");
  const searchFormEl = document.getElementById("searchForm");
  const keywordInputEl = document.getElementById("keywordInput");
  const statusSelectEl = document.getElementById("statusSelect");
  const resetBtnEl = document.getElementById("resetBtn");
  const categoryPillsEl = document.getElementById("categoryPills");
  const pageAlertEl = document.getElementById("pageAlert");
  const resultCountEl = document.getElementById("resultCount");
  const activeFilterTextEl = document.getElementById("activeFilterText");
  const productGridEl = document.getElementById("productGrid");

  let currentCategoryId = "";
  let categoryMap = new Map();

  async function init() {
    updateHealthBadge(healthBadgeEl);
    syncAuthSession(authNavEl);
    await loadCategories();
    await loadProducts();
  }

  /** 从后端加载全部分类，生成分类筛选胶囊按钮。 */
  async function loadCategories() {
    try {
      const res = await window.CampusApi.listCategories();
      const categories = res.data || [];
      categoryMap = buildCategoryMap(categories);

      const buttonsHtml = [
        `<button type="button" class="pill-btn ${currentCategoryId === "" ? "active" : ""}" data-category-id="">全部分类</button>`,
        ...categories.map(
          (cat) =>
            `<button type="button" class="pill-btn ${String(cat.id) === currentCategoryId ? "active" : ""}" data-category-id="${escapeHtml(cat.id)}">${escapeHtml(cat.name)}</button>`
        ),
      ];
      categoryPillsEl.innerHTML = buttonsHtml.join("");
    } catch (err) {
      showAlert(pageAlertEl, `加载商品分类失败：${err.message}`, "error");
    }
  }

  /** 按当前条件调用 GET /api/products 并渲染商品卡片。 */
  async function loadProducts() {
    hideAlert(pageAlertEl);
    resultCountEl.textContent = "正在加载商品...";

    const title = keywordInputEl.value.trim();
    const status = statusSelectEl.value;
    updateFilterSummary(title, currentCategoryId, status);

    try {
      const res = await window.CampusApi.listProducts({
        title,
        categoryId: currentCategoryId,
        status,
      });
      const products = res.data || [];
      renderProducts(products);
    } catch (err) {
      resultCountEl.textContent = "加载失败";
      productGridEl.innerHTML = "";
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  function updateFilterSummary(title, categoryId, status) {
    const parts = [];
    if (title) parts.push(`关键词「${title}」`);
    if (categoryId) parts.push(`分类「${categoryMap.get(Number(categoryId)) || "#" + categoryId}」`);
    if (status) parts.push(`状态「${formatStatus(status)}」`);
    activeFilterTextEl.textContent = parts.length > 0 ? `当前筛选：${parts.join(" · ")}` : "当前显示全部商品";
  }

  function renderProducts(products) {
    resultCountEl.textContent = `共找到 ${products.length} 件商品`;
    if (products.length === 0) {
      productGridEl.innerHTML = `
        <div class="empty-state" style="grid-column: 1 / -1;">
          <p style="font-size: 1.05rem; margin-bottom: 10px;">暂时没有符合条件的商品</p>
          <a class="btn btn-primary btn-sm" href="pages/publish.html">发布一件新闲置</a>
        </div>`;
      return;
    }

    productGridEl.innerHTML = products
      .map((item) => {
        const categoryName = categoryMap.get(Number(item.categoryId)) || `分类 #${item.categoryId}`;
        const statusCode = item.status || "ON_SALE";
        const detailUrl = `pages/detail.html?id=${encodeURIComponent(item.id)}`;
        return `
          <a class="product-card" href="${detailUrl}">
            <div class="product-thumb">
              ${renderMediaHtml(item.imageUrl, item.title, categoryName)}
              <span class="status-badge status-${escapeHtml(statusCode)}">${escapeHtml(formatStatus(statusCode))}</span>
            </div>
            <div class="product-body">
              <h3 class="product-title">${escapeHtml(item.title)}</h3>
              <div class="product-price">¥${formatPrice(item.price)}</div>
              <div class="product-meta">
                <span>分类：${escapeHtml(categoryName)} · 卖家：${escapeHtml(item.sellerNickname || "用户 #" + item.sellerId)}</span>
                <span>交易地点：${escapeHtml(item.campusLocation || "校内面议")}</span>
                <span>发布时间：${escapeHtml(item.createdAt || "-")}</span>
              </div>
            </div>
          </a>`;
      })
      .join("");
  }

  searchFormEl.addEventListener("submit", (event) => {
    event.preventDefault();
    loadProducts();
  });

  statusSelectEl.addEventListener("change", () => {
    loadProducts();
  });

  categoryPillsEl.addEventListener("click", (event) => {
    const btn = event.target.closest(".pill-btn");
    if (!btn) return;
    currentCategoryId = btn.dataset.categoryId || "";
    for (const el of categoryPillsEl.querySelectorAll(".pill-btn")) {
      el.classList.toggle("active", el === btn);
    }
    loadProducts();
  });

  resetBtnEl.addEventListener("click", () => {
    keywordInputEl.value = "";
    statusSelectEl.value = "";
    currentCategoryId = "";
    for (const el of categoryPillsEl.querySelectorAll(".pill-btn")) {
      el.classList.toggle("active", (el.dataset.categoryId || "") === "");
    }
    loadProducts();
  });

  init();
})();
