/**
 * “我的发布”页面逻辑：校验已登录状态并展示当前用户发布的全部商品。
 */
(function () {
  const {
    escapeHtml,
    formatStatus,
    formatPrice,
    showAlert,
    updateHealthBadge,
    syncAuthSession,
    buildLoginUrl,
    buildCategoryMap,
    renderMediaHtml,
  } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const authNavEl = document.getElementById("authNav");
  const pageAlertEl = document.getElementById("pageAlert");
  const resultCountEl = document.getElementById("resultCount");
  const productGridEl = document.getElementById("productGrid");

  async function init() {
    updateHealthBadge(healthBadgeEl);
    const currentUser = await syncAuthSession(authNavEl);

    if (!currentUser) {
      resultCountEl.textContent = "";
      showAlert(pageAlertEl, "请先登录后再查看你发布的商品", "info");
      productGridEl.innerHTML = `
        <div class="empty-state" style="grid-column: 1 / -1;">
          <p style="margin-bottom: 12px;">当前未登录</p>
          <a class="btn btn-primary btn-sm" href="${buildLoginUrl()}">前往登录</a>
        </div>`;
      return;
    }

    try {
      const [catRes, prodRes] = await Promise.all([
        window.CampusApi.listCategories(),
        window.CampusApi.listProducts({ sellerId: currentUser.id }),
      ]);
      const categoryMap = buildCategoryMap(catRes.data || []);
      const products = prodRes.data || [];
      resultCountEl.textContent = `共 ${products.length} 件商品`;

      if (products.length === 0) {
        productGridEl.innerHTML = `
          <div class="empty-state" style="grid-column: 1 / -1;">
            <p style="margin-bottom: 12px;">你还没有发布过闲置商品</p>
            <a class="btn btn-primary btn-sm" href="publish.html">去发布第一件商品</a>
          </div>`;
        return;
      }

      productGridEl.innerHTML = products
        .map((item) => {
          const categoryName = categoryMap.get(Number(item.categoryId)) || `分类 #${item.categoryId}`;
          const statusCode = item.status || "ON_SALE";
          return `
            <a class="product-card" href="detail.html?id=${encodeURIComponent(item.id)}">
              <div class="product-thumb">
                ${renderMediaHtml(item.imageUrl, item.title, categoryName)}
                <span class="status-badge status-${escapeHtml(statusCode)}">${escapeHtml(formatStatus(statusCode))}</span>
              </div>
              <div class="product-body">
                <h3 class="product-title">${escapeHtml(item.title)}</h3>
                <div class="product-price">¥${formatPrice(item.price)}</div>
                <div class="product-meta">
                  <span>分类：${escapeHtml(categoryName)}</span>
                  <span>地点：${escapeHtml(item.campusLocation || "校内面议")}</span>
                  <span>发布时间：${escapeHtml(item.createdAt || "-")}</span>
                </div>
              </div>
            </a>`;
        })
        .join("");
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  init();
})();
