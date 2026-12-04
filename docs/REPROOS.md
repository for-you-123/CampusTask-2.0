# ReproOS 接入准备（尚未完成真实接入）

## 1. 测试数据库

请使用独立的 MySQL 8 实例或专用测试库；数据库固定为 `campustask_claim_test`，地址 `127.0.0.1:3306`。MySQL 管理员在本地创建数据库并为专用测试账号授予仅该库的权限。不要使用正式业务数据库密码。

```sql
CREATE DATABASE IF NOT EXISTS campustask_claim_test CHARACTER SET utf8mb4;
```

设置 `CAMPUS_CLAIM_TEST_USER` 和 `CAMPUS_CLAIM_TEST_PASSWORD` 环境变量。测试自动生成一次性 JWT 密钥，固定覆盖数据源配置；清理仅针对本次测试创建的记录。首次运行使用空的专用库。若沿用此前旧测试库，先检查领取状态列及 `db/market_claim_status_upgrade.sql`。

## 2. 先运行全部真实数据库测试

```bash
mvn -B -Dtest=MarketClaimMySqlIT test
```

期望 8 个用例，无失败/错误/跳过；实际 Maven/JUnit XML 为准。测试类不使用 Mockito 模拟数据库。

| 用例 | 验证内容 |
|---|---|
| twoUsersRaceForLastSlot | 两人争一个名额，恰好一人成功 |
| sameUserConcurrentRequestsCannotClaimTwice | 重复请求仅产生一条领取记录 |
| sixUsersRaceForThreeSlots | 六人争三个名额，恰好三人成功 |
| rollbackRestoresSlotAndRemovesClaim | 外层事务失败，名额和领取记录均回滚 |
| cancelRestoresSlotAndAnotherUserCanClaim | 取消归还名额，另一人可领取 |
| submitRejectResubmitApprovePersistsAcrossTransactions | 多次事务间的业务状态持久化 |
| concurrentCancelAndSubmitHaveExactlyOneWinner | 取消与提交竞争，最终状态和名额一致 |
| concurrentReviewsCannotBothSucceed | 两个审核请求只有一个成功 |

## 3. 最小联动入口

```bash
bash scripts/run-reproos-case.sh twoUsersRaceForLastSlot
```

输出目录 `evidence/<case>-<随机后缀>/`：`environment.txt`（JDK、Maven、内核、源码文件 SHA256，若有 Git 则记录版本和状态）、`maven.log`、`maven-exit.txt`、`surefire-reports/`（如果 Maven 生成）。脚本按 Maven 退出码退出。归档前检查日志是否包含敏感信息，不公开业务环境配置。脚本没有自动安装 MySQL，也不清理业务库。

## 4. 接入 RC13 的实验设计

先验证 Windows 和 WSL/Linux 无扰动运行均成功，再将上述命令作为 RC13 的被测命令（需要按 RC13 实际 CLI/配置核实，不猜测参数）。每轮独立记录源码、环境、测试 ID、CPU/调度扰动条件、退出码和报告。可使用 perf / JFR 采集运行证据，但应在本地确认权限和事件支持。每个实验独立工作目录或串行运行，避免 Maven clean 干扰。

无扰动成功、扰动后成功也是有效负结果。只有真实复现、排除环境故障并有证据支持时才称为故障复现；不能将主动制造的失败或单纯的资源超时当成真实业务缺陷。若需要缺陷注入对照，应另建明确标识的实验分支，绝不污染正常主线。
