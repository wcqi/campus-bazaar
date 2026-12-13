# 拾物集市（CampusBazaar）数据库设计文档

- **数据库名**：`campus_bazaar`
- **字符集与排序规则**：`utf8mb4` / `utf8mb4_unicode_ci`
- **存储引擎**：InnoDB（支持事务与外键约束）
- **建表脚本**：[database/schema.sql](../database/schema.sql)

---

## 1. 表关系概览（ER 图）

```mermaid
erDiagram
    users ||--o{ products : "发布 (seller_id)"
    categories ||--o{ products : "归类 (category_id)"
    users ||--o{ favorites : "收藏 (user_id)"
    products ||--o{ favorites : "被收藏 (product_id)"
    users ||--o{ purchase_intents : "发起意向 (buyer_id)"
    products ||--o{ purchase_intents : "收到意向 (product_id)"
```

---

## 2. 数据表结构明细

### 2.1 用户表（`users`）

| 字段名 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | 用户主键 ID |
| `username` | `VARCHAR(50)` | `NOT NULL, UNIQUE` | 登录用户名 |
| `password_hash` | `VARCHAR(128)` | `NOT NULL` | SHA-256 密码哈希（不存明文） |
| `nickname` | `VARCHAR(50)` | `NOT NULL` | 页面展示昵称 |
| `student_id` | `VARCHAR(30)` | `NULL` | 学号（选填） |
| `contact` | `VARCHAR(100)` | `NULL` | 联系方式（微信/QQ/手机号） |
| `role` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'USER'` | 角色：`USER` 或 `ADMIN` |
| `status` | `TINYINT` | `NOT NULL, DEFAULT 1` | 账号状态：`1` 正常，`0` 禁用 |
| `created_at` | `DATETIME` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | 注册时间 |
| `updated_at` | `DATETIME` | `NOT NULL, ON UPDATE CURRENT_TIMESTAMP` | 更新时间 |

---

### 2.2 商品分类表（`categories`）

| 字段名 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | 分类主键 ID |
| `name` | `VARCHAR(50)` | `NOT NULL, UNIQUE` | 分类名称 |
| `sort_order` | `INT` | `NOT NULL, DEFAULT 0` | 排序权重，越小越靠前 |
| `created_at` | `DATETIME` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | 创建时间 |

---

### 2.3 商品表（`products`）

| 字段名 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | 商品主键 ID |
| `seller_id` | `BIGINT` | `NOT NULL, FK -> users.id` | 卖家用户 ID |
| `category_id` | `BIGINT` | `NOT NULL, FK -> categories.id` | 分类 ID |
| `title` | `VARCHAR(100)` | `NOT NULL, KEY` | 商品标题 |
| `description` | `TEXT` | `NULL` | 商品详细描述 |
| `price` | `DECIMAL(10, 2)` | `NOT NULL` | 售价（元） |
| `campus_location` | `VARCHAR(100)` | `NULL` | 校内交易地点 |
| `image_url` | `VARCHAR(255)` | `NULL` | 商品图片链接 |
| `status` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'ON_SALE'` | 状态：`ON_SALE` / `RESERVED` / `SOLD` / `OFF_SHELF` |
| `off_shelf_reason` | `VARCHAR(255)` | `NULL` | 下架原因（管理员或卖家填写） |
| `created_at` | `DATETIME` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | 发布时间 |
| `updated_at` | `DATETIME` | `NOT NULL, ON UPDATE CURRENT_TIMESTAMP` | 更新时间 |

索引：`idx_products_category_status (category_id, status)`、`idx_products_seller (seller_id)`、`idx_products_title (title)`。

---

### 2.4 商品收藏表（`favorites`）

| 字段名 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | 收藏记录 ID |
| `user_id` | `BIGINT` | `NOT NULL, FK -> users.id` | 收藏人用户 ID |
| `product_id` | `BIGINT` | `NOT NULL, FK -> products.id` | 被收藏商品 ID |
| `created_at` | `DATETIME` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | 收藏时间 |

唯一索引：`uk_favorites_user_product (user_id, product_id)`，防止同一用户重复收藏同一商品。

---

### 2.5 购买意向表（`purchase_intents`）

| 字段名 | 类型 | 约束 | 说明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PK, AUTO_INCREMENT` | 购买意向 ID |
| `product_id` | `BIGINT` | `NOT NULL, FK -> products.id` | 商品 ID |
| `buyer_id` | `BIGINT` | `NOT NULL, FK -> users.id` | 买家用户 ID |
| `offer_price` | `DECIMAL(10, 2)` | `NOT NULL` | 意向出价（元） |
| `message` | `VARCHAR(255)` | `NULL` | 买家给卖家的留言 |
| `buyer_contact` | `VARCHAR(100)` | `NULL` | 买家联系方式 |
| `status` | `VARCHAR(20)` | `NOT NULL, DEFAULT 'PENDING'` | 状态：`PENDING` / `ACCEPTED` / `REJECTED` / `CANCELLED` / `COMPLETED` |
| `created_at` | `DATETIME` | `NOT NULL, DEFAULT CURRENT_TIMESTAMP` | 发起时间 |
| `updated_at` | `DATETIME` | `NOT NULL, ON UPDATE CURRENT_TIMESTAMP` | 更新时间 |

---

## 3. 事务与外键约束说明

1. **删除商品与下架替代**：`favorites` 与 `purchase_intents` 均通过外键关联 `products.id`。如果某件商品已有收藏或购买意向记录，直接执行物理删除会被 MySQL 外键拦截，后端返回 HTTP `409` 并提示改为下架（`OFF_SHELF`）。
2. **购买意向与商品状态事务同步**：在 `PurchaseIntentService.updateStatus` 中，通过关闭 JDBC `autoCommit` 在同一事务中同步更新 `purchase_intents.status` 和 `products.status`（同意预订 → `RESERVED`；买家取消已同意意向 → 恢复 `ON_SALE`；卖家标记成交 → `SOLD`），避免数据不一致。
3. **内置初始测试账号**（明文密码均为 `123456`）：
   - `admin`（角色 `ADMIN`，管理员）
   - `zhangsan`（角色 `USER`，普通用户）
   - `lisi`（角色 `USER`，普通用户）
