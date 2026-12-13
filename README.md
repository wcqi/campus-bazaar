# 拾物集市（CampusBazaar）

一个面向校园场景的二手闲置交易网站，使用纯 **Java SE + JDBC + MySQL + 原生 HTML/CSS/JavaScript** 从零实现，适合刚学完 Java SE 的初学者理解和上手完整前后端项目。

## 一、技术方案

- **后端语言**：Java SE（推荐 JDK 17 / JDK 21）
- **HTTP 服务**：Java 标准库自带 `com.sun.net.httpserver.HttpServer`（不依赖 Spring Boot）
- **数据访问**：原生 JDBC + MySQL 8.0（不依赖 MyBatis）
- **前端技术**：原生 HTML5 + CSS3 + JavaScript（不依赖 Vue / React）
- **版本管理**：Git

## 二、核心功能规划

1. 用户注册、登录、退出（区分普通用户与管理员角色）
2. 浏览在售商品，支持按商品名称和分类筛选搜索
3. 查看商品详情（卖家昵称、联系方式、交易地点、状态等）
4. 卖家发布、编辑、下架自己的商品，并更新商品状态（在售 / 已预订 / 已售出 / 已下架）
5. 商品收藏与取消收藏
6. 买家对商品发起购买意向，买卖双方查看并处理意向状态
7. 管理员下架违规商品、管理商品分类
8. 本项目暂不做真实在线支付与即时聊天，交易以校内线下沟通为主

## 三、项目目录结构

```text
拾物集市/
├─ README.md                       # 项目说明文档
├─ .gitignore                      # Git 忽略规则
├─ docs/                           # 项目文档（需求、数据库设计、接口文档）
├─ database/
│  └─ schema.sql                   # MySQL 建库建表与初始测试数据脚本
├─ backend/
│  ├─ lib/                         # 第三方依赖（如 MySQL JDBC 驱动 JAR）
│  └─ src/
│     └─ com/campusbazaar/
│        ├─ common/                # 统一响应结构、自定义异常与工具类
│        ├─ config/                # 数据库连接配置
│        ├─ model/                 # 实体类（User、Product、Category 等）
│        ├─ dao/                   # JDBC 数据库访问层
│        ├─ service/               # 业务逻辑层
│        └─ handler/               # HttpServer 接口处理器
└─ frontend/
   ├─ pages/                       # 各功能页面
   ├─ css/                         # 页面样式
   └─ js/                          # 前端交互与接口调用脚本
```

## 四、开发阶段进度

- [x] **阶段 1**：项目目录、README、`.gitignore`、MySQL 建表脚本
- [x] **阶段 2**：Java 数据库连接和 JDBC 商品增删改查
- [x] **阶段 3**：`HttpServer` 后端接口
- [x] **阶段 4**：原生网页前端并调用后端接口
- [x] **阶段 5**：用户注册登录和权限检查
- [x] **阶段 6**：收藏、购买意向和管理员功能
- [ ] **阶段 7**：整理项目文档和完整运行说明

## 五、快速开始（阶段 1：初始化数据库）

在 Windows PowerShell 中进入项目目录后，执行以下命令导入建表脚本（输入你的 MySQL `root` 密码）：

```powershell
Get-Content -Encoding UTF8 .\database\schema.sql | mysql -u root -p --default-character-set=utf8mb4
```

验证建表是否成功：

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "USE campus_bazaar; SHOW TABLES; SELECT id, title, price, status FROM products;"
```

## 六、阶段 2：JDBC 数据库连接与商品 DAO

后端使用 JDK 17 或更高版本。下载 MySQL Connector/J 并将其 JAR 放入 `backend/lib/`（依赖不提交到 Git）。数据库配置优先读取环境变量 `DB_URL`、`DB_USER`、`DB_PASSWORD`，其次读取项目根目录的 `db.local.properties`；可复制 `backend/db.local.properties.example` 到根目录并修改密码。未配置密码时默认为空。

`DatabaseConfig.getConnection()` 提供 JDBC 连接；`ProductDao` 提供 `create`、`findById`、`findAll`、`search`、`update`、`deleteById` 操作。商品写入需提供已存在的 `sellerId` 和 `categoryId`，以满足数据库外键约束。DAO 不关闭调用方资源以外的对象；每个操作自行关闭连接、语句和结果集。

PowerShell 编译示例（从项目根目录运行）：

```powershell
$sources = Get-ChildItem .\backend\src -Recurse -Filter *.java | ForEach-Object FullName
javac -encoding UTF-8 -d .\backend\out $sources
```

## 七、阶段 3：`HttpServer` 后端接口

使用 Java 标准库 `com.sun.net.httpserver.HttpServer` 提供轻量级 REST JSON 接口（支持 CORS 跨域），不依赖任何外部 Web 或 JSON 框架：

- `GET /api/health`：健康检查与数据库连接验证
- `GET /api/categories`：获取商品分类列表
- `GET /api/products`：按 `title`、`categoryId`、`status` 筛选商品列表
- `GET /api/products/{id}`：获取单个商品详情
- `POST /api/products`：发布新商品
- `PUT /api/products/{id}`：编辑商品信息或更新状态
- `DELETE /api/products/{id}`：删除商品

PowerShell 编译并启动服务（从 `拾物集市` 根目录运行，先确保 `backend\lib\` 中有 MySQL JDBC 驱动 JAR 且已配置 `DB_PASSWORD` 或 `db.local.properties`）：

```powershell
$sources = Get-ChildItem .\backend\src -Recurse -Filter *.java | ForEach-Object FullName
javac -encoding UTF-8 -d .\backend\out $sources
java -cp ".\backend\out;.\backend\lib\*" com.campusbazaar.Main
```

## 八、阶段 4：原生网页前端并调用后端接口

前端采用纯原生 HTML5 + CSS3 + JavaScript（位于 `frontend/` 目录），并由 `Main.java` 挂载的 `StaticFileHandler` 直接提供访问：

- `frontend/index.html`：商品浏览首页，支持关键词搜索、分类筛选与状态筛选
- `frontend/pages/detail.html`：商品详情页，支持快捷修改状态、跳转编辑与删除商品
- `frontend/pages/publish.html`：发布新商品与编辑已有商品页（通过 `?id=` 切换编辑模式）
- `frontend/js/api.js`：基于原生 `fetch` 封装所有 `/api/*` 请求与错误提示

启动 `Main.java` 后，直接在浏览器打开 `http://localhost:8080/` 即可体验完整页面。

## 九、阶段 5：用户注册登录与权限检查

1. **认证接口**（位于 `AuthHandler` / `AuthService`，使用 SHA-256 校验密码并签发内存 Bearer Token）：
   - `POST /api/auth/register`：注册普通用户（自动登录）
   - `POST /api/auth/login`：用户登录
   - `POST /api/auth/logout`：退出登录
   - `GET /api/auth/me`：获取当前登录用户信息
2. **权限校验**：
   - 浏览商品与详情无需登录；
   - 发布商品（`POST /api/products`）要求已登录，卖家自动绑定当前用户；
   - 修改、改状态、删除商品（`PUT` / `DELETE /api/products/{id}`）要求是商品发布者本人或管理员（`ADMIN`），否则返回 `403`。
3. **新增页面**：`frontend/pages/login.html`、`frontend/pages/register.html`、`frontend/pages/my-products.html`。

## 十、阶段 6：收藏、购买意向和管理员功能

1. **商品收藏接口**（`FavoriteHandler` / `FavoriteService`）：
   - `GET /api/favorites`：查看我的收藏列表
   - `GET /api/favorites/{productId}`：查询是否已收藏
   - `POST /api/favorites/{productId}` / `DELETE /api/favorites/{productId}`：收藏与取消收藏
2. **购买意向接口**（`IntentHandler` / `PurchaseIntentService`）：
   - `GET /api/intents?type=sent|received`：查看我发起的或我收到的购买意向
   - `POST /api/intents`：买家对在售商品发起购买意向
   - `PUT /api/intents/{id}/status`：卖家同意预订（商品同步为 `RESERVED`）、拒绝、确认成交（商品同步为 `SOLD`），或买家取消意向
3. **管理员功能**（`CategoryHandler` + `AdminHandler`）：
   - `POST` / `PUT` / `DELETE /api/categories`：管理员新增、修改、删除商品分类
   - `POST /api/admin/products/{id}/off-shelf` / `restore`：管理员下架违规商品（记录下架原因）或恢复在售
4. **新增页面**：`frontend/pages/favorites.html`、`frontend/pages/intents.html`、`frontend/pages/admin.html`。
