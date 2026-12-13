/**
 * 购买意向管理页逻辑：
 * - “我发起的”标签：查看进度，支持买家取消 PENDING/ACCEPTED 意向
 * - “我收到的”标签：卖家查看买家留言与联系方式，支持同意预订、拒绝或标记交易完成
 */
(function () {
  const {
    escapeHtml,
    formatStatus,
    formatIntentStatus,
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
  const resultCountEl = document.getElementById("resultCount");
  const intentListEl = document.getElementById("intentList");
  const tabBtns = document.querySelectorAll(".tab-btn");

  const params = new URLSearchParams(window.location.search);
  let activeTab = params.get("tab") === "received" ? "received" : "sent";
  let currentUser = null;

  async function init() {
    updateHealthBadge(healthBadgeEl);
    currentUser = await syncAuthSession(authNavEl);
    updateTabUi();

    if (!currentUser) {
      resultCountEl.textContent = "";
      showAlert(pageAlertEl, "请先登录后再查看或处理购买意向", "info");
      intentListEl.innerHTML = `
        <div class="empty-state">
          <p style="margin-bottom: 12px;">当前未登录</p>
          <a class="btn btn-primary btn-sm" href="${buildLoginUrl()}">前往登录</a>
        </div>`;
      return;
    }

    await loadIntents();
  }

  function updateTabUi() {
    for (const btn of tabBtns) {
      btn.classList.toggle("active", btn.dataset.tab === activeTab);
    }
  }

  async function loadIntents() {
    hideAlert(pageAlertEl);
    resultCountEl.textContent = "加载中...";

    try {
      const res = activeTab === "received"
        ? await window.CampusApi.listReceivedIntents()
        : await window.CampusApi.listSentIntents();
      const list = res.data || [];
      resultCountEl.textContent = `共 ${list.length} 条记录`;
      renderList(list);
    } catch (err) {
      resultCountEl.textContent = "加载失败";
      showAlert(pageAlertEl, err.message, "error");
    }
  }

  function renderList(list) {
    if (list.length === 0) {
      intentListEl.innerHTML = `
        <div class="empty-state">
          <p style="margin-bottom:10px;">${activeTab === "received" ? "暂未收到任何购买意向" : "你还没有发起过购买意向"}</p>
          <a class="btn btn-primary btn-sm" href="../index.html">去浏览商品</a>
        </div>`;
      return;
    }

    intentListEl.innerHTML = list
      .map((item) => {
        const statusCode = item.status || "PENDING";
        const counterpartLine = activeTab === "received"
          ? `<span>买家：${escapeHtml(item.buyerNickname || "用户 #" + item.buyerId)}</span>
             <span>买家联系方式：${escapeHtml(item.buyerContact || "未填写")}</span>`
          : `<span>卖家：${escapeHtml(item.sellerNickname || "用户 #" + item.sellerId)}</span>
             <span>卖家联系方式：${escapeHtml(item.sellerContact || "未填写")}</span>`;

        const actionButtons = buildActionButtons(item);

        return `
          <div class="intent-card">
            <div class="intent-info">
              <a class="intent-title" href="detail.html?id=${encodeURIComponent(item.productId)}">
                ${escapeHtml(item.productTitle || "商品 #" + item.productId)}
              </a>
              <div class="intent-meta">
                <span>原价：¥${formatPrice(item.productPrice)}</span>
                <span><strong>意向出价：¥${formatPrice(item.offerPrice)}</strong></span>
                <span>商品当前状态：${escapeHtml(formatStatus(item.productStatus))}</span>
                <span>交易地点：${escapeHtml(item.campusLocation || "校内面议")}</span>
              </div>
              <div class="intent-meta">
                ${counterpartLine}
                <span>发起时间：${escapeHtml(item.createdAt || "-")}</span>
              </div>
              ${
                item.message
                  ? `<div style="margin-top:6px; font-size:0.9rem; color:#374151;">留言：${escapeHtml(item.message)}</div>`
                  : ""
              }
            </div>
            <div class="intent-actions">
              <span class="status-badge intent-status-${escapeHtml(statusCode)}">${escapeHtml(formatIntentStatus(statusCode))}</span>
              <div style="display:flex; gap:8px; flex-wrap:wrap; justify-content:flex-end;">
                ${actionButtons}
              </div>
            </div>
          </div>`;
      })
      .join("");

    for (const btn of intentListEl.querySelectorAll(".intent-action-btn")) {
      btn.addEventListener("click", async () => {
        const id = btn.dataset.id;
        const nextStatus = btn.dataset.status;
        const confirmText = btn.dataset.confirm;
        if (confirmText && !window.confirm(confirmText)) {
          return;
        }
        try {
          await window.CampusApi.updateIntentStatus(id, nextStatus);
          showAlert(pageAlertEl, `操作成功，意向状态已更新为「${formatIntentStatus(nextStatus)}」`, "success");
          await loadIntents();
        } catch (err) {
          showAlert(pageAlertEl, err.message, "error");
        }
      });
    }
  }

  function buildActionButtons(item) {
    const status = item.status;
    if (activeTab === "sent") {
      if (status === "PENDING" || status === "ACCEPTED") {
        return `<button type="button" class="btn btn-danger btn-sm intent-action-btn" data-id="${escapeHtml(item.id)}" data-status="CANCELLED" data-confirm="确定取消这条购买意向吗？">取消意向</button>`;
      }
      return "";
    }

    if (status === "PENDING") {
      return `
        <button type="button" class="btn btn-primary btn-sm intent-action-btn" data-id="${escapeHtml(item.id)}" data-status="ACCEPTED" data-confirm="同意后商品将自动改为“已预订”，确认同意吗？">同意预订</button>
        <button type="button" class="btn btn-danger btn-sm intent-action-btn" data-id="${escapeHtml(item.id)}" data-status="REJECTED" data-confirm="确定拒绝该购买意向吗？">拒绝</button>`;
    }
    if (status === "ACCEPTED") {
      return `<button type="button" class="btn btn-primary btn-sm intent-action-btn" data-id="${escapeHtml(item.id)}" data-status="COMPLETED" data-confirm="确认线下已完成交易？商品状态将同步变为“已售出”。">标记已成交</button>`;
    }
    return "";
  }

  for (const btn of tabBtns) {
    btn.addEventListener("click", () => {
      if (!currentUser) return;
      activeTab = btn.dataset.tab;
      updateTabUi();
      loadIntents();
    });
  }

  init();
})();
