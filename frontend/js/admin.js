/**
 * 管理员后台逻辑：
 * - 校验当前登录账号是否为 ADMIN
 * - 分类管理：新增、编辑名称/排序、删除
 * - 商品监管：下架违规商品（填写原因）、恢复在售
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
  } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const authNavEl = document.getElementById("authNav");
  const pageAlertEl = document.getElementById("pageAlert");
  const adminContentEl = document.getElementById("adminContent");

  const addCategoryFormEl = document.getElementById("addCategoryForm");
  const newCatNameInputEl = document.getElementById("newCatNameInput");
  const newCatSortInputEl = document.getElementById("newCatSortInput");
  const categoryTableBodyEl = document.getElementById("categoryTableBody");

  const adminProductStatusFilterEl = document.getElementById("adminProductStatusFilter");
  const productTableBodyEl = document.getElementById("productTableBody");

  async function init() {
    updateHealthBadge(healthBadgeEl);
    const currentUser = await syncAuthSession(authNavEl);

    if (!currentUser) {
      showAlert(pageAlertEl, "请先使用管理员账号（如 admin / 123456）登录。", "info");
      adminContentEl.insertAdjacentHTML(
        "beforebegin",
        `<div class="empty-state"><a class="btn btn-primary btn-sm" href="${buildLoginUrl()}">前往登录</a></div>`
      );
      return;
    }

    if (currentUser.role !== "ADMIN") {
      showAlert(pageAlertEl, "权限不足：当前登录账号不是管理员（ADMIN）。", "error");
      return;
    }

    adminContentEl.classList.remove("hidden");
    await Promise.all([loadCategories(), loadProducts()]);
  }

  async function loadCategories() {
    try {
      const res = await window.CampusApi.listCategories();
      const categories = res.data || [];
      categoryTableBodyEl.innerHTML = categories
        .map(
          (cat) => `
          <tr>
            <td>#${escapeHtml(cat.id)}</td>
            <td><input type="text" class="cat-name-input" data-id="${escapeHtml(cat.id)}" value="${escapeHtml(cat.name)}" style="max-width:200px;" /></td>
            <td><input type="number" class="cat-sort-input" data-id="${escapeHtml(cat.id)}" value="${escapeHtml(cat.sortOrder)}" style="max-width:90px;" /></td>
            <td>
              <button type="button" class="btn btn-secondary btn-sm save-cat-btn" data-id="${escapeHtml(cat.id)}">保存</button>
              <button type="button" class="btn btn-danger btn-sm del-cat-btn" data-id="${escapeHtml(cat.id)}">删除</button>
            </td>
          </tr>`
        )
        .join("");

      for (const btn of categoryTableBodyEl.querySelectorAll(".save-cat-btn")) {
        btn.addEventListener("click", async () => {
          const id = btn.dataset.id;
          const name = categoryTableBodyEl.querySelector(`.cat-name-input[data-id="${id}"]`).value.trim();
          const sortOrder = Number(categoryTableBodyEl.querySelector(`.cat-sort-input[data-id="${id}"]`).value || 0);
          try {
            await window.CampusApi.updateCategory(id, { name, sortOrder });
            showAlert(pageAlertEl, `分类 #${id} 已保存`, "success");
            await loadCategories();
          } catch (err) {
            showAlert(pageAlertEl, err.message, "error");
          }
        });
      }

      for (const btn of categoryTableBodyEl.querySelectorAll(".del-cat-btn")) {
        btn.addEventListener("click", async () => {
          const id = btn.dataset.id;
          if (!window.confirm(`确定删除分类 #${id} 吗？`)) return;
          try {
            await window.CampusApi.deleteCategory(id);
            showAlert(pageAlertEl, `已删除分类 #${id}`, "success");
            await loadCategories();
          } catch (err) {
            showAlert(pageAlertEl, err.message, "error");
          }
        });
      }
    } catch (err) {
      showAlert(pageAlertEl, `加载分类失败：${err.message}`, "error");
    }
  }

  async function loadProducts() {
    try {
      const status = adminProductStatusFilterEl.value;
      const res = await window.CampusApi.listProducts({ status });
      const products = res.data || [];

      if (products.length === 0) {
        productTableBodyEl.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--text-muted);">暂无符合条件的商品</td></tr>`;
        return;
      }

      productTableBodyEl.innerHTML = products
        .map((p) => {
          const statusCode = p.status || "ON_SALE";
          const actionBtn = statusCode === "OFF_SHELF"
            ? `<button type="button" class="btn btn-secondary btn-sm restore-prod-btn" data-id="${escapeHtml(p.id)}">恢复在售</button>`
            : `<button type="button" class="btn btn-danger btn-sm off-shelf-prod-btn" data-id="${escapeHtml(p.id)}">违规下架</button>`;
          return `
            <tr>
              <td>#${escapeHtml(p.id)}</td>
              <td><a href="detail.html?id=${encodeURIComponent(p.id)}" style="color:var(--primary); font-weight:600;">${escapeHtml(p.title)}</a></td>
              <td>${escapeHtml(p.sellerNickname || "用户 #" + p.sellerId)}</td>
              <td>¥${formatPrice(p.price)}</td>
              <td><span class="status-badge status-${escapeHtml(statusCode)}">${escapeHtml(formatStatus(statusCode))}</span></td>
              <td>${escapeHtml(p.offShelfReason || "-")}</td>
              <td>${actionBtn}</td>
            </tr>`;
        })
        .join("");

      for (const btn of productTableBodyEl.querySelectorAll(".off-shelf-prod-btn")) {
        btn.addEventListener("click", async () => {
          const id = btn.dataset.id;
          const reason = window.prompt("请输入违规下架原因（必填）：", "违反校园交易规则");
          if (reason === null) return;
          if (!reason.trim()) {
            showAlert(pageAlertEl, "请填写下架原因", "error");
            return;
          }
          try {
            await window.CampusApi.adminOffShelfProduct(id, reason.trim());
            showAlert(pageAlertEl, `商品 #${id} 已违规下架`, "success");
            await loadProducts();
          } catch (err) {
            showAlert(pageAlertEl, err.message, "error");
          }
        });
      }

      for (const btn of productTableBodyEl.querySelectorAll(".restore-prod-btn")) {
        btn.addEventListener("click", async () => {
          const id = btn.dataset.id;
          try {
            await window.CampusApi.adminRestoreProduct(id);
            showAlert(pageAlertEl, `商品 #${id} 已恢复在售`, "success");
            await loadProducts();
          } catch (err) {
            showAlert(pageAlertEl, err.message, "error");
          }
        });
      }
    } catch (err) {
      showAlert(pageAlertEl, `加载商品列表失败：${err.message}`, "error");
    }
  }

  addCategoryFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();
    hideAlert(pageAlertEl);
    const name = newCatNameInputEl.value.trim();
    const sortOrder = Number(newCatSortInputEl.value || 0);
    if (!name) {
      showAlert(pageAlertEl, "请输入分类名称", "error");
      return;
    }
    try {
      await window.CampusApi.createCategory({ name, sortOrder });
      newCatNameInputEl.value = "";
      newCatSortInputEl.value = "0";
      showAlert(pageAlertEl, `已新增分类「${name}」`, "success");
      await loadCategories();
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
    }
  });

  adminProductStatusFilterEl.addEventListener("change", () => {
    loadProducts();
  });

  init();
})();
