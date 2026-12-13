# 拾物集市（CampusBazaar）后端 HTTP 接口文档

- **服务默认地址**：`http://localhost:8080`（可通过环境变量 `SERVER_PORT` 修改）
- **数据格式**：请求体与响应体统一为 `application/json; charset=UTF-8`
- **认证方式**：需要登录的接口在请求头携带 `Authorization: Bearer <token>`

---

## 1. 统一响应格式与常见状态码

```json
{
  "success": true,
  "code": 200,
  "message": "操作描述信息",
  "data": {}
}
```

| HTTP 状态码 | 含义 | 典型场景 |
| :--- | :--- | :--- |
| `200` | 成功 | 查询、修改、删除成功 |
| `201` | 创建成功 | 注册成功、发布商品、新增分类、发起购买意向 |
| `400` | 参数错误 | 缺少必填字段、JSON 格式错误、价格不合法、下架原因为空 |
| `401` | 未认证 | 未登录或 Token 已过期 |
| `403` | 无权限 | 普通用户访问管理员接口、操作他人发布的商品或意向 |
| `404` | 资源不存在 | 商品、分类或意向 ID 不存在 |
| `405` | 方法不支持 | 对接口使用了错误的 HTTP Method |
| `409` | 状态/数据冲突 | 用户名重复、重复发起购买意向、被外键引用的商品/分类直接删除 |
| `500` | 服务器异常 | 数据库连接失败或未知 SQL 错误 |

---

## 2. 系统健康检查

### `GET /api/health`
- **权限**：公开
- **用途**：检查 HTTP 服务与 MySQL 数据库连接状态。
- **响应示例**：
```json
{
  "success": true,
  "code": 200,
  "message": "服务运行正常",
  "data": {
    "service": "CampusBazaar",
    "database": "UP",
    "time": "2026-12-13 15:30:00"
  }
}
```

---

## 3. 用户认证接口（`AuthHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `POST /api/auth/register` | 公开 | 注册普通用户（固定 `role=USER`），成功后返回 `{token, user}` |
| `POST /api/auth/login` | 公开 | 登录校验（`username`、`password`），返回 `{token, user}` |
| `POST /api/auth/logout` | 公开/携带 Token | 清除当前 Token 会话 |
| `GET /api/auth/me` | 需登录 | 获取当前登录用户信息（不含 `passwordHash`） |

**注册请求示例**（`POST /api/auth/register`）：
```json
{
  "username": "wangwu",
  "password": "myPassword123",
  "nickname": "王五同学",
  "studentId": "20240103",
  "contact": "wechat:wangwu_24"
}
```

---

## 4. 商品接口（`ProductHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `GET /api/products` | 公开 | 列表与搜索，支持查询参数 `title`、`categoryId`、`status`、`sellerId` |
| `GET /api/products/{id}` | 公开 | 查看商品详情（包含联表查询的 `sellerNickname`、`sellerContact`） |
| `POST /api/products` | 需登录 | 发布新商品，后端强制将 `sellerId` 绑定为当前登录用户 |
| `PUT /api/products/{id}` | 卖家本人或管理员 | 更新商品信息（支持部分字段更新）或状态（`ON_SALE`/`RESERVED`/`SOLD`/`OFF_SHELF`） |
| `DELETE /api/products/{id}` | 卖家本人或管理员 | 删除商品（若已被收藏或存在意向，返回 `409` 提示改为下架） |

**发布商品请求示例**（`POST /api/products`）：
```json
{
  "categoryId": 1,
  "title": "Java编程思想（第4版）",
  "description": "九成新，书脊完好",
  "price": 38.00,
  "campusLocation": "图书馆一楼大厅",
  "imageUrl": ""
}
```

---

## 5. 商品分类接口（`CategoryHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `GET /api/categories` | 公开 | 获取全部分类（按 `sort_order ASC, id ASC` 排序） |
| `POST /api/categories` | 仅管理员（`ADMIN`） | 新增分类，请求体 `{"name": "乐器文具", "sortOrder": 7}` |
| `PUT /api/categories/{id}` | 仅管理员（`ADMIN`） | 修改分类名称与排序权重 |
| `DELETE /api/categories/{id}` | 仅管理员（`ADMIN`） | 删除分类（若分类下已有商品返回 `409`） |

---

## 6. 商品收藏接口（`FavoriteHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `GET /api/favorites` | 需登录 | 查询当前用户收藏的商品列表 |
| `GET /api/favorites/{productId}` | 需登录 | 查询当前用户是否已收藏指定商品，返回 `{"productId": 1, "favorited": true}` |
| `POST /api/favorites/{productId}` | 需登录 | 收藏商品（幂等） |
| `DELETE /api/favorites/{productId}` | 需登录 | 取消收藏 |

---

## 7. 购买意向接口（`IntentHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `GET /api/intents?type=sent` | 需登录 | 查询我作为买家发起的购买意向 |
| `GET /api/intents?type=received` | 需登录 | 查询我作为卖家收到的购买意向 |
| `GET /api/intents?productId={id}` | 卖家本人或管理员 | 查询指定商品收到的全部购买意向 |
| `POST /api/intents` | 需登录（非卖家） | 对 `ON_SALE` 商品发起购买意向（字段：`productId`、`offerPrice`、`message`、`buyerContact`） |
| `PUT /api/intents/{id}/status` | 买家或卖家按流转权限 | 更新意向状态，请求体 `{"status": "ACCEPTED \| REJECTED \| CANCELLED \| COMPLETED"}` |

---

## 8. 管理员专用接口（`AdminHandler`）

| 方法与路径 | 权限 | 说明 |
| :--- | :--- | :--- |
| `POST /api/admin/products/{id}/off-shelf` | 仅管理员（`ADMIN`） | 违规下架商品，请求体 `{"reason": "违规原因"}`（`reason` 必填） |
| `POST /api/admin/products/{id}/restore` | 仅管理员（`ADMIN`） | 恢复商品为 `ON_SALE` 并清空下架原因 |
