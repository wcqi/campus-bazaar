/**
 * 商品详情页逻辑：
 * - 展示详情与卖家联系方式
 * - 支持登录用户收藏 / 取消收藏
 * - 支持非卖家对“在售”商品发起购买意向
 * - 卖家本人可编辑、改状态、删除商品，管理员可执行违规下架/恢复在售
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
    isOwnerOrAdmin,
    buildLoginUrl,
    buildCategoryMap,
    renderMediaHtml,
  } = window.CampusCommon;

  const healthBadgeEl = document.getElementById("healthBadge");
  const authNavEl = document.getElementById("authNav");
  const pageAlertEl = document.getElementById("pageAlert");
  const detailContainerEl = document.getElementById("detailContainer");

  const params = new URLSearchParams(window.location.search);
  const productId = params.get("id");
  let categoryMap = new Map();
  let currentUser = null;
  let isFavorited = false;

  async function init() {
    updateHealthBadge(healthBadgeEl);
    currentUser = await syncAuthSession(authNavEl);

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
      // 分类加载失败时不阻塞详情展示
    }
  }

  async function loadDetail() {
    hideAlert(pageAlertEl);
    try {
      const res = await window.CampusApi.getProduct(productId);
      const product = res.data;

      if (currentUser) {
        try {
          const favRes = await window.CampusApi.checkFavorite(productId);
          isFavorited = Boolean(favRes.data && favRes.data.favorited);
        } catch (err) {
          isFavorited = false;
        }
      } else {
        isFavorited = false;
      }

      renderDetail(product);
    } catch (err) {
      detailContainerEl.className = "empty-state";
      detailContainerEl.innerHTML = `<p>未能加载该商品详情</p><a class="btn btn-secondary btn-sm" href="../index.html">返回首页</a>`;
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  function renderDetail(product) {
    const categoryName = categoryMap.get(Number(product.categoryId)) || `分类 #${product.categoryId}`;
    const statusCode = product.status || "ON_SALE";
    const isSeller = Boolean(currentUser && Number(product.sellerId) === Number(currentUser.id));
    const isAdmin = Boolean(currentUser && currentUser.role === "ADMIN");
    const canManage = isOwnerOrAdmin(product, currentUser);

    document.title = `${product.title} - 拾物集市`;
    detailContainerEl.className = "detail-layout";

    const favoriteBtnHtml = currentUser
      ? `<button type="button" id="favoriteBtn" class="btn btn-fav ${isFavorited ? "active" : ""}">
           ${isFavorited ? "★ 已收藏（点击取消）" : "☆ 收藏商品"}
         </button>`
      : `<a class="btn btn-fav" href="${buildLoginUrl()}">☆ 登录后可收藏</a>`;

    const buyerIntentHtml = !currentUser
      ? `
        <div class="intent-box">
          <h3>想要这件商品？</h3>
          <p style="margin:0; color:var(--text-muted); font-size:0.92rem;">
            请先 <a href="${buildLoginUrl()}" style="color:var(--primary); text-decoration:underline;">登录账号</a> 后即可向卖家发起购买意向。
          </p>
        </div>`
      : !isSeller && statusCode === "ON_SALE"
      ? `
        <div class="intent-box">
          <h3>向卖家发起购买意向</h3>
          <form id="intentForm">
            <div class="form-grid">
              <div class="form-field">
                <label for="offerPriceInput">意向出价（元）</label>
                <input id="offerPriceInput" type="number" step="0.01" min="0.01" value="${escapeHtml(formatPrice(product.price))}" required />
              </div>
              <div class="form-field">
                <label for="buyerContactInput">你的联系方式</label>
                <input id="buyerContactInput" type="text" maxlength="100" value="${escapeHtml(currentUser.contact || "")}" placeholder="微信/QQ/手机号，方便卖家联系你" />
              </div>
            </div>
            <div class="form-field">
              <label for="intentMessageInput">给卖家的留言</label>
              <input id="intentMessageInput" type="text" maxlength="255" placeholder="例如：请问明天下午图书馆门口方便看货吗？" />
            </div>
            <button type="submit" id="intentSubmitBtn" class="btn btn-primary">发送购买意向</button>
          </form>
        </div>`
      : !isSeller
      ? `
        <div class="intent-box">
          <p style="margin:0; color:var(--text-muted); font-size:0.92rem;">
            当前商品状态为「${escapeHtml(formatStatus(statusCode))}」，暂不可发起新的购买意向。<a href="intents.html" style="color:var(--primary); text-decoration:underline;">查看我的购买意向</a>
          </p>
        </div>`
      : `
        <div class="intent-box">
          <p style="margin:0; color:var(--text-muted); font-size:0.92rem;">
            这是你发布的商品，可前往 <a href="intents.html?tab=received" style="color:var(--primary); text-decoration:underline;">购买意向管理</a> 处理买家预订请求。
          </p>
        </div>`;

    const manageHtml = canManage
      ? `
        <div class="action-group">
          ${favoriteBtnHtml}
          <a class="btn btn-primary" href="publish.html?id=${encodeURIComponent(product.id)}">编辑商品</a>
          <button type="button" id="deleteBtn" class="btn btn-danger">删除商品</button>
          ${
            isAdmin && statusCode !== "OFF_SHELF"
              ? `<button type="button" id="adminOffShelfBtn" class="btn btn-danger">管理员违规下架</button>`
              : ""
          }
          ${
            isAdmin && statusCode === "OFF_SHELF"
              ? `<button type="button" id="adminRestoreBtn" class="btn btn-secondary">管理员恢复在售</button>`
              : ""
          }
        </div>

        <div class="status-switcher">
          <span style="font-size:0.86rem; color:var(--text-muted); align-self:center;">快捷改状态：</span>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="ON_SALE">设为在售</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="RESERVED">设为已预订</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="SOLD">设为已售出</button>
          <button type="button" class="btn btn-secondary btn-sm status-btn" data-status="OFF_SHELF">下架商品</button>
        </div>`
      : `
        <div class="action-group">
          ${favoriteBtnHtml}
        </div>`;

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
            <span class="label">卖家昵称</span>
            <strong>${escapeHtml(product.sellerNickname || "用户 #" + product.sellerId)}</strong>
          </div>
          <div>
            <span class="label">卖家联系方式</span>
            <strong>${escapeHtml(product.sellerContact || "暂未留联系方式")}</strong>
          </div>
          <div>
            <span class="label">发布时间</span>
            <strong>${escapeHtml(product.createdAt || "-")}</strong>
          </div>
          <div>
            <span class="label">最后更新</span>
            <strong>${escapeHtml(product.updatedAt || "-")}</strong>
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

        ${manageHtml}
        ${buyerIntentHtml}
      </div>`;

    bindEvents(product, canManage);
  }

  function bindEvents(product, canManage) {
    const favoriteBtn = document.getElementById("favoriteBtn");
    if (favoriteBtn) {
      favoriteBtn.addEventListener("click", async () => {
        try {
          if (isFavorited) {
            await window.CampusApi.removeFavorite(product.id);
            isFavorited = false;
            favoriteBtn.classList.remove("active");
            favoriteBtn.textContent = "☆ 收藏商品";
            showAlert(pageAlertEl, "已取消收藏该商品", "info");
          } else {
            await window.CampusApi.addFavorite(product.id);
            isFavorited = true;
            favoriteBtn.classList.add("active");
            favoriteBtn.textContent = "★ 已收藏（点击取消）";
            showAlert(pageAlertEl, "已加入我的收藏", "success");
          }
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
        }
      });
    }

    const intentForm = document.getElementById("intentForm");
    if (intentForm) {
      intentForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const offerPrice = Number(document.getElementById("offerPriceInput").value);
        const buyerContact = document.getElementById("buyerContactInput").value.trim();
        const message = document.getElementById("intentMessageInput").value.trim();
        const submitBtn = document.getElementById("intentSubmitBtn");

        if (!Number.isFinite(offerPrice) || offerPrice <= 0) {
          showAlert(pageAlertEl, "请输入大于 0 的意向出价", "error");
          return;
        }

        submitBtn.disabled = true;
        submitBtn.textContent = "正在发送...";
        try {
          await window.CampusApi.createIntent({
            productId: product.id,
            offerPrice,
            buyerContact,
            message,
          });
          showAlert(pageAlertEl, "购买意向已发送给卖家！你可以前往顶部「购买意向」查看进展。", "success");
          submitBtn.textContent = "已发送购买意向";
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
          submitBtn.disabled = false;
          submitBtn.textContent = "发送购买意向";
        }
      });
    }

    if (!canManage) {
      return;
    }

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
    if (deleteBtn) {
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

    const adminOffShelfBtn = document.getElementById("adminOffShelfBtn");
    if (adminOffShelfBtn) {
      adminOffShelfBtn.addEventListener("click", async () => {
        const reason = window.prompt("请输入违规下架原因（必填）：", "违反校园交易规范");
        if (reason === null) {
          return;
        }
        if (!reason.trim()) {
          showAlert(pageAlertEl, "违规下架必须填写原因", "error");
          return;
        }
        try {
          await window.CampusApi.adminOffShelfProduct(product.id, reason.trim());
          showAlert(pageAlertEl, "已执行管理员违规下架", "success");
          await loadDetail();
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
        }
      });
    }

    const adminRestoreBtn = document.getElementById("adminRestoreBtn");
    if (adminRestoreBtn) {
      adminRestoreBtn.addEventListener("click", async () => {
        try {
          await window.CampusApi.adminRestoreProduct(product.id);
          showAlert(pageAlertEl, "已将商品恢复为在售状态", "success");
          await loadDetail();
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
        }
      });
    }
  }

  init();
})();
