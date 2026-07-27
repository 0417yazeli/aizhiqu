# 旧师徒功能退役清单

> 对应任务：T103
>
> 状态：盘点完成；T104 已执行，等待 T105-T106
>
> 原则：删除师徒产品能力，保留四个邀请码 AI 游戏；不修改已执行的 V1-V9 迁移。

## 1. 盘点结论

旧师徒功能不是独立页面这么简单，当前依赖分为三类：

1. 可直接删除：师徒专属页面、客户端帮助逻辑、服务端控制器/服务/实体/仓库和师徒集成测试片段。
2. 必须兼容保留：魔法传声筒数据库列、DTO 字段和既有接口路径中的 `mentor/novice` 名称。
3. 必须改学生文案：魔法传声筒和一个越狱错误页仍显示老手、新手或返回师徒页。

`apps/mobile/src/app/(tabs)/profile.tsx` 当前没有师徒入口或师徒类型依赖，无需为 T105 删除代码，后续按新个人成长页规格重构。

## 2. 客户端删除项

### 2.1 导航与路由

| 文件 | 当前依赖 | 执行动作 |
|---|---|---|
| `apps/mobile/src/app/(tabs)/_layout.tsx` | 第三项为 `mentor` 师徒标签和 `UsersRound` 图标 | 改为 `games` 游戏标签；删除师徒图标导入 |
| `apps/mobile/src/app/_layout.tsx` | 注册 `mentor/[id]` 路由 | 删除师徒详情路由；保留四个游戏路由 |
| `apps/mobile/src/app/(tabs)/mentor.tsx` | 同时混合师徒创建/加入和四个游戏入口 | 删除师徒查询与表单；提取四个游戏卡到新 `games.tsx` 后删除本文件 |
| `apps/mobile/src/app/mentor/[id].tsx` | 完整思维骰子、提交、指导、确认流程 | 整文件删除 |

路由迁移要求：旧 `/(tabs)/mentor` 或 `/mentor/{id}` 链接不得落入空白页。内部开发版可以重定向到游戏大厅，发布版不再生成这些链接。

### 2.2 首页与注册

| 文件 | 当前依赖 | 执行动作 |
|---|---|---|
| `apps/mobile/src/app/(tabs)/index.tsx` | 查询 `/api/mentor-rooms/active`，展示师徒横幅 | 删除查询、导入、横幅和样式；后续由 HOME-01 聚合数据替代 |
| `apps/mobile/src/app/register.tsx` | “师徒记录”“在师徒任务中显示”文案 | 改为“学习进度和游戏记录”“在学堂中显示”；学段字段由 T201 增加 |

### 2.3 客户端类型与帮助逻辑

| 文件 | 当前依赖 | 执行动作 |
|---|---|---|
| `apps/mobile/src/lib/mentor.ts` | 师徒状态文案、颜色和轮询判断 | 整文件删除 |
| `apps/mobile/src/lib/types.ts` | `LearningTask`、`TaskItems`、`RoomStatus`、`RoomSnapshot` | 删除师徒专属类型；保留四个游戏类型 |

删除前必须确认 `LearningTask` 和 `RoomSnapshot` 不再被非师徒页面导入。TanStack Query 中 `mentor-room` 和 `learning-tasks` 查询键应全部消失。

## 3. 游戏兼容与学生文案映射

### 3.1 魔法传声筒客户端

以下文件必须保留逻辑，只修改学生可见名称：

| 文件 | 旧称谓 | 新称谓 |
|---|---|---|
| `apps/mobile/src/app/magic/index.tsx` | 我是老手 / 我是新手 | 创建挑战 / 输入邀请码；先手创作者 / 猜想者 |
| `apps/mobile/src/app/magic/[id].tsx` | 老手、新手、出题老手、猜词新手 | 先手创作者、猜想者 |
| `apps/mobile/src/lib/magic-game.ts` | 老手正在施法、新手正在猜词 | 创作者正在生成、猜想者正在观察 |

`MagicGameSnapshot` 的 `MENTOR/NOVICE`、`mentorTerms`、`noviceTerms` 等字段暂时作为 API 兼容字段保留。客户端通过显示映射隔离内部名称，不在学生文案中直接输出枚举值。

### 3.2 其他游戏客户端

| 文件 | 当前问题 | 执行动作 |
|---|---|---|
| `apps/mobile/src/app/jailbreak-game/[id].tsx` | 终止状态提示“返回师徒页” | 改为“返回游戏大厅”并导航到 `/(tabs)/games` |
| 盲盒与真假角色页面 | 未发现师徒角色依赖 | 保留现有角色和状态机，执行回归扫描 |

## 4. 服务端删除项

### 4.1 师徒业务包

在魔法游戏解除 `RoomRole` 依赖后，删除：

- `apps/server/src/main/java/com/zhiqu/server/mentor/MentorController.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/MentorDtos.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/MentorEntities.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/MentorRepositories.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/MentorService.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/RoomStatus.java`
- `apps/server/src/main/java/com/zhiqu/server/mentor/RoomRole.java`

删除后以下接口必须不存在：

- `GET /api/learning-tasks`
- `POST /api/mentor-rooms`
- `GET /api/mentor-rooms/active`
- `POST /api/mentor-rooms/join`
- `GET/DELETE /api/mentor-rooms/{roomId}`
- `POST /api/mentor-rooms/{roomId}/submission`
- `POST /api/mentor-rooms/{roomId}/review`
- `POST /api/mentor-rooms/{roomId}/confirm`

### 4.2 魔法游戏的跨包依赖

当前以下文件导入 `com.zhiqu.server.mentor.RoomRole`：

- `apps/server/src/main/java/com/zhiqu/server/magic/MagicGameDtos.java`
- `apps/server/src/main/java/com/zhiqu/server/magic/MagicGameService.java`

执行顺序：

1. 在 `magic` 包建立游戏专属角色枚举，暂时保持 JSON 值 `MENTOR/NOVICE`，避免破坏已有客户端和房间快照。
2. 将 DTO 与服务改用游戏专属枚举。
3. 将服务端学生可见错误从“老手/新手”改为“先手创作者/猜想者”。
4. 确认魔法测试通过后再删除 `mentor/RoomRole.java`。

现阶段不重命名以下兼容接口：

- `/api/magic-game-rooms/{roomId}/mentor-cast`
- `/api/magic-game-rooms/{roomId}/novice-cast`

接口路径是内部契约，不会展示给学生；集中改名会增加客户端、服务端和测试的同步风险。新版本可另加语义化别名并安排弃用窗口。

### 4.3 服务端测试

`apps/server/src/test/java/com/zhiqu/server/ApiFlowIntegrationTests.java` 的首个测试混合了注册、内容和完整师徒流程。

- 保留重复注册、内容列表、收藏幂等和跨设备收藏测试。
- 删除学习任务、师徒创建、加入、提交、指导和确认片段。
- 将测试名称从 `supportsAuthenticationContentAndTwoDeviceMentorFlow` 改为认证与内容语义。
- 魔法测试保留，但测试昵称、变量名和错误文案断言改为创作者/猜想者语义。
- 真假角色、盲盒和越狱测试保持不变并重新执行。

## 5. 数据库迁移边界

### 5.1 禁止修改

- `V1__initial_schema.sql` 中的旧师徒表定义。
- `V2__seed_learning_content.sql` 中的旧学习任务和词条种子。
- `V4__create_magic_game_rooms.sql` 中的 `mentor_*`、`novice_*` 列与索引。

这些迁移可能已经在开发、测试或演示数据库执行，直接修改会破坏 Flyway 校验与升级路径。

### 5.2 T104 新迁移

新迁移应执行：

1. 将 `learning_tasks.active` 全部设为 false。
2. 将 `mentor_rooms` 中所有非终态房间更新为 `CANCELLED`，保留历史完成记录。
3. 不删除旧表、不删除魔法游戏列、不迁移旧师徒徽章到新奖励表。
4. 为后续物理归档留下明确注释和数据保留决策，不在 V0.1 直接 DROP。

## 6. 文档与发布资料

### 6.1 必须更新

| 文件 | 动作 |
|---|---|
| `README.md` | 改产品定位、文档入口和双账号验收步骤；入口从师徒页改为游戏大厅 |
| `docs/decisions.md` | 废止“师徒轮询”和“核心师徒闭环”决策；新增产品转向与魔法兼容字段决策 |
| `docs/mentor-flow.md` | 移入历史归档或加废止标记；将仍有效的游戏状态机迁到独立 `game-flow.md` |
| `docs/openapi.yaml` | 服务端删除旧接口后移除 Legacy Mentor 路径与 schema；魔法兼容字段保留并加说明 |

`AI开发总规划.md` 已标记废止，继续保留历史内容，不再逐段改写。

### 6.2 不得删除的说明

- 正式总规划中关于“删除师徒”的决策记录。
- 数据字典中的旧表退役说明。
- 验收测试中“学生界面不得出现师徒称谓”的反向验收。

## 7. 执行分组

### T104 服务端与数据库退役

- 新增停用迁移。
- 解开魔法 `RoomRole` 跨包依赖。
- 删除 mentor 业务包和旧师徒接口。
- 重构后端集成测试并验证四个游戏。

### T105 客户端导航与文案退役

- 建立游戏大厅标签。
- 删除师徒页面、路由、查询、类型和帮助文件。
- 调整注册、首页、魔法和越狱文案。
- 执行 TypeScript、lint 和页面路由回归。

### T106 文档与入口清理

- 更新 README 与技术决策。
- 归档师徒流程并建立游戏流程文档。
- 从正式 OpenAPI 删除已不存在的师徒接口。
- 全仓扫描学生可见旧称谓。

## 8. T103 完成标准

- 客户端首页、底栏、个人中心、路由、类型、API 与学生文案均已覆盖。
- 服务端控制器、服务、实体、仓库、枚举和测试均已覆盖。
- V1/V2/V4 迁移边界与新迁移策略明确。
- 四个游戏全部列为保留，魔法共享枚举风险有先行处理步骤。
- README、决策记录、流程文档和 OpenAPI 的后续动作明确。
- 清单本身不删除代码，不改变当前运行行为。
