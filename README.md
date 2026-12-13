# 拾物集市（CampusBazaar）

一个面向高校校园场景的二手闲置交易网站，使用纯 **Java SE + `HttpServer` + 原生 JDBC + MySQL + 原生 HTML/CSS/JavaScript** 从零实现，无任何第三方框架依赖，适合刚学完 Java SE 的同学理解完整的前后端与数据库工程。

---

## 一、技术方案

- **后端语言**：Java SE（JDK 17+，本机基于 JDK 21 验证）
- **HTTP 服务**：Java 标准库自带 `com.sun.net.httpserver.HttpServer`（同时托管 `/api/*` 接口与 `frontend/` 静态页面）
- **数据访问**：原生 JDBC + MySQL 8.0（驱动 `mysql-connector-j-8.x.jar`）
- **JSON 与密码工具**：纯 Java SE 手写递归下降 JSON 解析/序列化（`JsonUtil`）与 SHA-256 哈希（`PasswordUtil`）
- **前端技术**：原生 HTML5 + CSS3 + JavaScript（`fetch` API）
- **版本管理**：Git

---

## 二、项目文档索引

- 需求说明文档：[docs/requirements.md](docs/requirements.md)
- 数据库设计文档：[docs/database-design.md](docs/database-design.md)
- 后端 HTTP 接口文档：[docs/api.md](docs/api.md)

---

## 三、项目目录结构

```text
拾物集市/
├─ README.md                                 # 项目总览与完整运行说明
├─ .gitignore                                # Git 忽略规则（编译产物、驱动 JAR、本地密码）
├─ docs/
│  ├─ requirements.md                        # 需求说明与页面导航地图
│  ├─ database-design.md                     # 数据库设计、ER 图与表结构说明
│  └─ api.md                                 # REST HTTP 接口文档
├─ database/
│  └─ schema.sql                             # MySQL 建库建表与初始测试数据脚本
├─ backend/
│  ├─ db.local.properties.example            # 本地数据库配置模板
│  ├─ lib/                                   # 放置 mysql-connector-j-8.x.jar（不提交 Git）
│  └─ src/com/campusbazaar/
│     ├─ Main.java                           # HttpServer 服务启动入口
│     ├─ common/                             # ApiException、ApiResponse、HttpUtil、JsonUtil、Jsonable、PasswordUtil
│     ├─ config/                             # DatabaseConfig（支持环境变量与 db.local.properties）
│     ├─ model/                              # User、Category、Product、PurchaseIntent
│     ├─ dao/                                # UserDao、CategoryDao、ProductDao、FavoriteDao、PurchaseIntentDao
│     ├─ service/                            # AuthService、CategoryService、ProductService、FavoriteService、PurchaseIntentService
│     └─ handler/                            # HealthHandler、AuthHandler、CategoryHandler、ProductHandler、FavoriteHandler、IntentHandler、AdminHandler、StaticFileHandler
└─ frontend/
   ├─ index.html                             # 集市首页（浏览、搜索、分类/状态筛选）
   ├─ css/style.css                          # 统一响应式样式
   ├─ js/                                    # api.js、common.js 及各页面交互脚本
   └─ pages/                                 # detail.html、publish.html、login.html、register.html、my-products.html、favorites.html、intents.html、admin.html
```

---

## 四、7 个开发阶段完成记录

- [x] **阶段 1**：项目目录、README、`.gitignore`、MySQL 建表脚本
- [x] **阶段 2**：Java 数据库连接和 JDBC 商品增删改查
- [x] **阶段 3**：`HttpServer` 后端接口
- [x] **阶段 4**：原生网页前端并调用后端接口
- [x] **阶段 5**：用户注册登录和权限检查
- [x] **阶段 6**：收藏、购买意向和管理员功能
- [x] **阶段 7**：整理项目文档和完整运行说明

---

## 五、Windows 完整运行步骤

### 第 1 步：准备环境与依赖
1. 确认已安装 **JDK 17+**、**MySQL 8.0**、**Git**。
2. 将 `mysql-connector-j-8.x.jar` 放入 `backend/lib/` 目录。

### 第 2 步：初始化 MySQL 数据库
确保 Windows 中 `MySQL80` 服务已启动，进入 `拾物集市` 目录后登录 MySQL 并导入脚本（使用相对路径避免中文目录路径报错）：

```powershell
cd "D:\桌面\个人知识库\JAVA+AI\拾物集市"
mysql -u root -p --default-character-set=utf8mb4
```

在 `mysql>` 提示符中依次执行：

```sql
SOURCE database/schema.sql
USE campus_bazaar;
SHOW TABLES;
exit;
```

### 第 3 步：配置本地数据库连接
复制 `backend/db.local.properties.example` 为 `backend/db.local.properties`（或放在项目根目录 `db.local.properties`），填好你的 MySQL 密码：

```properties
db.url=jdbc:mysql://localhost:3306/campus_bazaar?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
db.user=root
db.password=你的MySQL密码
```

> 也可以不写配置文件，直接在终端设置环境变量：`$env:DB_PASSWORD="你的MySQL密码"`（环境变量优先级高于配置文件）。

### 第 4 步：编译并启动后端服务

```powershell
cd "D:\桌面\个人知识库\JAVA+AI\拾物集市"
$sources = Get-ChildItem .\backend\src -Recurse -Filter *.java | ForEach-Object FullName
javac -encoding UTF-8 -d .\backend\out $sources
java -cp ".\backend\out;.\backend\lib\*" com.campusbazaar.Main
```

看到控制台输出 `拾物集市（CampusBazaar）服务已启动！` 即表示启动成功（若 8080 端口被占用，启动前可执行 `$env:SERVER_PORT="8081"`）。

### 第 5 步：打开浏览器体验完整功能

直接在 Chrome / Edge 访问：
**`http://localhost:8080/`**

可使用以下内置测试账号（密码均为 `123456`），也可自行注册新账号：

| 用户名 | 密码 | 角色 | 用途 |
| :--- | :--- | :--- | :--- |
| `zhangsan` | `123456` | 普通用户 | 发布商品、管理自己的发布、作为买家/卖家体验购买意向 |
| `lisi` | `123456` | 普通用户 | 收藏商品、对商品发起购买意向、验证跨用户权限隔离 |
| `admin` | `123456` | 管理员 | 访问「管理后台」，增删改分类、下架违规商品或恢复在售 |

---

## 六、常见问题快速排查

1. **页面提示 `Access denied for user 'root'@'localhost' (using password: NO)`**
   - 检查 `backend/db.local.properties` 是否存在且文件名没有多出 `.txt` 后缀，或检查 `$env:DB_PASSWORD` 是否已设置，修改后需重启 `Main.java`。
2. **`No suitable driver found for jdbc:mysql://...`**
   - 运行 `java` 时必须带上 `-cp ".\backend\out;.\backend\lib\*"`，且确认 `backend\lib\` 中存在 `mysql-connector-j-*.jar`。
3. **重启后端后页面需要重新登录**
   - `AuthService` 使用内存 `ConcurrentHashMap` 保存登录 Token，重启 Java 进程后会话会清空，重新登录即可。
4. **删除商品或分类提示 HTTP `409`**
   - 说明该记录已被收藏、购买意向或商品外键引用：商品请改用「下架（`OFF_SHELF`）」，分类需先迁移或清理所属商品后再删除。
