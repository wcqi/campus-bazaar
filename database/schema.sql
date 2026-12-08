-- ============================================================================
-- 拾物集市（CampusBazaar）MySQL 数据库初始化脚本
-- 适用版本：MySQL 8.0+
-- 说明：本脚本可重复执行，会重建业务表并写入少量校园二手测试数据
-- ============================================================================

-- 确保客户端连接使用 utf8mb4，避免在 Windows 下导入中文乱码
SET NAMES utf8mb4;

-- 1. 创建数据库（如果不存在）
CREATE DATABASE IF NOT EXISTS campus_bazaar
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE campus_bazaar;

-- 关闭外键检查，按安全顺序清理旧表（方便学习阶段反复重跑脚本）
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS purchase_intents;
DROP TABLE IF EXISTS favorites;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS users;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- 表 1：用户表（users）
-- 支撑功能：用户注册、登录、退出、个人资料展示、管理员权限校验
-- ============================================================================
CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户主键ID',
    username      VARCHAR(50)  NOT NULL COMMENT '登录账号（唯一）',
    password_hash VARCHAR(128) NOT NULL COMMENT '密码哈希值（不存明文，示例数据为 123456 的 SHA-256）',
    nickname      VARCHAR(50)  NOT NULL COMMENT '页面展示昵称',
    student_id    VARCHAR(30)  DEFAULT NULL COMMENT '学号（选填）',
    contact       VARCHAR(100) DEFAULT NULL COMMENT '联系方式（微信/QQ/手机号，便于线下交易）',
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色：USER-普通用户，ADMIN-管理员',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态：1-正常，0-禁用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ============================================================================
-- 表 2：商品分类表（categories）
-- 支撑功能：商品按分类筛选、管理员新增/编辑/删除分类
-- ============================================================================
CREATE TABLE categories (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '分类主键ID',
    name       VARCHAR(50) NOT NULL COMMENT '分类名称（唯一）',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序权重，数字越小越靠前',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_categories_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品分类表';

-- ============================================================================
-- 表 3：商品表（products）
-- 支撑功能：浏览、按名称和分类搜索、查看详情、发布/编辑/下架、管理员下架违规商品
-- 商品状态约定：
--   ON_SALE   = 在售
--   RESERVED  = 已预订
--   SOLD      = 已售出
--   OFF_SHELF = 已下架
-- ============================================================================
CREATE TABLE products (
    id               BIGINT         NOT NULL AUTO_INCREMENT COMMENT '商品主键ID',
    seller_id        BIGINT         NOT NULL COMMENT '卖家用户ID（关联 users.id）',
    category_id      BIGINT         NOT NULL COMMENT '商品分类ID（关联 categories.id）',
    title            VARCHAR(100)   NOT NULL COMMENT '商品标题',
    description      TEXT           COMMENT '商品详情描述（成色、配件、交易说明等）',
    price            DECIMAL(10, 2) NOT NULL COMMENT '售价（单位：元）',
    campus_location  VARCHAR(100)   DEFAULT NULL COMMENT '校内交易地点（如：图书馆门口）',
    image_url        VARCHAR(255)   DEFAULT NULL COMMENT '商品图片路径或链接（选填）',
    status           VARCHAR(20)    NOT NULL DEFAULT 'ON_SALE' COMMENT '商品状态：ON_SALE/RESERVED/SOLD/OFF_SHELF',
    off_shelf_reason VARCHAR(255)   DEFAULT NULL COMMENT '下架原因（如管理员下架违规商品时填写）',
    created_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
    updated_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_products_category_status (category_id, status),
    KEY idx_products_seller (seller_id),
    KEY idx_products_title (title),
    CONSTRAINT fk_products_seller   FOREIGN KEY (seller_id)   REFERENCES users(id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品表';

-- ============================================================================
-- 表 4：商品收藏表（favorites）
-- 支撑功能：收藏商品、取消收藏、查看我的收藏
-- ============================================================================
CREATE TABLE favorites (
    id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '收藏记录ID',
    user_id    BIGINT   NOT NULL COMMENT '收藏人用户ID（关联 users.id）',
    product_id BIGINT   NOT NULL COMMENT '被收藏商品ID（关联 products.id）',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_favorites_user_product (user_id, product_id),
    KEY idx_favorites_product (product_id),
    CONSTRAINT fk_favorites_user    FOREIGN KEY (user_id)    REFERENCES users(id),
    CONSTRAINT fk_favorites_product FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品收藏表';

-- ============================================================================
-- 表 5：购买意向表（purchase_intents）
-- 支撑功能：买家对商品发起购买意向，卖家确认或拒绝，双方查看意向状态
-- 意向状态约定：
--   PENDING   = 待卖家确认
--   ACCEPTED  = 卖家已同意
--   REJECTED  = 卖家已拒绝
--   CANCELLED = 买家已取消
--   COMPLETED = 交易已完成
-- ============================================================================
CREATE TABLE purchase_intents (
    id            BIGINT         NOT NULL AUTO_INCREMENT COMMENT '购买意向ID',
    product_id    BIGINT         NOT NULL COMMENT '商品ID（关联 products.id）',
    buyer_id      BIGINT         NOT NULL COMMENT '买家用户ID（关联 users.id）',
    offer_price   DECIMAL(10, 2) NOT NULL COMMENT '意向出价（默认等于商品售价）',
    message       VARCHAR(255)   DEFAULT NULL COMMENT '给卖家的留言（如预约见面时间地点）',
    buyer_contact VARCHAR(100)   DEFAULT NULL COMMENT '买家联系方式',
    status        VARCHAR(20)    NOT NULL DEFAULT 'PENDING' COMMENT '意向状态：PENDING/ACCEPTED/REJECTED/CANCELLED/COMPLETED',
    created_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
    updated_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_intents_product (product_id),
    KEY idx_intents_buyer (buyer_id),
    CONSTRAINT fk_intents_product FOREIGN KEY (product_id) REFERENCES products(id),
    CONSTRAINT fk_intents_buyer   FOREIGN KEY (buyer_id)   REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='商品购买意向表';

-- ============================================================================
-- 初始化测试数据（便于阶段 1 验证建表与阶段 2 编写 JDBC 查询）
-- 注意：以下测试账号的默认明文密码均为 123456
-- SHA-256("123456") = 8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92
-- ============================================================================
INSERT INTO users (username, password_hash, nickname, student_id, contact, role) VALUES
('admin',    '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '集市管理员', 'ADMIN001', 'wechat:campus_admin', 'ADMIN'),
('zhangsan', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '张三同学',   '20240101', 'wechat:zhangsan_24',  'USER'),
('lisi',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '李四同学',   '20240102', 'qq:123456789',        'USER');

INSERT INTO categories (name, sort_order) VALUES
('教材书籍', 1),
('数码电子', 2),
('生活日用', 3),
('运动器材', 4),
('服饰鞋包', 5),
('其他闲置', 6);

INSERT INTO products (seller_id, category_id, title, description, price, campus_location, status) VALUES
(2, 1, 'Java核心技术 卷I（第12版）九成新', '大一专业课用书，几乎无笔记，书页平整，适合刚学 Java SE 的同学。', 45.00, '图书馆一楼大厅', 'ON_SALE'),
(2, 2, '罗技无线静音鼠标 M330',           '用了半学期，功能完好，送一节全新五号电池。',                           58.00, '东区三号宿舍楼下', 'ON_SALE'),
(3, 3, '寝室折叠小书桌（原木色）',         '毕业清理，支架稳固可放笔记本和水杯，自提优先。',                       25.00, '西区食堂门口',     'ON_SALE'),
(3, 4, '尤尼克斯入门级羽毛球拍一对',       '含拍套和半桶羽毛球，拍线完好，适合体育课使用。',                       80.00, '北操场看台旁',     'RESERVED');

INSERT INTO favorites (user_id, product_id) VALUES
(3, 1),
(2, 3);

INSERT INTO purchase_intents (product_id, buyer_id, offer_price, message, buyer_contact, status) VALUES
(4, 2, 75.00, '同学你好，明天下午四点方便在北操场看拍子吗？', 'wechat:zhangsan_24', 'ACCEPTED');
