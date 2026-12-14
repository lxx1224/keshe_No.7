-- ============================================================
-- 2026 数据库原理课程设计：校园外卖订餐系统（乐享外卖）
-- 数据库建库与初始化脚本
-- 第 7 组：杜雨茁、李心、李亚绪
-- 环境：MySQL 9.7（兼容 8.0 及以上），字符集 utf8mb4
-- 使用方法：mysql -uroot -p < waimai_db.sql  或在 Navicat 中直接运行
-- 说明：脚本可重复执行（先 DROP 再 CREATE），执行后即为系统演示所需的完整数据
-- ============================================================

DROP DATABASE IF EXISTS waimai_db;
CREATE DATABASE waimai_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE waimai_db;
-- 显式声明客户端字符集，避免在 GBK 控制台下导入时中文乱码
SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 1. 用户表 t_user（顾客、商家账号、管理员共用一张表，以 role 区分）
-- ------------------------------------------------------------
CREATE TABLE t_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID(主键)',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录用户名',
    password    VARCHAR(100) NOT NULL                COMMENT '密码(BCrypt哈希存储，兼容旧SHA-256摘要)',
    nickname    VARCHAR(50)  NOT NULL                COMMENT '昵称',
    phone       VARCHAR(20)  NULL                    COMMENT '手机号',
    email       VARCHAR(100) NULL                    COMMENT '邮箱',
    avatar      VARCHAR(255) NULL                    COMMENT '头像URL',
    role        TINYINT      NOT NULL DEFAULT 0      COMMENT '角色: 0-顾客 1-商家 2-管理员',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '账号状态: 0-禁用 1-正常',
    balance     DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '账户余额(元)',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT chk_user_role   CHECK (role IN (0, 1, 2)),
    CONSTRAINT chk_user_status CHECK (status IN (0, 1)),
    CONSTRAINT chk_user_balance CHECK (balance >= 0)
) ENGINE = InnoDB COMMENT = '用户表';

-- ------------------------------------------------------------
-- 2. 商家店铺表 t_merchant（一个商家账号对应一家店铺，1:1）
-- ------------------------------------------------------------
CREATE TABLE t_merchant (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '店铺ID(主键)',
    user_id     BIGINT        NOT NULL                COMMENT '关联的用户账号ID(外键)',
    shop_name   VARCHAR(100)  NOT NULL                COMMENT '店铺名称',
    shop_desc   VARCHAR(255)  NULL                    COMMENT '店铺简介',
    logo        VARCHAR(255)  NULL                    COMMENT '店铺LOGO',
    category    VARCHAR(50)   NULL                    COMMENT '主营分类: 快餐/奶茶甜点/面食/烧烤等',
    address     VARCHAR(200)  NOT NULL                COMMENT '店铺地址',
    phone       VARCHAR(20)   NOT NULL                COMMENT '联系电话',
    rating      DECIMAL(2,1)  NOT NULL DEFAULT 5.0    COMMENT '店铺评分(1.0~5.0)',
    status      TINYINT       NOT NULL DEFAULT 1      COMMENT '营业状态: 0-已关闭(下架) 1-营业中 2-休息中',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入驻时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_merchant_user (user_id),
    CONSTRAINT fk_merchant_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT chk_merchant_status CHECK (status IN (0, 1, 2)),
    CONSTRAINT chk_merchant_rating CHECK (rating BETWEEN 1.0 AND 5.0)
) ENGINE = InnoDB COMMENT = '商家店铺表';

-- ------------------------------------------------------------
-- 3. 菜品分类表 t_category（每个商家有自己的分类，1:N）
-- ------------------------------------------------------------
CREATE TABLE t_category (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '分类ID(主键)',
    merchant_id BIGINT      NOT NULL                COMMENT '所属商家(外键)',
    name        VARCHAR(50) NOT NULL                COMMENT '分类名称',
    sort        INT         NOT NULL DEFAULT 0      COMMENT '排序号(越小越靠前)',
    status      TINYINT     NOT NULL DEFAULT 1      COMMENT '状态: 0-隐藏 1-显示',
    PRIMARY KEY (id),
    CONSTRAINT fk_category_merchant FOREIGN KEY (merchant_id) REFERENCES t_merchant (id),
    CONSTRAINT chk_category_status CHECK (status IN (0, 1))
) ENGINE = InnoDB COMMENT = '菜品分类表';

-- ------------------------------------------------------------
-- 4. 菜品表 t_dish
-- ------------------------------------------------------------
CREATE TABLE t_dish (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '菜品ID(主键)',
    merchant_id BIGINT        NOT NULL                COMMENT '所属商家(外键)',
    category_id BIGINT        NULL                    COMMENT '所属分类(外键)',
    name        VARCHAR(100)  NOT NULL                COMMENT '菜品名称',
    price       DECIMAL(10,2) NOT NULL                COMMENT '单价(元)',
    image       VARCHAR(255)  NULL                    COMMENT '菜品图片URL',
    description VARCHAR(255)  NULL                    COMMENT '菜品描述',
    sales       INT           NOT NULL DEFAULT 0      COMMENT '累计销量',
    status      TINYINT       NOT NULL DEFAULT 1      COMMENT '状态: 0-下架 1-在售',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上架时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dish_id_merchant (id, merchant_id),
    KEY idx_dish_merchant_status_sales (merchant_id, status, sales),
    CONSTRAINT fk_dish_merchant FOREIGN KEY (merchant_id) REFERENCES t_merchant (id),
    CONSTRAINT fk_dish_category FOREIGN KEY (category_id) REFERENCES t_category (id),
    CONSTRAINT chk_dish_price  CHECK (price > 0),
    CONSTRAINT chk_dish_sales  CHECK (sales >= 0),
    CONSTRAINT chk_dish_status CHECK (status IN (0, 1))
) ENGINE = InnoDB COMMENT = '菜品表';

-- ------------------------------------------------------------
-- 5. 收货地址表 t_address
-- ------------------------------------------------------------
CREATE TABLE t_address (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '地址ID(主键)',
    user_id    BIGINT      NOT NULL                COMMENT '所属用户(外键)',
    consignee  VARCHAR(50) NOT NULL                COMMENT '收货人姓名',
    phone      VARCHAR(20) NOT NULL                COMMENT '联系电话',
    detail     VARCHAR(200) NOT NULL               COMMENT '详细地址',
    is_default TINYINT     NOT NULL DEFAULT 0      COMMENT '是否默认地址: 0-否 1-是',
    PRIMARY KEY (id),
    KEY idx_address_user (user_id),
    CONSTRAINT fk_address_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT chk_address_default CHECK (is_default IN (0, 1))
) ENGINE = InnoDB COMMENT = '收货地址表';

-- ------------------------------------------------------------
-- 6. 购物车表 t_cart（同一用户对同一菜品只保留一条记录，数量累加）
-- ------------------------------------------------------------
CREATE TABLE t_cart (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '购物车ID(主键)',
    user_id     BIGINT   NOT NULL                COMMENT '用户ID(外键)',
    merchant_id BIGINT   NOT NULL                COMMENT '商家ID(外键；为按店分组查询保留，须与 dish.merchant_id 一致)',
    dish_id     BIGINT   NOT NULL                COMMENT '菜品ID(外键)',
    quantity    INT      NOT NULL DEFAULT 1      COMMENT '数量',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_user_dish (user_id, dish_id),
    KEY idx_cart_merchant (merchant_id),
    KEY idx_cart_dish_merchant (dish_id, merchant_id),
    CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_cart_merchant FOREIGN KEY (merchant_id) REFERENCES t_merchant (id),
    -- 复合外键保证反规范化的 merchant_id 与菜品所属商家一致
    CONSTRAINT fk_cart_dish_merchant FOREIGN KEY (dish_id, merchant_id)
        REFERENCES t_dish (id, merchant_id),
    CONSTRAINT chk_cart_quantity CHECK (quantity > 0)
) ENGINE = InnoDB COMMENT = '购物车表';

-- ------------------------------------------------------------
-- 7. 订单表 t_order
--     状态: 0-待支付 1-待接单 2-制作中 3-配送中 4-已完成 5-已取消
-- ------------------------------------------------------------
CREATE TABLE t_order (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '订单ID(主键)',
    order_no         VARCHAR(32)   NOT NULL                COMMENT '订单编号(业务流水号)',
    user_id          BIGINT        NOT NULL                COMMENT '下单用户ID(外键)',
    merchant_id      BIGINT        NOT NULL                COMMENT '商家ID(外键)',
    consignee        VARCHAR(50)   NOT NULL                COMMENT '收货人姓名快照',
    consignee_phone  VARCHAR(20)   NOT NULL                COMMENT '收货人电话快照',
    delivery_address VARCHAR(200)  NOT NULL                COMMENT '配送地址快照',
    total_amount     DECIMAL(10,2) NOT NULL                COMMENT '订单总金额(元)',
    status           TINYINT       NOT NULL DEFAULT 0      COMMENT '订单状态: 0-待支付 1-待接单 2-制作中 3-配送中 4-已完成 5-已取消',
    remark           VARCHAR(200)  NULL                    COMMENT '订单备注',
    pay_method       TINYINT       NULL                    COMMENT '支付方式: 1-账户余额 2-微信(模拟) 3-支付宝(模拟)',
    pay_time         DATETIME      NULL                    COMMENT '支付时间',
    finish_time      DATETIME      NULL                    COMMENT '完成时间',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_order_user_time (user_id, create_time),
    KEY idx_order_merchant_status_time (merchant_id, status, create_time),
    KEY idx_order_create_time (create_time),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_order_merchant FOREIGN KEY (merchant_id) REFERENCES t_merchant (id),
    CONSTRAINT chk_order_amount   CHECK (total_amount >= 0),
    CONSTRAINT chk_order_status   CHECK (status BETWEEN 0 AND 5),
    CONSTRAINT chk_order_pay_method CHECK (pay_method IS NULL OR pay_method BETWEEN 1 AND 3)
) ENGINE = InnoDB COMMENT = '订单表';

-- ------------------------------------------------------------
-- 8. 订单明细表 t_order_item（记录下单时菜品的名称与单价快照）
-- ------------------------------------------------------------
CREATE TABLE t_order_item (
    id       BIGINT        NOT NULL AUTO_INCREMENT COMMENT '明细ID(主键)',
    order_id BIGINT        NOT NULL                COMMENT '订单ID(外键)',
    dish_id  BIGINT        NOT NULL                COMMENT '菜品ID(外键)',
    dish_name VARCHAR(100) NOT NULL                COMMENT '菜品名称快照',
    price    DECIMAL(10,2) NOT NULL                COMMENT '成交单价快照',
    quantity INT           NOT NULL                COMMENT '数量',
    subtotal DECIMAL(10,2) NOT NULL                COMMENT '小计 = 单价 × 数量',
    PRIMARY KEY (id),
    KEY idx_item_order (order_id),
    CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_item_dish FOREIGN KEY (dish_id) REFERENCES t_dish (id),
    CONSTRAINT chk_item_price    CHECK (price >= 0),
    CONSTRAINT chk_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_item_subtotal CHECK (subtotal >= 0)
) ENGINE = InnoDB COMMENT = '订单明细表';

-- ------------------------------------------------------------
-- 9. 评价表 t_review（一单仅可评价一次）
-- ------------------------------------------------------------
CREATE TABLE t_review (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '评价ID(主键)',
    order_id    BIGINT      NOT NULL                COMMENT '订单ID(外键,唯一)',
    user_id     BIGINT      NOT NULL                COMMENT '评价用户ID(外键)',
    merchant_id BIGINT      NOT NULL                COMMENT '被评价商家ID(外键)',
    rating      TINYINT     NOT NULL                COMMENT '评分1~5星',
    content     VARCHAR(500) NULL                   COMMENT '评价内容',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_order (order_id),
    KEY idx_review_merchant_time (merchant_id, create_time),
    CONSTRAINT fk_review_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT fk_review_user FOREIGN KEY (user_id) REFERENCES t_user (id),
    CONSTRAINT fk_review_merchant FOREIGN KEY (merchant_id) REFERENCES t_merchant (id),
    CONSTRAINT chk_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE = InnoDB COMMENT = '评价表';

-- ------------------------------------------------------------
-- 10. 订单状态日志表 t_order_status_log（审计订单流转）
-- ------------------------------------------------------------
CREATE TABLE t_order_status_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID(主键)',
    order_id      BIGINT       NOT NULL                COMMENT '订单ID(外键)',
    from_status   TINYINT      NULL                    COMMENT '原状态',
    to_status     TINYINT      NOT NULL                COMMENT '新状态',
    operator_id   BIGINT       NULL                    COMMENT '操作人用户ID',
    operator_role TINYINT      NULL                    COMMENT '操作人角色: 0-顾客 1-商家 2-管理员/系统',
    remark        VARCHAR(200) NULL                    COMMENT '说明',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_log_order_time (order_id, create_time),
    CONSTRAINT fk_log_order FOREIGN KEY (order_id) REFERENCES t_order (id),
    CONSTRAINT chk_log_from_status CHECK (from_status IS NULL OR from_status BETWEEN 0 AND 5),
    CONSTRAINT chk_log_to_status   CHECK (to_status BETWEEN 0 AND 5),
    CONSTRAINT chk_log_operator_role CHECK (operator_role IS NULL OR operator_role IN (0, 1, 2))
) ENGINE = InnoDB COMMENT = '订单状态日志表';

-- ============================================================
-- 视图：商家经营统计视图（管理员数据看板使用）
-- ============================================================
-- 说明：订单与评价分别先按商家聚合为子查询，再与店铺表左连接。
--       若把两个明细表直接 JOIN 到店铺表，两张表会形成笛卡尔积，
--       使 SUM(total_amount) 被放大「该商家评价数」倍。
CREATE VIEW v_merchant_stat AS
SELECT m.id                               AS merchant_id,
       m.shop_name                        AS shop_name,
       m.category                         AS category,
       m.rating                           AS rating,
       IFNULL(o.order_count, 0)           AS order_count,
       IFNULL(o.turnover, 0)              AS turnover,
       IFNULL(r.review_count, 0)          AS review_count,
       IFNULL(r.avg_rating, m.rating)     AS avg_rating
FROM t_merchant m
LEFT JOIN (SELECT merchant_id,
                  COUNT(*)         AS order_count,
                  SUM(total_amount) AS turnover
           FROM t_order
           WHERE status IN (1, 2, 3, 4)
           GROUP BY merchant_id) o ON o.merchant_id = m.id
LEFT JOIN (SELECT merchant_id,
                  COUNT(*)              AS review_count,
                  ROUND(AVG(rating), 1) AS avg_rating
           FROM t_review
           GROUP BY merchant_id) r ON r.merchant_id = m.id;

-- ============================================================
-- 触发器1：订单明细插入后，自动累加对应菜品的销量
--   取消订单时由 OrderService.cancel 回滚销量，保证“取消订单不计销量”
-- ============================================================
DELIMITER $$
CREATE TRIGGER trg_item_sales AFTER INSERT ON t_order_item
FOR EACH ROW
BEGIN
    UPDATE t_dish SET sales = sales + NEW.quantity WHERE id = NEW.dish_id;
END$$

-- ============================================================
-- 触发器2：菜品下架后，自动将其从所有用户购物车中移除
-- ============================================================
CREATE TRIGGER trg_dish_off_clear_cart AFTER UPDATE ON t_dish
FOR EACH ROW
BEGIN
    IF OLD.status = 1 AND NEW.status = 0 THEN
        DELETE FROM t_cart WHERE dish_id = NEW.id;
    END IF;
END$$

-- ============================================================
-- 存储过程：查询某商家指定年月（格式 'YYYY-MM'）的销售统计
--   输出：订单数、总营业额、已完成订单数
--   调用示例：CALL sp_merchant_month_sales(1, '2026-10');
-- ============================================================
CREATE PROCEDURE sp_merchant_month_sales (IN p_merchant_id BIGINT, IN p_month CHAR(7))
BEGIN
    SELECT COUNT(*)                                              AS order_count,
           IFNULL(SUM(total_amount), 0)                          AS total_amount,
           COALESCE(SUM(IF(status = 4, 1, 0)), 0)                AS finished_count
    FROM t_order
    WHERE merchant_id = p_merchant_id
      AND status IN (1, 2, 3, 4)
      AND create_time >= STR_TO_DATE(CONCAT(p_month, '-01'), '%Y-%m-%d')
      AND create_time < DATE_ADD(STR_TO_DATE(CONCAT(p_month, '-01'), '%Y-%m-%d'), INTERVAL 1 MONTH);
END$$

DELIMITER ;

-- ============================================================
-- 初始化数据（系统当前状态的快照）
-- 演示密码：admin / admin123，merchant1~4 / 123456，lixin / lixin123
--           user1、user2 / 123456
-- 密码列兼容旧 SHA-256 摘要（64 位小写十六进制）；首次登录成功后由后端自动升级为 BCrypt
-- 余额说明：余额已扣除历史订单中以「账户余额」支付的部分
--           李心(6)：初始 100.00 − 订单1(48.00) = 52.00
-- ============================================================

-- 管理员 + 商家账号 + 顾客账号
INSERT INTO t_user (id, username, password, nickname, phone, role, balance, create_time) VALUES
(1, 'admin',     '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', '系统管理员', '13800000000', 2, 0,     TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '09:00:00')),
(2, 'merchant1', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '张记快餐店', '13811111111', 1, 0,     TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '09:10:00')),
(3, 'merchant2', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '蜜语奶茶铺', '13822222222', 1, 0,     TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '09:11:00')),
(4, 'merchant3', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '山西面馆',   '13833333333', 1, 0,     TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '09:12:00')),
(5, 'merchant4', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '深夜烧烤吧', '13844444444', 1, 0,     TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '09:13:00')),
(6, 'lixin',     '4089139deea56956598e894fa399a74724db9ba5bec9cdebfdb52eab4f3a09ef', '李心',      '13901104076', 0, 52.00, TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '10:00:00')),
(7, 'user1',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '王小明',    '13911111111', 0, 50.00, TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '10:05:00')),
(8, 'user2',     '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '赵小红',    '13922222222', 0, 30.00, TIMESTAMP(CURDATE() - INTERVAL 15 DAY, '10:08:00'));

-- 店铺评分与评价表保持一致：评分由评价均分维护（见 OrderService.review）
INSERT INTO t_merchant (id, user_id, shop_name, shop_desc, logo, category, address, phone, rating, status, create_time) VALUES
(1, 2, '张记快餐店', '二十年老店，招牌卤肉饭口口相传', '/img/shop/zhangji.svg', '快餐便当', '保定市莲池区五四东路180号院1号楼', '0312-5071001', 4.7, 1, TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '09:00:00')),
(2, 3, '蜜语奶茶铺', '真茶真奶，鲜果现做', '/img/shop/miyu.svg', '奶茶甜点', '保定市莲池区五四东路180号院2号楼', '0312-5071002', 4.5, 1, TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '09:05:00')),
(3, 4, '山西面馆', '手工刀削面，一碗入魂', '/img/shop/shanxi.svg', '面食粥品', '保定市莲池区五四东路258号', '0312-5071003', 4.3, 1, TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '09:10:00')),
(4, 5, '深夜烧烤吧', '营业到凌晨2点，撸串好去处', '/img/shop/shenye.svg', '烧烤炸串', '保定市莲池区五四东路88号', '0312-5071004', 4.0, 1, TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '09:15:00'));

INSERT INTO t_category (id, merchant_id, name, sort) VALUES
(1, 1, '招牌主食', 1), (2, 1, '小食配菜', 2), (3, 1, '饮料酒水', 3),
(4, 2, '招牌奶茶', 1), (5, 2, '鲜榨果茶', 2), (6, 2, '甜品小点', 3),
(7, 3, '招牌面食', 1), (8, 3, '凉菜卤味', 2),
(9, 4, '烤串', 1), (10, 4, '烤素菜', 2), (11, 4, '酒水', 3);

-- sales 为导入前的历史累计销量；下方历史订单明细插入时由触发器 trg_item_sales 继续累加，
-- 因此导入完成后实际销量 = 此处数值 + 对应明细数量之和
-- 注：菜品23/24 的初始值已扣除演示订单15（状态5-已取消）的销量，
--     保证“取消订单不计销量”的口径与运行时 OrderService.cancel 的回滚逻辑一致
INSERT INTO t_dish (id, merchant_id, category_id, name, price, image, description, sales) VALUES
-- 张记快餐店
(1,  1, 1, '招牌卤肉饭',   16.00, '/img/dish/1.svg',  '秘制卤肉，肥而不腻，配溏心蛋', 328),
(2,  1, 1, '台式香肠饭',   15.00, '/img/dish/2.svg',  '现烤台式香肠，配腌制萝卜', 186),
(3,  1, 1, '照烧鸡腿饭',   18.00, '/img/dish/3.svg',  '整只去骨鸡腿，照烧汁慢煎', 245),
(4,  1, 2, '黄金炸鸡块',    8.00, '/img/dish/4.svg',  '外酥里嫩，6块装', 302),
(5,  1, 2, '爽口拍黄瓜',    6.00, '/img/dish/5.svg',  '现拍现拌，清脆爽口', 98),
(6,  1, 3, '冰镇酸梅汤',    5.00, '/img/dish/6.svg',  '古法熬制，解腻首选', 156),
(7,  1, 3, '柠檬红茶',      6.00, '/img/dish/7.svg',  '现切柠檬片，微甜', 87),
-- 蜜语奶茶铺
(8,  2, 4, '珍珠奶茶',     12.00, '/img/dish/8.svg',  '黑糖珍珠Q弹，三分糖推荐', 521),
(9,  2, 4, '厚芋泥啵啵奶', 16.00, '/img/dish/9.svg',  '荔浦芋头现蒸现捣', 289),
(10, 2, 5, '满杯百香果',   13.00, '/img/dish/10.svg', '整颗百香果+青橘', 176),
(11, 2, 5, '霸气橙子',     15.00, '/img/dish/11.svg', '鲜橙现榨，满满维C', 133),
(12, 2, 6, '杨枝甘露',     18.00, '/img/dish/12.svg', '芒果+西柚+西米', 208),
(13, 2, 6, '焦糖布丁',      9.00, '/img/dish/13.svg', '入口即化，蛋香浓郁', 121),
-- 山西面馆
(14, 3, 7, '刀削面(牛肉)', 17.00, '/img/dish/14.svg', '手工现削，牛肉汤底', 267),
(15, 3, 7, '西红柿鸡蛋面', 13.00, '/img/dish/15.svg', '家常味道，酸甜开胃', 194),
(16, 3, 7, '油泼扯面',     15.00, '/img/dish/16.svg', '热油泼辣子，香气扑鼻', 152),
(17, 3, 8, '老醋花生',     7.00, '/img/dish/17.svg', '下酒神器', 76),
(18, 3, 8, '凉拌木耳',     8.00, '/img/dish/18.svg', '酸辣爽脆', 65),
-- 深夜烧烤吧
(19, 4, 9,  '羊肉串(5串)',  20.00, '/img/dish/19.svg', '内蒙羔羊肉，现串现烤', 412),
(20, 4, 9,  '秘制烤鸡翅',  12.00, '/img/dish/20.svg', '奥尔良腌制，2只装', 233),
(21, 4, 9,  '烤五花',      15.00, '/img/dish/21.svg', '厚切五花，焦香四溢', 187),
(22, 4, 10, '烤金针菇',     8.00, '/img/dish/22.svg', '锡纸包裹，蒜香浓郁', 143),
(23, 4, 10, '烤茄子',       10.00, '/img/dish/23.svg', '整只茄子，蒜蓉粉丝', 127),
(24, 4, 11, '冰镇啤酒(330ml)', 6.00, '/img/dish/24.svg', '配烧烤绝了', 193);

INSERT INTO t_address (id, user_id, consignee, phone, detail, is_default) VALUES
(1, 6, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室', 1),
(2, 6, '李心',   '13901104076', '保定市莲池区五四东路96号院3单元502', 0),
(3, 7, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室', 1),
(4, 8, '赵小红', '13922222222', '河北大学五四路校区11号公寓楼1206室', 1);

-- 历史订单演示数据（覆盖全部 6 种订单状态，基于 CURDATE() 相对偏移，任意日期导入均有今日与本月统计）
-- 金额口径：total_amount = 该订单所有明细 subtotal 之和（与 OrderService.createOrder 一致）
INSERT INTO t_order (id, order_no, user_id, merchant_id, consignee, consignee_phone, delivery_address, total_amount, status, remark, pay_method, pay_time, finish_time, create_time) VALUES
(1,  'WM20261120120001', 6, 1, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  48.00, 4, '不要香菜', 1, TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:01:00'), TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:40:00'), TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:00:00')),
(2,  'WM20261121183001', 6, 2, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  28.00, 4, '少冰',     2, TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:31:00'), TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '19:05:00'), TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:30:00')),
(3,  'WM20261122190201', 7, 4, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室',  52.00, 4, '微辣',     2, TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:03:00'), TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:52:00'), TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:02:00')),
(4,  'WM20261123115501', 8, 3, '赵小红', '13922222222', '河北大学五四路校区11号公寓楼1206室', 24.00, 4, NULL,       3, TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '11:56:00'), TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '12:35:00'), TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '11:55:00')),
(5,  'WM20261124121501', 6, 1, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  18.00, 4, NULL,       2, TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:16:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:55:00'), TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:15:00')),
(6,  'WM20261125190001', 7, 2, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室',  37.00, 4, '加珍珠',   2, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:01:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:40:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:00:00')),
(7,  'WM20261125201001', 8, 3, '赵小红', '13922222222', '河北大学五四路校区11号公寓楼1206室', 21.00, 4, NULL,       3, TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:11:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:48:00'), TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:10:00')),
(8,  'WM20261126093001', 7, 4, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室',  29.00, 4, '多放孜然', 2, TIMESTAMP(CURDATE(), '09:31:00'), TIMESTAMP(CURDATE(), '10:12:00'), TIMESTAMP(CURDATE(), '09:30:00')),
(9,  'WM20261126102001', 6, 1, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  20.00, 4, '不要辣',   2, TIMESTAMP(CURDATE(), '10:21:00'), TIMESTAMP(CURDATE(), '10:58:00'), TIMESTAMP(CURDATE(), '10:20:00')),
(10, 'WM20261126114001', 7, 3, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室',  23.00, 4, NULL,       2, TIMESTAMP(CURDATE(), '11:41:00'), TIMESTAMP(CURDATE(), '12:20:00'), TIMESTAMP(CURDATE(), '11:40:00')),
(11, 'WM20261126123001', 6, 3, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  21.00, 0, NULL,    NULL, NULL,                              NULL,                              TIMESTAMP(CURDATE(), '12:30:00')),
(12, 'WM20261126130501', 6, 1, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  22.00, 1, '打包',     2, TIMESTAMP(CURDATE(), '13:06:00'), NULL,                              TIMESTAMP(CURDATE(), '13:05:00')),
(13, 'WM20261126132001', 8, 1, '赵小红', '13922222222', '河北大学五四路校区11号公寓楼1206室', 24.00, 2, NULL,       3, TIMESTAMP(CURDATE(), '13:21:00'), NULL,                              TIMESTAMP(CURDATE(), '13:20:00')),
(14, 'WM20261126134001', 6, 2, '李心',   '13901104076', '河北大学五四路校区20号公寓楼518室',  27.00, 3, '少糖',     2, TIMESTAMP(CURDATE(), '13:41:00'), NULL,                              TIMESTAMP(CURDATE(), '13:40:00')),
(15, 'WM20261125213001', 7, 4, '王小明', '13911111111', '河北大学五四路校区15号公寓楼301室',  22.00, 5, NULL,       2, NULL,                              NULL,                              TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '21:30:00'));

INSERT INTO t_order_item (order_id, dish_id, dish_name, price, quantity, subtotal) VALUES
(1, 1,  '招牌卤肉饭',    16.00, 2, 32.00),
(1, 4,  '黄金炸鸡块',     8.00, 2, 16.00),
(2, 8,  '珍珠奶茶',      12.00, 1, 12.00),
(2, 9,  '厚芋泥啵啵奶',  16.00, 1, 16.00),
(3, 19, '羊肉串(5串)',   20.00, 2, 40.00),
(3, 20, '秘制烤鸡翅',    12.00, 1, 12.00),
(4, 14, '刀削面(牛肉)',  17.00, 1, 17.00),
(4, 17, '老醋花生',       7.00, 1,  7.00),
(5, 3,  '照烧鸡腿饭',    18.00, 1, 18.00),
(6, 8,  '珍珠奶茶',      12.00, 2, 24.00),
(6, 10, '满杯百香果',    13.00, 1, 13.00),
(7, 15, '西红柿鸡蛋面',  13.00, 1, 13.00),
(7, 18, '凉拌木耳',       8.00, 1,  8.00),
(8, 21, '烤五花',        15.00, 1, 15.00),
(8, 22, '烤金针菇',       8.00, 1,  8.00),
(8, 24, '冰镇啤酒(330ml)', 6.00, 1,  6.00),
(9, 2,  '台式香肠饭',    15.00, 1, 15.00),
(9, 6,  '冰镇酸梅汤',     5.00, 1,  5.00),
(10, 16, '油泼扯面',     15.00, 1, 15.00),
(10, 18, '凉拌木耳',      8.00, 1,  8.00),
(11, 15, '西红柿鸡蛋面', 13.00, 1, 13.00),
(11, 18, '凉拌木耳',      8.00, 1,  8.00),
(12, 1,  '招牌卤肉饭',   16.00, 1, 16.00),
(12, 7,  '柠檬红茶',      6.00, 1,  6.00),
(13, 3,  '照烧鸡腿饭',   18.00, 1, 18.00),
(13, 5,  '爽口拍黄瓜',    6.00, 1,  6.00),
(14, 12, '杨枝甘露',     18.00, 1, 18.00),
(14, 13, '焦糖布丁',      9.00, 1,  9.00),
(15, 23, '烤茄子',       10.00, 1, 10.00),
(15, 24, '冰镇啤酒(330ml)', 6.00, 2, 12.00);

-- 注：以上明细插入会触发 trg_item_sales，在 t_dish.sales（历史累计销量）基础上继续累加

-- 评价数据（均为已完成订单，一单一评）
-- 店铺评分 rating 由评价均分维护：张记 4.7 / 蜜语 4.5 / 山西 4.3 / 深夜 4.0
INSERT INTO t_review (order_id, user_id, merchant_id, rating, content, create_time) VALUES
(1,  6, 1, 5, '卤肉饭太香了，溏心蛋绝配，回购第无数次！',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '13:00:00')),
(2,  6, 2, 5, '奶茶很香，芋泥超多，好评！',                 TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '19:30:00')),
(3,  7, 4, 4, '羊肉串味道不错，就是送得稍微慢了一点。',     TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '20:10:00')),
(4,  8, 3, 4, '面很筋道，汤底浓郁。',                       TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '13:00:00')),
(5,  6, 1, 5, '鸡腿饭分量足，赞一个。',                     TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '13:20:00')),
(6,  7, 2, 4, '果茶很新鲜，夏天喝绝了。',                   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:00:00')),
(7,  8, 3, 5, '西红柿鸡蛋面很家常，木耳爽脆。',             TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '21:00:00')),
(8,  7, 4, 4, '烤五花很香，金针菇也入味。',                 TIMESTAMP(CURDATE(), '10:30:00')),
(9,  6, 1, 4, '香肠饭中规中矩，酸梅汤解腻。',               TIMESTAMP(CURDATE(), '11:10:00')),
(10, 7, 3, 4, '油泼面很香，辣子够味。',                     TIMESTAMP(CURDATE(), '12:40:00'));

-- 订单状态审计日志演示数据（覆盖全部 15 笔历史订单的完整状态流转，共 62 条）
INSERT INTO t_order_status_log (order_id, from_status, to_status, operator_id, operator_role, remark, create_time) VALUES
-- 订单 1~10（已完成：下单 -> 支付 -> 接单 -> 出餐 -> 确认收货）
(1,  NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:00:00')),
(1,  0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:01:00')),
(1,  1,    2, 2, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:03:00')),
(1,  2,    3, 2, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:18:00')),
(1,  3,    4, 6, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 6 DAY, '12:40:00')),
(2,  NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:30:00')),
(2,  0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:31:00')),
(2,  1,    2, 3, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:33:00')),
(2,  2,    3, 3, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '18:45:00')),
(2,  3,    4, 6, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 5 DAY, '19:05:00')),
(3,  NULL, 0, 7, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:02:00')),
(3,  0,    1, 7, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:03:00')),
(3,  1,    2, 5, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:06:00')),
(3,  2,    3, 5, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:28:00')),
(3,  3,    4, 7, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 4 DAY, '19:52:00')),
(4,  NULL, 0, 8, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '11:55:00')),
(4,  0,    1, 8, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '11:56:00')),
(4,  1,    2, 4, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '11:58:00')),
(4,  2,    3, 4, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '12:14:00')),
(4,  3,    4, 8, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '12:35:00')),
(5,  NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:15:00')),
(5,  0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:16:00')),
(5,  1,    2, 2, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:18:00')),
(5,  2,    3, 2, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:34:00')),
(5,  3,    4, 6, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '12:55:00')),
(6,  NULL, 0, 7, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:00:00')),
(6,  0,    1, 7, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:01:00')),
(6,  1,    2, 3, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:03:00')),
(6,  2,    3, 3, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:16:00')),
(6,  3,    4, 7, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '19:40:00')),
(7,  NULL, 0, 8, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:10:00')),
(7,  0,    1, 8, 0, '支付成功',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:11:00')),
(7,  1,    2, 4, 1, '商家接单',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:14:00')),
(7,  2,    3, 4, 1, '商家出餐',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:28:00')),
(7,  3,    4, 8, 0, '确认收货',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '20:48:00')),
(8,  NULL, 0, 7, 0, '创建订单',   TIMESTAMP(CURDATE(), '09:30:00')),
(8,  0,    1, 7, 0, '支付成功',   TIMESTAMP(CURDATE(), '09:31:00')),
(8,  1,    2, 5, 1, '商家接单',   TIMESTAMP(CURDATE(), '09:34:00')),
(8,  2,    3, 5, 1, '商家出餐',   TIMESTAMP(CURDATE(), '09:50:00')),
(8,  3,    4, 7, 0, '确认收货',   TIMESTAMP(CURDATE(), '10:12:00')),
(9,  NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE(), '10:20:00')),
(9,  0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE(), '10:21:00')),
(9,  1,    2, 2, 1, '商家接单',   TIMESTAMP(CURDATE(), '10:23:00')),
(9,  2,    3, 2, 1, '商家出餐',   TIMESTAMP(CURDATE(), '10:38:00')),
(9,  3,    4, 6, 0, '确认收货',   TIMESTAMP(CURDATE(), '10:58:00')),
(10, NULL, 0, 7, 0, '创建订单',   TIMESTAMP(CURDATE(), '11:40:00')),
(10, 0,    1, 7, 0, '支付成功',   TIMESTAMP(CURDATE(), '11:41:00')),
(10, 1,    2, 4, 1, '商家接单',   TIMESTAMP(CURDATE(), '11:43:00')),
(10, 2,    3, 4, 1, '商家出餐',   TIMESTAMP(CURDATE(), '11:58:00')),
(10, 3,    4, 7, 0, '确认收货',   TIMESTAMP(CURDATE(), '12:20:00')),
-- 订单 11~15（待支付 / 待接单 / 制作中 / 配送中 / 已取消）
(11, NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE(), '12:30:00')),
(12, NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE(), '13:05:00')),
(12, 0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE(), '13:06:00')),
(13, NULL, 0, 8, 0, '创建订单',   TIMESTAMP(CURDATE(), '13:20:00')),
(13, 0,    1, 8, 0, '支付成功',   TIMESTAMP(CURDATE(), '13:21:00')),
(13, 1,    2, 2, 1, '商家接单',   TIMESTAMP(CURDATE(), '13:23:00')),
(14, NULL, 0, 6, 0, '创建订单',   TIMESTAMP(CURDATE(), '13:40:00')),
(14, 0,    1, 6, 0, '支付成功',   TIMESTAMP(CURDATE(), '13:41:00')),
(14, 1,    2, 3, 1, '商家接单',   TIMESTAMP(CURDATE(), '13:43:00')),
(14, 2,    3, 3, 1, '商家出餐',   TIMESTAMP(CURDATE(), '13:55:00')),
(15, NULL, 0, 7, 0, '创建订单',   TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '21:30:00')),
(15, 0,    5, 7, 0, '用户取消订单', TIMESTAMP(CURDATE() - INTERVAL 1 DAY, '21:35:00'));

-- 购物车演示数据（顾客 lixin 的两组待结算商品，余额 52.00 足以支付）
INSERT INTO t_cart (user_id, merchant_id, dish_id, quantity) VALUES
(6, 1, 1, 1),
(6, 1, 6, 2),
(6, 2, 8, 1),
(6, 2, 13, 1);
