-- ============================================================
-- 2026 数据库原理课程设计：校园外卖订餐系统（乐享外卖）
-- 数据库用户与最小权限授权脚本（可选，需以 root 执行）
-- 第 7 组：杜雨茁、李心、李亚绪
-- 说明：遵循最小权限原则，将业务运行账号、只读报表账号与管理员 root 隔离
-- ============================================================

-- 1. 创建应用业务账号：仅授予 waimai_db 的 DML 与存储过程执行权限，禁止 DDL/DROP/GRANT
CREATE USER IF NOT EXISTS 'waimai_app'@'%' IDENTIFIED BY 'Waimai@2026App';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE
    ON waimai_db.*
    TO 'waimai_app'@'%';

-- 2. 创建统计分析只读账号：仅授予经营统计视图与订单/评价/菜品只读查询权限
CREATE USER IF NOT EXISTS 'waimai_analyst'@'%' IDENTIFIED BY 'Waimai@2026Read';
GRANT SELECT ON waimai_db.v_merchant_stat TO 'waimai_analyst'@'%';
GRANT SELECT ON waimai_db.t_merchant      TO 'waimai_analyst'@'%';
GRANT SELECT ON waimai_db.t_dish          TO 'waimai_analyst'@'%';
GRANT SELECT ON waimai_db.t_order         TO 'waimai_analyst'@'%';
GRANT SELECT ON waimai_db.t_order_item    TO 'waimai_analyst'@'%';
GRANT SELECT ON waimai_db.t_review        TO 'waimai_analyst'@'%';

FLUSH PRIVILEGES;

-- 3. 权限核验语句（可选查看）
-- SHOW GRANTS FOR 'waimai_app'@'%';
-- SHOW GRANTS FOR 'waimai_analyst'@'%';
