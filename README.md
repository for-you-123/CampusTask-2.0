# CampusTask 2.0 — 校园任务协作 API

CampusTask 是一个面向校园任务发布、领取和协作的 Java 后端 API。2.0 在原有个人任务管理与 JWT 认证的基础上增加校园任务市场和审核流程。项目采用 Java 17、Spring Boot 3.3.5、Spring MVC、Spring Security、JPA、MySQL 和 JUnit 5 / Mockito / MockMvc。未升级框架版本、未引入 Redis 或微服务。

## 业务流程

学生登录 → 浏览校园任务 → 领取 → 提交成果 → 发布者审核 → 通过；驳回后可在截止时间前重新提交。未提交或被驳回的领取可取消并归还名额。

- `task` 包：个人任务、用户、认证；原有源码未改动。
- `market` 包：发布、浏览、领取、取消、提交、审核。
- 不直接返回含用户实体的校园任务响应；用户 ID 来自认证上下文。

## 打开与验证

解压到新目录，在 IDEA 中打开该目录（包含 `pom.xml`）。选用 JDK 17，重新加载 Maven 依赖。保留旧项目，不覆盖它。

```powershell
mvn -B test
```

预期执行 49 个常规测试方法（以实际 Surefire 报告为准）。`MarketClaimMySqlIT` 不在默认测试名匹配范围中，需要显式运行。项目附带 Maven Wrapper，也可用 `./mvnw` / `.\mvnw.cmd`。

### 本地验证结果（2026-12-04）

| 测试 | 通过 | 失败 | 异常 | 跳过 | Maven 总耗时 |
|---|---:|---:|---:|---:|---:|
| `mvn -B test` | 49 | 0 | 0 | 0 | 14.947 s |
| `mvn -B -Dtest=MarketClaimMySqlIT test` | 8 | 0 | 0 | 0 | 13.585 s |

以上为 Windows 11、JDK 17、Maven 3.9.16 和本地 MySQL 8.0 环境中的两次实际运行结果，非性能基准。详细范围及限制见 `docs/VERIFICATION.md`。

## 运行服务

设置 `DB_URL`（默认 `jdbc:mysql://localhost:3306/campus_task`）、`DB_USER`（默认 root）、`DB_PASSWORD` 和 `JWT_SECRET_BASE64`（随机至少 32 字节密钥的 Base64 编码）。不要提交数据库密码或 JWT 密钥。IDEA 运行配置与 PowerShell 环境变量各自独立。先使用新建的开发数据库运行，不要直接迁移有价值的旧数据。

当前仍沿用 `ddl-auto=update`，仅适合学习开发。已有 `task_claims` 表且 `status` 列为旧 MySQL ENUM 时，先备份并阅读 `db/market_claim_status_upgrade.sql`，在测试数据库验证升级。旧用户表迁移说明见 `db/README.txt`。

## API

除登录、注册外，均需要 `Authorization: Bearer <token>`。校园任务的浏览对象是已认证用户，不会公开原私人任务。请求中的用户 ID 不作为权限依据。

| 方法 | 路径 | 功能 |
|---|---|---|
| POST | /users | 注册 |
| POST | /auth/login | 登录 |
| GET | /auth/me | 当前用户 |
| GET / POST | /tasks | 个人任务列表 / 创建 |
| GET | /tasks/page | 个人任务分页 |
| GET / PUT / DELETE | /tasks/{id} | 个人任务详情 / 修改 / 删除 |
| PATCH | /tasks/{id}/status | 更新个人任务状态 |
| POST | /market/tasks | 发布校园任务 |
| GET | /market/tasks?page=0&size=20 | 分页浏览可领取任务 |
| GET | /market/tasks/{postingId} | 校园任务详情 |
| POST | /market/tasks/{postingId}/claims | 领取任务 |
| GET | /market/tasks/{postingId}/claims/mine | 查看自己的领取详情 |
| GET | /market/tasks/{postingId}/claims | 发布者分页查看领取记录 |
| POST | /market/tasks/{postingId}/claims/{claimId}/cancel | 领取者取消 |
| POST | /market/tasks/{postingId}/claims/{claimId}/submit | 领取者提交 |
| POST | /market/tasks/{postingId}/claims/{claimId}/review | 发布者审核 |

提交请求示例：`{"content":"已完成设备搬运"}`；审核请求示例：`{"approved":true,"note":"验收通过"}`。

## 状态和一致性

`CLAIMED → SUBMITTED → APPROVED / REJECTED`；`REJECTED → SUBMITTED`（截止前）；`CLAIMED / REJECTED → CANCELLED`。取消后不能再次领取同一任务（保留唯一领取记录及历史；未来若需要重领需设计新的状态迁移）。已审核通过的任务占用名额，不将它当作取消。截止后不再允许提交，但允许发布者审核此前提交。校园任务发布状态目前仅有 `OPEN`，是否可领取还由截止时间和名额判断。

领取使用数据库原子条件更新和联合唯一约束；扣名额和保存领取记录在同一个事务中执行。取消、提交、审核先锁任务记录、再锁领取记录。不是 JVM 本地锁，因此设计上不依赖单个 Java 进程；已通过独立 MySQL 测试库的 8 个集成用例；尚未进行长时间压力测试或分布式部署验证。最重要的不变量：`total_slots - remaining_slots = 非 CANCELLED 的领取记录数量`。

## ReproOS 联动准备

`MarketClaimMySqlIT` 提供 8 项显式运行的真实 MySQL 测试，其中 5 项涉及并发竞争。使用独立的 `campustask_claim_test` 数据库和专用账号；禁止复用正式数据库。配置见 `docs/REPROOS.md`。

WSL / Linux 单场景执行入口：

```bash
bash scripts/run-reproos-case.sh twoUsersRaceForLastSlot
```

脚本保留 Maven 退出码、测试日志、JUnit XML（如有）及源码指纹。它只是被测项目的命令入口，不是已经完成的 ReproOS RC13 集成，也没有声称能复现真实偶发故障。不要在同一个工作目录并行运行多个 `clean test`。

## GitHub 与后续

当前源码包不携带 `.git`、IDEA 缓存、编译产物、真实密码或旧测试结果。常规及 MySQL 集成测试已通过；建议将更新合并到原 GitHub 仓库的独立开发分支，审查后提交，保留既有 Git 历史。旧项目历史资料见 `docs/HISTORICAL_DAY32.md`。

后续优先：真实 JWT 端到端验证；Linux 环境稳定测试；ReproOS RC13 接入及对照实验。当前不包含文件上传、消息通知、积分、任务发布后的编辑/关闭及提交完整版本历史，也未完成生产级数据库迁移和部署安全。
