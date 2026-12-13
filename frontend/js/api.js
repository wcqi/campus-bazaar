/**
 * 后端 HTTP 接口调用封装（使用原生 fetch API）。
 * 统一管理本地登录 Token（localStorage）与 Authorization 请求头。
 */
(function (global) {
  const DEV_STATIC_PORTS = new Set(["5500", "5501", "5173", "3000"]);
  const TOKEN_KEY = "campusbazaar_token";
  const USER_KEY = "campusbazaar_user";

  function resolveApiBase() {
    const customBase = global.localStorage.getItem("campusbazaar_api_base");
    if (customBase && customBase.trim()) {
      return customBase.trim().replace(/\/$/, "");
    }
    if (global.location.protocol === "http:" || global.location.protocol === "https:") {
      if (DEV_STATIC_PORTS.has(global.location.port)) {
        return `${global.location.protocol}//${global.location.hostname}:8080/api`;
      }
      return "/api";
    }
    return "http://localhost:8080/api";
  }

  const API_BASE = resolveApiBase();

  function getToken() {
    return global.localStorage.getItem(TOKEN_KEY) || "";
  }

  function getCurrentUser() {
    const raw = global.localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw);
    } catch (e) {
      global.localStorage.removeItem(USER_KEY);
      return null;
    }
  }

  function saveSession(token, user) {
    if (token) {
      global.localStorage.setItem(TOKEN_KEY, token);
    }
    if (user) {
      global.localStorage.setItem(USER_KEY, JSON.stringify(user));
    }
  }

  function clearSession() {
    global.localStorage.removeItem(TOKEN_KEY);
    global.localStorage.removeItem(USER_KEY);
  }

  /** 统一发送请求，自动携带 Bearer Token，并解析后端返回的 JSON。 */
  async function request(path, options = {}) {
    const token = getToken();
    const headers = {
      ...(options.body ? { "Content-Type": "application/json; charset=UTF-8" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers || {}),
    };

    const config = {
      method: options.method || "GET",
      headers,
      body: options.body ? JSON.stringify(options.body) : undefined,
    };

    let response;
    try {
      response = await fetch(`${API_BASE}${path}`, config);
    } catch (networkErr) {
      throw new Error(`无法连接后端服务（${API_BASE}），请确认已启动 Java 后端 Main.java`);
    }

    let payload = null;
    try {
      payload = await response.json();
    } catch (parseErr) {
      throw new Error(`后端响应格式异常（HTTP ${response.status}）`);
    }

    if (response.status === 401 && !options.skipAuthReset) {
      clearSession();
    }

    if (!response.ok || !payload.success) {
      const error = new Error(payload.message || `请求失败（HTTP ${response.status}）`);
      error.status = response.status;
      throw error;
    }
    return payload;
  }

  global.CampusApi = {
    API_BASE,
    getToken,
    getCurrentUser,
    saveSession,
    clearSession,

    /** 检查后端服务与数据库状态。 */
    checkHealth() {
      return request("/health");
    },

    /** 用户注册。 */
    async register(registerData) {
      const res = await request("/auth/register", {
        method: "POST",
        body: registerData,
        skipAuthReset: true,
      });
      if (res.data && res.data.token) {
        saveSession(res.data.token, res.data.user);
      }
      return res;
    },

    /** 用户登录。 */
    async login(loginData) {
      const res = await request("/auth/login", {
        method: "POST",
        body: loginData,
        skipAuthReset: true,
      });
      if (res.data && res.data.token) {
        saveSession(res.data.token, res.data.user);
      }
      return res;
    },

    /** 退出登录并清理本地凭证。 */
    async logout() {
      try {
        if (getToken()) {
          await request("/auth/logout", { method: "POST", skipAuthReset: true });
        }
      } finally {
        clearSession();
      }
    },

    /** 校验当前 Token 并获取最新用户信息。 */
    async getMe() {
      const res = await request("/auth/me");
      if (res.data) {
        saveSession(getToken(), res.data);
      }
      return res;
    },

    /** 获取全部分类。 */
    listCategories() {
      return request("/categories");
    },

    /** 按关键词、分类、状态、卖家 ID 查询商品列表。 */
    listProducts(filters = {}) {
      const params = new URLSearchParams();
      if (filters.title && filters.title.trim()) {
        params.set("title", filters.title.trim());
      }
      if (filters.categoryId) {
        params.set("categoryId", String(filters.categoryId));
      }
      if (filters.status && filters.status.trim()) {
        params.set("status", filters.status.trim());
      }
      if (filters.sellerId) {
        params.set("sellerId", String(filters.sellerId));
      }
      const query = params.toString();
      return request(query ? `/products?${query}` : "/products");
    },

    /** 获取单个商品详情。 */
    getProduct(id) {
      return request(`/products/${encodeURIComponent(id)}`);
    },

    /** 发布新商品（需要已登录）。 */
    createProduct(productData) {
      return request("/products", { method: "POST", body: productData });
    },

    /** 修改商品信息或商品状态（仅卖家本人或管理员）。 */
    updateProduct(id, productData) {
      return request(`/products/${encodeURIComponent(id)}`, { method: "PUT", body: productData });
    },

    /** 删除商品（仅卖家本人或管理员）。 */
    deleteProduct(id) {
      return request(`/products/${encodeURIComponent(id)}`, { method: "DELETE" });
    },

    /** 查询当前用户收藏的所有商品。 */
    listFavorites() {
      return request("/favorites");
    },

    /** 检查当前用户是否已收藏某商品。 */
    checkFavorite(productId) {
      return request(`/favorites/${encodeURIComponent(productId)}`);
    },

    /** 收藏商品。 */
    addFavorite(productId) {
      return request(`/favorites/${encodeURIComponent(productId)}`, { method: "POST" });
    },

    /** 取消收藏商品。 */
    removeFavorite(productId) {
      return request(`/favorites/${encodeURIComponent(productId)}`, { method: "DELETE" });
    },

    /** 查询我发起的购买意向。 */
    listSentIntents() {
      return request("/intents?type=sent");
    },

    /** 查询我收到的购买意向。 */
    listReceivedIntents() {
      return request("/intents?type=received");
    },

    /** 查询指定商品的购买意向。 */
    listProductIntents(productId) {
      return request(`/intents?productId=${encodeURIComponent(productId)}`);
    },

    /** 发起购买意向。 */
    createIntent(intentData) {
      return request("/intents", { method: "POST", body: intentData });
    },

    /** 更新购买意向状态（ACCEPTED / REJECTED / CANCELLED / COMPLETED）。 */
    updateIntentStatus(intentId, status) {
      return request(`/intents/${encodeURIComponent(intentId)}/status`, {
        method: "PUT",
        body: { status },
      });
    },

    /** 管理员新增分类。 */
    createCategory(categoryData) {
      return request("/categories", { method: "POST", body: categoryData });
    },

    /** 管理员编辑分类。 */
    updateCategory(id, categoryData) {
      return request(`/categories/${encodeURIComponent(id)}`, { method: "PUT", body: categoryData });
    },

    /** 管理员删除分类。 */
    deleteCategory(id) {
      return request(`/categories/${encodeURIComponent(id)}`, { method: "DELETE" });
    },

    /** 管理员违规下架商品。 */
    adminOffShelfProduct(productId, reason) {
      return request(`/admin/products/${encodeURIComponent(productId)}/off-shelf`, {
        method: "POST",
        body: { reason },
      });
    },

    /** 管理员恢复商品在售。 */
    adminRestoreProduct(productId) {
      return request(`/admin/products/${encodeURIComponent(productId)}/restore`, {
        method: "POST",
      });
    },
  };
})(window);
