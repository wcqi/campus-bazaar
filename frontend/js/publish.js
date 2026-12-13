/**
 * 发布与编辑商品页逻辑：
 * - 无 ?id= 参数时：发布新商品（POST /api/products）
 * - 带 ?id= 参数时：回显已有商品并保存修改（PUT /api/products/{id}）
 */
(function () {
  const { escapeHtml, showAlert, hideAlert, updateHealthBadge } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const pageTitleEl = document.getElementById("pageTitle");
  const pageSubtitleEl = document.getElementById("pageSubtitle");
  const pageAlertEl = document.getElementById("pageAlert");
  const productFormEl = document.getElementById("productForm");

  const titleInputEl = document.getElementById("titleInput");
  const categorySelectEl = document.getElementById("categorySelect");
  const priceInputEl = document.getElementById("priceInput");
  const locationInputEl = document.getElementById("locationInput");
  const sellerSelectEl = document.getElementById("sellerSelect");
  const editOnlyFieldsEl = document.getElementById("editOnlyFields");
  const statusSelectEl = document.getElementById("statusSelect");
  const offShelfReasonInputEl = document.getElementById("offShelfReasonInput");
  const imageUrlInputEl = document.getElementById("imageUrlInput");
  const descriptionInputEl = document.getElementById("descriptionInput");
  const submitBtnEl = document.getElementById("submitBtn");
  const cancelLinkEl = document.getElementById("cancelLink");

  const params = new URLSearchParams(window.location.search);
  const editId = params.get("id");
  const isEditMode = Boolean(editId);

  async function init() {
    updateHealthBadge(healthBadgeEl);
    await loadCategories();

    if (isEditMode) {
      if (!/^\d+$/.test(editId)) {
        showAlert(pageAlertEl, "商品 ID 参数无效，无法编辑", "error");
        submitBtnEl.disabled = true;
        return;
      }
      pageTitleEl.textContent = "编辑商品信息";
      pageSubtitleEl.textContent = `正在修改商品 #${editId} 的内容，保存后将立即同步到数据库。`;
      submitBtnEl.textContent = "保存修改";
      document.title = `编辑商品 #${editId} - 拾物集市`;
      editOnlyFieldsEl.classList.remove("hidden");
      cancelLinkEl.href = `detail.html?id=${encodeURIComponent(editId)}`;
      await loadProductForEdit(editId);
    }
  }

  async function loadCategories() {
    try {
      const res = await window.CampusApi.listCategories();
      const categories = res.data || [];
      categorySelectEl.innerHTML = [
        `<option value="">请选择商品分类</option>`,
        ...categories.map((cat) => `<option value="${escapeHtml(cat.id)}">${escapeHtml(cat.name)}</option>`),
      ].join("");
    } catch (err) {
      categorySelectEl.innerHTML = `<option value="">分类加载失败</option>`;
      showAlert(pageAlertEl, `加载商品分类失败：${err.message}`, "error");
    }
  }

  async function loadProductForEdit(id) {
    try {
      const res = await window.CampusApi.getProduct(id);
      const p = res.data;
      titleInputEl.value = p.title || "";
      categorySelectEl.value = p.categoryId ? String(p.categoryId) : "";
      priceInputEl.value = p.price !== undefined && p.price !== null ? String(p.price) : "";
      locationInputEl.value = p.campusLocation || "";
      sellerSelectEl.value = p.sellerId ? String(p.sellerId) : "2";
      statusSelectEl.value = p.status || "ON_SALE";
      offShelfReasonInputEl.value = p.offShelfReason || "";
      imageUrlInputEl.value = p.imageUrl || "";
      descriptionInputEl.value = p.description || "";
    } catch (err) {
      showAlert(pageAlertEl, `加载商品信息失败：${err.message}`, "error");
      submitBtnEl.disabled = true;
    }
  }

  productFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();
    hideAlert(pageAlertEl);

    const title = titleInputEl.value.trim();
    const categoryId = Number(categorySelectEl.value);
    const price = Number(priceInputEl.value);
    const sellerId = Number(sellerSelectEl.value);

    if (!title) {
      showAlert(pageAlertEl, "请输入商品标题", "error");
      return;
    }
    if (!Number.isInteger(categoryId) || categoryId <= 0) {
      showAlert(pageAlertEl, "请选择有效的商品分类", "error");
      return;
    }
    if (!Number.isFinite(price) || price <= 0) {
      showAlert(pageAlertEl, "请输入大于 0 的商品价格", "error");
      return;
    }

    const payload = {
      sellerId,
      categoryId,
      title,
      price,
      campusLocation: locationInputEl.value.trim(),
      imageUrl: imageUrlInputEl.value.trim(),
      description: descriptionInputEl.value.trim(),
    };

    if (isEditMode) {
      payload.status = statusSelectEl.value;
      payload.offShelfReason = offShelfReasonInputEl.value.trim();
    }

    submitBtnEl.disabled = true;
    submitBtnEl.textContent = isEditMode ? "正在保存..." : "正在发布...";

    try {
      const res = isEditMode
        ? await window.CampusApi.updateProduct(editId, payload)
        : await window.CampusApi.createProduct(payload);

      const targetId = (res.data && res.data.id) || editId;
      window.location.href = `detail.html?id=${encodeURIComponent(targetId)}`;
    } catch (err) {
      showAlert(pageAlertEl, err.message, "error");
      submitBtnEl.disabled = false;
      submitBtnEl.textContent = isEditMode ? "保存修改" : "确认发布";
    }
  });

  init();
})();
