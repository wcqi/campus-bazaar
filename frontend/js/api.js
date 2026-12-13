/**
 * 后端 HTTP 接口调用封装（使用原生 fetch API）。
 * 所有页面共用此文件，后续第 5、6 阶段新增用户、收藏、购买意向接口也集中放在这里。
 */
(function (global) {
  const DEV_STATIC_PORTS = new Set(["5500", "5501", "5173", "3000"]);

  function resolveApiBase() {
    // 1. 允许通过 localStorage 手动指定后端地址（例如自定义端口时）
    const customBase = global.localStorage.getItem("campusbazaar_api_base");
    if (customBase && customBase.trim()) {
      return customBase.trim().replace(/\/$/, "");
    }
    // 2. 通过后端 HttpServer 打开页面时直接走同源 /api；若是纯静态调试服务器则转到本地 8080
    if (global.location.protocol === "http:" || global.location.protocol === "https:") {
      if (DEV_STATIC_PORTS.has(global.location.port)) {
        return `${global.location.protocol}//${global.location.hostname}:8080/api`;
      }
      return "/api";
    }
    // 3. 直接用浏览器打开本地 HTML 文件（file://）时默认连 localhost:8080
    return "http://localhost:8080/api";
  }

  const API_BASE = resolveApiBase();

  /** 统一发送请求，解析后端返回的 {"success", "code", "message", "data"} JSON。 */
  async function request(path, options = {}) {
    const config = {
      method: options.method || "GET",
      headers: {
        ...(options.body ? { "Content-Type": "application/json; charset=UTF-8" } : {}),
        ...(options.headers || {}),
      },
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

    if (!response.ok || !payload.success) {
      throw new Error(payload.message || `请求失败（HTTP ${response.status}）`);
    }
    return payload;
  }

  global.CampusApi = {
    API_BASE,

    /** 检查后端服务与数据库状态。 */
    checkHealth() {
      return request("/health");
    },

    /** 获取全部分类。 */
    listCategories() {
      return request("/categories");
    },

    /** 按关键词、分类、状态查询商品列表。 */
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
      const query = params.toString();
      return request(query ? `/products?${query}` : "/products");
    },

    /** 获取单个商品详情。 */
    getProduct(id) {
      return request(`/products/${encodeURIComponent(id)}`);
    },

    /** 发布新商品。 */
    createProduct(productData) {
      return request("/products", { method: "POST", body: productData });
    },

    /** 修改商品信息或商品状态。 */
    updateProduct(id, productData) {
      return request(`/products/${encodeURIComponent(id)}`, { method: "PUT", body: productData });
    },

    /** 删除商品。 */
    deleteProduct(id) {
      return request(`/products/${encodeURIComponent(id)}`, { method: "DELETE" });
    },
  };
})(window);
