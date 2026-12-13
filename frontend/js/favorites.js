/**
 * “我的收藏”页面逻辑：展示当前用户收藏的全部商品，并支持一键取消收藏。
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
    buildLoginUrl,
    buildCategoryMap,
    renderMediaHtml,
  } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const authNavEl = document.getElementById("authNav");
  const pageAlertEl = document.getElementById("pageAlert");
  const resultCountEl = document.getElementById("resultCount");
  const productGridEl = document.getElementById("productGrid");

  let categoryMap = new Map();

  async function init() {
    updateHealthBadge(healthBadgeEl);
    const currentUser = await syncAuthSession(authNavEl);

    if (!currentUser) {
      resultCountEl.textContent = "";
      showAlert(pageAlertEl, "请先登录后再查看我的收藏", "info");
      productGridEl.innerHTML = `
        <div class="empty-state" style="grid-column: 1 / -1;">
          <p style="margin-bottom: 12px;">当前未登录</p>
          <a class="btn btn-primary btn-sm" href="${buildLoginUrl()}">前往登录</a>
        </div>`;
      return;
    }

    await loadFavorites();
  }

  async function loadFavorites() {
    hideAlert(pageAlertEl);
    try {
      const [catRes, favRes] = await Promise.all([
        window.CampusApi.listCategories(),
        window.CampusApi.listFavorites(),
      ]);
      categoryMap = buildCategoryMap(catRes.data || []);
      const products = favRes.data || [];
      resultCountEl.textContent = `共收藏 ${products.length} 件商品`;

      if (products.length === 0) {
        productGridEl.innerHTML = `
          <div class="empty-state" style="grid-column: 1 / -1;">
            <p style="margin-bottom: 12px;">你还没有收藏任何商品</p>
            <a class="btn btn-primary btn-sm" href="../index.html">去逛逛校园闲置</a>
          </div>`;
        return;
      }

      productGridEl.innerHTML = products
        .map((item) => {
          const categoryName = categoryMap.get(Number(item.categoryId)) || `分类 #${item.categoryId}`;
          const statusCode = item.status || "ON_SALE";
          return `
            <div class="product-card">
              <a href="detail.html?id=${encodeURIComponent(item.id)}">
                <div class="product-thumb">
                  ${renderMediaHtml(item.imageUrl, item.title, categoryName)}
                  <span class="status-badge status-${escapeHtml(statusCode)}">${escapeHtml(formatStatus(statusCode))}</span>
                </div>
              </a>
              <div class="product-body">
                <a href="detail.html?id=${encodeURIComponent(item.id)}">
                  <h3 class="product-title">${escapeHtml(item.title)}</h3>
                </a>
                <div class="product-price">¥${formatPrice(item.price)}</div>
                <div class="product-meta">
                  <span>分类：${escapeHtml(categoryName)} · 卖家：${escapeHtml(item.sellerNickname || "用户 #" + item.sellerId)}</span>
                  <span>地点：${escapeHtml(item.campusLocation || "校内面议")}</span>
                </div>
                <div style="margin-top:12px; display:flex; gap:8px;">
                  <a class="btn btn-secondary btn-sm" style="flex:1;" href="detail.html?id=${encodeURIComponent(item.id)}">查看详情</a>
                  <button type="button" class="btn btn-danger btn-sm remove-fav-btn" data-id="${escapeHtml(item.id)}">取消收藏</button>
                </div>
              </div>
            </div>`;
        })
        .join("");

      for (const btn of productGridEl.querySelectorAll(".remove-fav-btn")) {
        btn.addEventListener("click", async () => {
          const id = btn.dataset.id;
          try {
            await window.CampusApi.removeFavorite(id);
            await loadFavorites();
          } catch (err) {
            showAlert(pageAlertEl, err.message, "error");
          }
        });
      }
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  init();
})();
