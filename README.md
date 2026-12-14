# 乐享外卖 —— 校园外卖订餐系统

> 2026 数据库原理课程设计 · 河北大学数学与信息科学学院 · 第 7 组（自拟课题）
> 组长：杜雨茁｜成员：李心、李亚绪｜指导教师：陈昊

一个前后端分离的校园外卖订餐系统，包含 **顾客点餐端**、**商家工作台**、**管理员控制台** 三套界面，
覆盖从浏览商家、加购下单、支付接单、出餐配送到确认收货评价的完整业务闭环。

## 团队分工

| 成员 | 角色 | 主要负责工作 | 贡献占比 |
|---|---|---|---|
| 杜雨茁 | 组长 / 项目经理 / 需求分析 | 进度统筹、需求规格与选题申报、顾客端 Vue 页面及交互、答辩汇报组织 | 33% |
| 李心 | DBA / 核心后端开发工程师 | E-R 建模与 3NF 规范化、MySQL 约束/索引/视图/触发器/存储过程/备份恢复、`OrderService` 事务并发锁、BCrypt+JWT 与服务器部署 | 34% |
| 李亚绪 | 后端/前端联调开发 / 测试 QA | 商家端与管理端看板/审计联调、JUnit 5 单元测试与 288 断言接口/并发自动化回归、缺陷闭环与 AI 使用记录汇总 | 33% |

---

## 一、技术栈

| 层次 | 技术 | 版本 |
|---|---|---|
| 数据库 | MySQL（InnoDB / utf8mb4） | 9.7 |
| 后端 | Java + Spring Boot + MyBatis-Plus | 17 / 2.7.18 / 3.5.3.1 |
| 鉴权 | Hutool JWT（HS256）+ 拦截器角色校验 | hutool-all 5.8.27 |
| 前端 | Vue + Vue Router + Pinia + Element Plus + ECharts | 3.5 / 4.5 / 2.3 / 2.9 / 5.6 |
| 构建 | Vite | 5.4 |
| 部署 | Nginx（静态托管 + /api 反向代理） | 1.28.0 |

后端共 **8 个控制器、47 个 RESTful 接口**，按 `/api/{模块}` 划分；前端共 **19 个页面组件**。

---

## 二、目录结构

```
校园外卖订餐系统/
├── backend/                     后端 Spring Boot 工程
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/waimai/
│       │   ├── WaimaiApplication.java    启动类
│       │   ├── common/                   统一返回 Result、业务异常、全局异常处理、JWT 拦截器
│       │   ├── config/                   Web 配置（跨域、拦截器注册）、MyBatis-Plus 分页插件
│       │   ├── controller/               8 个控制器，共 47 个接口
│       │   ├── entity/                   10 个实体，与 10 张表一一对应
│       │   ├── mapper/                   10 个 Mapper（MyBatis-Plus）
│       │   ├── service/                  OrderService（事务化下单）、UserService
│       │   └── utils/                    JwtUtils
│       └── resources/application.yml     端口、数据源、JWT 配置
├── database/
│   ├── waimai_db.sql            一键建库脚本（表 / 视图 / 触发器 / 存储过程 / 演示数据与审计日志）
│   ├── grant_privileges.sql     数据库最小权限授权脚本（业务账号 waimai_app 与只读账号 waimai_analyst）
│   ├── backup_restore.bat       Windows 交互式数据库备份与恢复菜单（调用 scripts/backup_restore.ps1）
│   ├── backup_restore.sh        Linux 服务器逻辑备份与恢复脚本（支持 crontab 定时热备）
│   └── scripts/backup_restore.ps1 PowerShell 数据库备份与恢复逻辑
├── tests/
│   ├── README.md                自动化测试运行说明
│   ├── api_test.py              全角色 276 项 RESTful 接口断言回归测试
│   ├── extended_test.py         审计日志、按月存储过程、格式校验等 12 项增强测试
│   ├── concurrency_test.py      双线程并发创建订单 FOR UPDATE 行锁验证
│   └── disable_test.py          账号禁用后旧 JWT 令牌实时失效验证
├── frontend/                    前端 Vue 工程
│   ├── src/
│   │   ├── api/index.js         axios 实例 + token 注入 + 统一错误处理
│   │   ├── router/index.js      路由表 + 登录/角色守卫
│   │   ├── store/auth.js        Pinia 登录态
│   │   └── views/
│   │       ├── user/            顾客端 9 个页面
│   │       ├── merchant/        商家端 6 个页面
│   │       └── admin/           管理员端 4 个页面
│   ├── public/img/              菜品与店铺插图（SVG）
│   └── vite.config.js           开发服务器端口 5173 + /api 代理到 8080
└── deploy/                      部署与运维
    ├── start.bat                启动 nginx（http://localhost:8081）
    ├── stop.bat                 优雅停止 nginx
    ├── rebuild.bat              重新构建前端并同步到 nginx 静态目录
    └── nginx/                   独立 nginx 1.28.0 实例（conf/nginx.conf、html/waimai）
```

---

## 三、运行步骤

### 1. 准备数据库

在 MySQL 9.7 中执行建库脚本（脚本自带 `DROP DATABASE IF EXISTS`，可重复执行）：

```bash
mysql -u root -p < database/waimai_db.sql
```

脚本会创建数据库 `waimai_db`、10 张表（含订单状态日志表）、1 个视图、2 个触发器、1 个存储过程，以及覆盖角色、状态、金额、数量、评分等字段的 **CHECK 约束**（共 21 个）和面向查询的复合索引，并写入演示数据：
8 个账号、4 家店铺、24 个菜品、15 笔覆盖全部 6 种订单状态的订单及 30 条明细、10 条评价、62 条历史订单状态审计日志、4 条购物车记录。演示订单采用相对当前日期的动态时间戳，任意日期导入均可立即展示今日与本月经营统计。

> 可选执行 `database/grant_privileges.sql` 为数据库创建遵循最小权限原则的 `waimai_app`（仅 DML + `EXECUTE`）与 `waimai_analyst`（仅报表只读）账号。

> 脚本开头已加 `SET NAMES utf8mb4;`，在 GBK 控制台下导入也不会中文乱码。

> **修改连接配置与服务器部署**：`application.yml` 默认连接 `localhost:3306/waimai_db`，支持环境变量覆盖：
> `DB_HOST`、`DB_PORT`、`DB_NAME`、`DB_USER`、`DB_PASSWORD`、`SERVER_PORT`、`JWT_SECRET`、`CORS_ORIGINS`。
> 部署至服务器或虚拟机时建议通过环境变量注入数据库密码、生产 `JWT_SECRET` 与前端域名白名单，无需修改源码。

### 2. 数据库备份与恢复

- **Windows 一键备份/恢复**：双击 `database/backup_restore.bat`，支持全量热备（`mysqldump --single-transaction --routines --triggers --events`）、仅结构备份、恢复与历史备份查看。
- **Linux 服务器定时热备**：使用 `database/backup_restore.sh backup` 执行一致性热备并自动清理 14 天前旧归档，也可配置 `crontab` 每日凌晨自动备份。

### 3. 自动化测试

- **后端 JUnit 5 单元测试**（无需外部 MySQL）：`cd backend && mvn test`（覆盖密码加密迁移、JWT 签发校验、注册登录、事务下单、余额条件扣款、取消退款、角色权限隔离共 19 个用例）。
- **全链路接口与并发回归**：启动后端并导入 `waimai_db.sql` 后，按 `tests/README.md` 依次执行 `api_test.py`、`extended_test.py`、`concurrency_test.py`、`disable_test.py`。

### 4. 启动后端

用 IDEA 打开 `backend` 目录（或 `backend/pom.xml`），等待 Maven 依赖下载完成后，
运行 `com.waimai.WaimaiApplication`。启动成功后监听 **8080** 端口。

> 命令行方式（需已安装 Maven）：`cd backend && mvn spring-boot:run`

### 5. 启动前端

**方式 A —— 生产部署（推荐，一条链路最接近交付形态）**

```bash
cd deploy
rebuild.bat     # 构建前端并把 dist 复制到 nginx 静态目录
start.bat       # 启动 nginx
```

浏览器访问 **<http://localhost:8081>** 。

**方式 B —— 开发调试（改代码热更新）**

```bash
cd frontend
npm install
npm run dev
```

浏览器访问 **<http://localhost:5173>** （Vite 会把 `/api` 代理到 8080）。

---

## 四、演示账号

| 角色 | 用户名 | 密码 | 说明 |
|---|---|---|---|
| 管理员 | `admin` | `admin123` | 平台总览、用户管理、商家管理、订单总览 |
| 商家 | `merchant1` | `123456` | 张记快餐店；另有 `merchant2` ~ `merchant4`，密码同为 `123456` |
| 顾客 | `lixin` | `lixin123` | 余额 52.00 元（初始 100.00 元，已支付一笔 48.00 元的历史订单）；另有 `user1` / `user2`，密码同为 `123456` |

密码使用 **BCrypt** 存储，不保存明文；为兼容旧数据，登录成功时会把历史 SHA-256 摘要自动升级为 BCrypt。

---

## 五、数据库设计要点

- **10 张表**：`t_user`、`t_merchant`、`t_category`、`t_dish`、`t_address`、`t_cart`、`t_order`、`t_order_item`、`t_review`、`t_order_status_log`，全部 InnoDB 并定义主键、外码与 **CHECK 约束**（角色/状态枚举、金额非负、价格大于 0、数量大于 0、评分 1~5 等）。
- **3NF**：所有字段原子；非主属性完全函数依赖于主码；用户资料、菜品资料独立成表，订单表以**快照**方式冗余收货人信息与成交单价，避免传递依赖并保证历史订单不受后续修改影响。
  `t_cart.merchant_id` 是为“按店铺分组查询”保留的反规范化字段；已通过 `t_dish(id, merchant_id)` 唯一键与 `t_cart(dish_id, merchant_id)` 复合外键保证它与菜品所属商家一致。
- **索引**：`uk_user_username`、`uk_merchant_user`、`idx_dish_merchant_status_sales`（店铺+状态+销量）、`idx_address_user`、`uk_cart_user_dish`（同一用户同一菜品仅一条）、`uk_order_no`、`idx_order_user_time`、`idx_order_merchant_status_time`、`idx_order_create_time`、`idx_item_order`、`idx_review_merchant_time`、`uk_review_order`（一单仅一评）。
- **视图** `v_merchant_stat`：汇总各商家的订单数、营业额、评价数与平均评分，供管理员看板查询。
- **触发器** `trg_item_sales`：订单明细插入后自动累加菜品销量；取消订单时由 `OrderService.cancel` 回滚销量，保证“取消订单不计销量”。`trg_dish_off_clear_cart`：菜品下架后自动从所有购物车中移除。
- **存储过程** `sp_merchant_month_sales`：用日期范围（而非 `DATE_FORMAT` 包裹列）统计指定商家某月份的订单数、总营业额与完成单数，便于使用索引。
- **审计日志** `t_order_status_log`：记录订单每次状态流转（原状态、新状态、操作人、角色、说明），管理员可通过 `/api/admin/orders/{id}/logs` 查询。

---

## 六、核心实现说明

| 关注点 | 做法 |
|---|---|
| 下单事务 | `OrderService.createOrder` 标注 `@Transactional(rollbackFor = Exception.class)`，订单、订单明细插入与购物车清空要么全成功、要么全回滚；**先校验菜品并算出总额再落库**，避免触发 `total_amount` 非空约束；购物车行使用 `SELECT ... FOR UPDATE` 锁定，防止并发重复下单 |
| 支付校验 | 下单与支付两个入口都校验 `payMethod` 只能是 1/2/3，拒绝非法支付方式写入；余额支付在事务内条件扣减，防止超扣与并发重复扣款 |
| 取消退款 | 待支付/待接单可取消；已支付且支付方式为余额时自动原路退款；同时回滚下单时累加的菜品销量 |
| 密码安全 | 新密码使用 BCrypt 存储；旧 SHA-256 摘要登录成功后自动升级，用户无感知 |
| 登录鉴权 | 登录成功签发 JWT（载荷含 userId、role，有效期 72 小时）；`JwtInterceptor` 统一校验签名与过期时间，回查账号状态使被禁用账号的旧令牌立即失效，并按路径前缀做角色鉴权：`/api/admin/**` 需管理员、`/api/merchant/**` 需商家 |
| 跨域 | CORS 白名单由 `waimai.cors.allowed-origins`/`CORS_ORIGINS` 配置，默认只允许本机 8081、5173 |
| 状态审计 | 下单、支付、取消、接单、出餐、确认收货都会写入 `t_order_status_log`，便于追踪订单流转 |
| 菜品删除 | 菜品已被历史订单引用时自动转为下架，保留历史订单数据；未被订单引用时先清理购物车引用再物理删除，避免 `fk_cart_dish` 外键报错 |
| 营业状态 | `0=平台下架`（首页隐藏、不可下单）、`1=营业中`（可见、可下单）、`2=休息中`（可见、不可下单）；商家可在 1/2 间切换，平台管理员可设置 0/1/2 |
| 参数健壮性 | 购物车数量、订单状态等参数缺失或类型非法时返回友好提示；`GlobalExceptionHandler` 额外捕获参数绑定与重复键异常，不再一律压成 500 |
| 防 SQL 注入 | 全部数据库访问走 MyBatis-Plus 的 `#{}` 参数绑定或 Lambda 条件构造器，无字符串拼接 SQL |
| 统一返回 | 所有接口返回 `{ code, msg, data }`；业务异常由 `GlobalExceptionHandler` 转换为友好提示，未知异常统一返回"系统异常，请稍后重试" |
| 前端鉴权 | axios 请求拦截器自动附加 `Authorization: Bearer <token>`；响应拦截器遇 `code !== 200` 弹提示，遇 401 清空本地登录态并跳转登录页 |
| 路由守卫 | `router.beforeEach` 校验登录态与 `meta.role`，未登录跳登录页并记录 `redirect`，角色不符时重定向到各自首页 |

---

## 七、常见问题

| 现象 | 原因与处理 |
|---|---|
| 页面能打开但数据全部报错 | 后端未启动或 8080 端口未监听；先运行 `WaimaiApplication` |
| 打开 8081 无响应 | nginx 未启动，执行 `deploy/start.bat`；或端口被占用 |
| 刷新 `/login` 等非首页路径 404 | nginx 缺少 `try_files $uri $uri/ /index.html;` 回退（本项目已配置） |
| 登录提示"用户名或密码错误" | 数据库未导入演示数据，或密码大小写不符 |
| 修改前端代码后页面没变化 | 部署模式下需重新构建：`deploy/rebuild.bat` |
| 图表区域空白 | 图表容器被 `v-if` 延迟渲染，需在数据就绪后初始化实例（项目已处理） |

---

## 八、完善与加固记录

- 修复非法支付方式绕过：下单/支付入口统一校验 `payMethod ∈ {1,2,3}`，非法值不再写入订单。
- 修复并发重复下单：下单事务对购物车行加 `FOR UPDATE` 锁，同一购物车并发提交只会生成一笔订单。
- 修复“取消订单仍计销量”：取消时按明细回滚 `t_dish.sales`，种子数据中已取消订单的销量也已扣除。
- 修复购物车中菜品无法删除：无历史订单时先清理 `t_cart` 引用再物理删除。
- 统一营业状态语义：`0` 下架、`1` 营业中、`2` 休息中；休息中店铺可见但不可下单，商家可自行切换 1/2。
- 订单列表补齐 `finishTime`；管理端订单列表显示店铺名、支持行展开查看收货快照与菜品明细，状态日志弹窗展示操作人角色标签；下单后刷新购物车角标。
- 顾客端店铺详情页新增「顾客评价」标签页，直接展示多表关联评价记录；「我的订单」页支持待支付与待接单订单取消（余额支付自动原路退款）并增加二次确认；商家看板支持按月切换调用存储过程 `sp_merchant_month_sales`。
- 消除 `OrderService` 中 `.setSql` 拼接，改为 Mapper `@Update` 参数化 `#{}` 更新；补充注册与个人资料的手机号/邮箱格式校验；支持 `JWT_SECRET` 环境变量覆盖；修复管理员端饼图标签截断与图例重叠。
- 补充数据库 21 个 CHECK 约束、复合索引、最小权限授权脚本 `grant_privileges.sql`，密码列扩容至 `VARCHAR(100)`，并为 15 笔演示订单补全 62 条初始状态审计日志与相对当前日期的动态时间。
- 密码升级为 BCrypt（兼容旧 SHA-256 并首次登录自动迁移）；CORS 改为可配置白名单。
- 用复合外键约束 `t_cart(dish_id, merchant_id) → t_dish(id, merchant_id)`，保证反规范化字段一致；评价均分改为数据库 `AVG` 聚合；前端构建按 vue/element/echarts 拆包。

## 九、相关交付文档

| 文档 | 说明 |
|---|---|
| `../校园外卖订餐系统-第7组/3_设计报告/` | 第 7 组课程设计报告（Word 版） |
| `../校园外卖订餐系统-第7组/4_测试报告/` | 独立课程设计测试报告（含 JUnit 5 与 288 项集成回归实测及缺陷闭环） |
| `../校园外卖订餐系统-第7组/5_AI使用记录表/` | 第 7 组《AI 使用记录表》（附录 A 合规记录） |
| `../校园外卖订餐系统-第7组/6_答辩材料/` | 14 页答辩汇报 PPT（PPTX）与 5 分钟演示视频分镜逐字稿 |
| `../校园外卖订餐系统-第7组/8_过程文档（自拟课题附件）/` | 附录 B 选题申请表与附录 C 里程碑检查记录表 |
