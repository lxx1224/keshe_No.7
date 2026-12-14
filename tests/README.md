# 自动化测试套件说明

本目录包含“校园外卖订餐系统（乐享外卖）”的集成与并发回归测试脚本（由第 7 组测试与质量保障团队整理验证）；后端单元/切片测试位于 `backend/src/test/java/`。

## 1. 后端 JUnit 5 + Mockito 单元测试（无需启动外部数据库）

```bash
cd backend
mvn test
```

覆盖范围：
- `PasswordUtilsTest`：BCrypt 随机盐加密、校验、兼容历史 SHA-256 升级识别与异常输入防护
- `JwtUtilsTest`：JWT 生成、验签、载荷提取、篡改拦截与过期拦截
- `UserServiceTest`：注册校验、登录认证、SHA-256 自动升级 BCrypt、禁用拦截、个人资料与改密校验
- `OrderServiceTest`：下单事务、非法支付方式/歇业商家/空购物车/下架菜品拦截、余额扣款与并发条件更新、取消退款与销量回滚、接单出餐确认收货与重复评价拦截
- `JwtInterceptorTest`：OPTIONS 预检放行、未登录 401、被禁用账号旧令牌立即 401、角色越权 403 控制

## 2. Python 全链路接口、并发与权限回归测试（需先导入演示库并启动后端）

默认连接 `http://127.0.0.1:8080/api`，可通过环境变量 `API_BASE` 切换（如 Nginx 代理地址 `http://127.0.0.1:8081/api` 或服务器地址）。

> 注意：接口回归脚本会真实写入测试订单并变更部分数据，建议在刚重新导入 `database/waimai_db.sql` 的测试库上依次运行：

```bash
# 1) 核心全角色 276 项接口断言回归
python tests/api_test.py

# 2) 审计日志/按月存储过程/校验增强 12 项断言
python tests/extended_test.py

# 3) 双线程并发重复下单 FOR UPDATE 行锁验证
python tests/concurrency_test.py

# 4) 账号禁用旧令牌实时失效验证
python tests/disable_test.py
```
