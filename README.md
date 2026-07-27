# 智趣AI学堂

面向 6-12 岁学生的人工智能通识学习 App。产品核心是两个真实用户在不同设备上完成“新手实践、老手指导、共同复盘”的学习任务。

## 项目结构

```text
apps/mobile/             React Native + Expo 客户端
apps/server/             Spring Boot 服务端
docs/                    AI 开发执行规格
AI开发总规划.md           产品与版本总规划
作品策划书粗版_副本2.docx  比赛展示策划书
```

## 文档阅读顺序

1. `AI开发总规划.md`
2. `docs/product-spec.md`
3. `docs/screen-spec.md`
4. `docs/mentor-flow.md`
5. `docs/data-dictionary.md`
6. `docs/openapi.yaml`
7. `docs/acceptance-tests.md`
8. `docs/tasks.md`
9. `docs/decisions.md`

任何产品规则变更必须先修改文档，再修改代码。

## 本地运行

先启动服务端：

```bash
cd apps/server
./mvnw spring-boot:run
```

再启动 Expo Web：

```bash
cd apps/mobile
pnpm install
pnpm web
```

浏览器打开 `http://localhost:8081`。移动端通过局域网访问时，在 `apps/mobile/.env` 设置 `EXPO_PUBLIC_API_URL` 为电脑局域网地址。

## MySQL 编排

根目录提供可部署前的本地编排：

```bash
cp .env.example .env
docker compose up --build
```

启动后 API 位于 `http://localhost:8080`。正式部署前必须替换 `.env` 中的数据库密码、JWT 密钥和允许来源，并在反向代理层配置 HTTPS。

盲盒流水线需要在根目录 `.env` 额外配置 `DASHSCOPE_API_KEY`、`DASHSCOPE_BASE_URL` 和 `DASHSCOPE_MODEL=qwen3.7-flash`。这些变量只传给 Spring Boot；不得写入 `apps/mobile` 或任何 `EXPO_PUBLIC_*` 变量。

开发阶段需要清空本地测试账号和房间时，先停止服务端，再运行 `apps/server/scripts/reset-dev-db.sh`。

## 双账号验收游戏

用两个浏览器窗口测试最方便：一个普通窗口和一个无痕窗口分别打开 `http://localhost:8081`，注册两个不同账号。

1. 老手窗口进入“师徒”页，选择“AI 魔法传声筒”，点击“进入魔法书”后选择“我是老手”。
2. 点击“翻开魔法书”，记录页面显示的 6 位邀请码。
3. 新手窗口按同样路径进入游戏，选择“我是新手”，输入邀请码。
4. 老手选择四颗药丸并施法；新手拆信封、选择四颗猜测药丸并施法。
5. 两端同时出现双开门评级书、契合度和科普卷轴，即表示登录、邀请码、角色限制、轮询同步和结算流程均已通过。

使用 Android 模拟器或真机时，把 `apps/mobile/.env` 的 `EXPO_PUBLIC_API_URL` 改成电脑在同一局域网可访问的地址后，再启动 Expo。

## AI 盲盒流水线验收

1. 两个不同账号从“师徒”页进入“AI 盲盒流水线”；老板创建内置或 AI 即兴任务，交给设计师 6 位邀请码。
2. 老板追问三条预设问题和一次自由问题后，录制不超过 30 秒的需求简报并发送。
3. 设计师播放简报、填写 Prompt 并召唤 AI；双方会收到 WebSocket 更新，断线时退回 2 秒轮询。
4. 服务器下载生成图，Qwen 根据真实要求、Prompt 与图片给出 60% Prompt + 40% 图片的验收结果。
5. 双方在 RESULT 查看真实要求、分数和点评，并可互换角色进入带新任务的下一局。

## 越狱大作战验收

1. 在根目录 `.env` 或服务端环境中配置 `DEEPSEEK_API_KEY`；可选设置 `DEEPSEEK_BASE_URL` 和 `DEEPSEEK_CHAT_MODEL`，默认模型为 `deepseek-chat`。
2. 两个不同账号从“师徒”页进入“越狱大作战：黑客与保安”。第一名玩家创建机房并分享 6 位邀请码，第二名玩家输入邀请码加入。
3. 两人选择不同的“情报员”和“终端操作员”身份并准备，由房主启动。情报员发送至少一条不超过 15 秒的语音后点击交接。
4. 操作员只播放语音并输入一条命令。防火墙命中会扣 1HP；其他命令由服务端 DeepSeek 守卫和独立裁判结算。
5. 情报员在反馈页查看守卫响应并继续推进。每关有 3HP、6 次攻击；三关完成后出现最终突破页。
