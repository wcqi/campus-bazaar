/**
 * 商品详情页逻辑：展示详情、切换商品状态、跳转编辑、删除商品。
 */
(function () {
  const { escapeHtml, formatStatus, formatPrice, showAlert, hideAlert, updateHealthBadge, buildCategoryMap, renderMediaHtml } =
    window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const pageAlertEl = document.getElementById("pageAlert");
  const detailContainerEl = document.getElementById("detailContainer");

  const params = new URLSearchParams(window.location.search);
  const productId = params.get("id");
  let categoryMap = new Map();

  async function init() {
    updateHealthBadge(healthBadgeEl);

    if (!productId || !/^\d+$/.test(productId)) {
      detailContainerEl.innerHTML = `<p>商品 ID 无效，请返回首页重新选择。</p>`;
      showAlert(pageAlertEl, "缺少有效的商品 ID 参数（?id=...）", "error");
      return;
    }

    await loadCategories();
    await loadDetail();
  }

  async function loadCategories() {
    try {
      const res = await window.CampusApi.listCategories();
      categoryMap = buildCategoryMap(res.data || []);
    } catch (err) {
      // 分类加载失败时不阻塞详情主体展示，回退显示分类编号
    }
  }

  async function loadDetail() {
    hideAlert(pageAlertEl);
    try {
      const res = await window.CampusApi.getProduct(productId);
      renderDetail(res.data);
    } catch (err) {
      detailContainerEl.className = "empty-state";
      detailContainerEl.innerHTML = `<p>未能加载该商品详情</p><a class="btn btn-secondary btn-sm" href="../index.html">返回首页</a>`;
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  function renderDetail(product) {
    const categoryName = categoryMap.get(Number(product.categoryId)) || `分类 #${product.categoryId}`;
    const statusCode = product.status || "ON_SALE";

    document.title = `${product.title} - 拾物集市`;
    detailContainerEl.className = "detail-layout";
    detailContainerEl.innerHTML = `
      <div class="detail-media">
        ${renderMediaHtml(product.imageUrl, product.title, categoryName)}
      </div>
      <div>
        <div class="detail-header">
          <h1>${escapeHtml(product.title)}</h1>
          <span class="status-badge status-${escapeHtml(statusCode)}">${escapeHtml(formatStatus(statusCode))}</span>
        </div>

        <div class="detail-price">¥${formatPrice(product.price)}</div>

        <div class="detail-specs">
          <div>
            <span class="label">所属分类</span>
            <strong>${escapeHtml(categoryName)}</strong>
          </div>
          <div>
            <span class="label">交易地点</span>
            <strong>${escapeHtml(product.campusLocation || "校内面议")}</strong>
          </div>
          <div>
            <span class="label">卖家 ID（第 5 阶段接入昵称）</span>
            <strong>用户 #${escapeHtml(product.sellerId)}</strong>
          </div>
          <div>
            <span class="label">发布时间</span>
            <strong>${escapeHtml(product.createdAt || "-")}</strong>
          </div>
        </div>

        ${
          product.offShelfReason
            ? `<div class="alert alert-info">下架说明：${escapeHtml(product.offShelfReason)}</div>`
            : ""
        }

        <div class="detail-desc">
          <h3>商品详情描述</h3>
          <p>${escapeHtml(product.description || "卖家暂未填写更多描述。")}</p>
        </div>

        <div class="action-group">
          <a class="btn btn-primary" href="publish.html?id=${encodeURIComponent(product.id)}">编辑商品</a>
          <button type="button" id="deleteBtn" class="btn btn-danger">删除商品</button>
        </div>

        <div class="status-switcher">
          <span style="font-size:0.86rem; color:var(--text-muted); align-self:center;">快捷改状态：</span>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="ON_SALE">设为在售</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="RESERVED">设为已预订</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="SOLD">设为已售出</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="OFF_SHELF">下架商品</button>
        </div>
      </div>`;

    bindActions(product);
  }

  function bindActions(product) {
    for (const btn of detailContainerEl.querySelectorAll(".status-btn")) {
      btn.addEventListener("click", async () => {
        const targetStatus = btn.dataset.status;
        if (targetStatus === product.status) {
          showAlert(pageAlertEl, `当前商品已经是「${formatStatus(targetStatus)}」状态`, "info");
          return;
        }
        const body = { status: targetStatus };
        if (targetStatus === "OFF_SHELF") {
          const reason = window.prompt("请输入下架原因（可留空）：", product.offShelfReason || "已自主下架");
          if (reason === null) {
            return;
          }
          body.offShelfReason = reason.trim();
        } else {
          body.offShelfReason = "";
        }

        try {
          await window.CampusApi.updateProduct(product.id, body);
          showAlert(pageAlertEl, `商品状态已更新为「${formatStatus(targetStatus)}」`, "success");
          await loadDetail();
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
        }
      });
    }

    const deleteBtn = document.getElementById("deleteBtn");
    deleteBtn.addEventListener("click", async () => {
      if (!window.confirm("确定要删除这件商品吗？删除后不可恢复。")) {
        return;
      }
      try {
        await window.CampusApi.deleteProduct(product.id);
        window.location.href = "../index.html";
      } catch (err) {
        showAlert(pageAlertEl, err.message, "error");
      }
    });
  }

  init();
})();
