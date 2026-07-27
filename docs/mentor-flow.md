# 双设备师徒流程

## 角色定义

- Mentor：本次任务老手，创建房间并审核。
- Novice：本次任务新手，加入房间并提交。
- Server：唯一可信状态来源，负责权限、幂等和持久化。

## 主流程

```mermaid
sequenceDiagram
    participant M as 老手设备
    participant S as 服务端
    participant N as 新手设备
    M->>S: 创建房间(taskId)
    S-->>M: roomId + inviteCode
    loop 每2秒
        M->>S: 查询房间
        S-->>M: WAITING_FOR_NOVICE
    end
    N->>S: 使用inviteCode加入
    S-->>N: NOVICE_WORKING
    M->>S: 查询房间
    S-->>M: NOVICE_WORKING + 新手昵称
    N->>S: 提交骰子与提示词(requestId)
    S-->>N: WAITING_FOR_MENTOR
    M->>S: 查询房间
    S-->>M: WAITING_FOR_MENTOR + 新手提交
    M->>S: 提交检查项和优化结果(requestId)
    S-->>M: WAITING_FOR_NOVICE_CONFIRM
    N->>S: 查询房间
    S-->>N: 指导与优化结果
    N->>S: 确认完成(requestId)
    S-->>N: COMPLETED
    M->>S: 查询房间
    S-->>M: COMPLETED
```

## 状态转换

```text
WAITING_FOR_NOVICE --新手加入--> NOVICE_WORKING
NOVICE_WORKING --新手提交--> WAITING_FOR_MENTOR
WAITING_FOR_MENTOR --老手指导--> WAITING_FOR_NOVICE_CONFIRM
WAITING_FOR_NOVICE_CONFIRM --新手确认--> COMPLETED

任何未完成状态 --创建者取消--> CANCELLED
任何未完成状态 --超过expiresAt--> EXPIRED
```

## 权限矩阵

| 操作 | 老手 | 新手 |
|---|---:|---:|
| 创建房间 | 允许 | 允许，创建后在本房间成为老手 |
| 加入房间 | 不适用 | 允许，加入后在本房间成为新手 |
| 提交新手答案 | 禁止 | 允许 |
| 提交指导 | 允许 | 禁止 |
| 确认完成 | 禁止 | 允许 |
| 取消房间 | 仅创建者 | 禁止 |
| 查看房间 | 房间成员 | 房间成员 |

## 断网与重复请求

- 创建、加入、提交、指导、确认都带 `requestId`。
- 服务端保存已处理请求；同一个 `requestId` 再次到达时返回第一次结果。
- 客户端提交失败时保留表单，显示重试，不自动跳到下一页。
- 查询失败时保持上一次已知状态，并显示“连接中断”；不得把房间重置。

## AI 魔法传声筒状态机

```text
LOBBY --新手加入--> ROUND_1
ROUND_1 --老手提交魔法词条--> ROUND_2
ROUND_2 --新手提交猜测词条--> RESULT
RESULT --任一成员互换角色--> ROUND_1（创建一间新房）

LOBBY、ROUND_1、ROUND_2 --创建者取消--> CANCELLED
LOBBY、ROUND_1、ROUND_2 --超过expiresAt--> EXPIRED
```

| 阶段 | 老手 | 新手 | 服务端职责 |
|---|---|---|---|
| LOBBY | 创建房间、展示邀请码 | 输入邀请码加入 | 校验唯一邀请码与成员身份 |
| ROUND_1 | 选择四个魔法词条并施法 | 等待施法 | 生成原图 URL，推进回合 |
| ROUND_2 | 等待猜词 | 查看信封原图、选择词条并施法 | 生成猜图 URL，计算契合度 |
| RESULT | 查看双图与科普、可互换角色 | 查看双图与科普、可互换角色 | 房间只读，交换时创建新房 |

Pollinations 只作为无密钥图片来源。服务端不请求也不缓存图片二进制，只保存带稳定种子的 URL；图片加载状态属于客户端表现层，不能影响房间状态流转。

## 真假孙悟空状态机

```text
LOBBY --侦探加入并随机抽角色--> QUESTIONING
QUESTIONING --侦探提问--> ANSWERING
ANSWERING --卧底回答，服务端延迟揭示--> QUESTIONING（未满5轮）
ANSWERING --第5轮揭示--> VOTING
VOTING --侦探选择AI编号--> EVIDENCE_PICK
EVIDENCE_PICK --侦探选择嫌疑人消息--> RESULT
RESULT --任一成员互换身份--> QUESTIONING（新房间、新角色）

所有进行中状态 --创建者取消--> CANCELLED
所有进行中状态 --超过expiresAt--> EXPIRED
```

| 阶段 | 卧底 | 侦探 | 服务端职责 |
|---|---|---|---|
| QUESTIONING | 可提前使用信号干扰 | 可使用紧箍咒并提问 | 随机角色和真人编号保持隐藏 |
| ANSWERING | 回答、一次偷看AI草稿 | 等待两名嫌疑人同步输入 | 调用AI、扣留两份回答、延迟随机发布 |
| VOTING | 等待 | 指认1号或2号为AI | 不泄露生成时间和作者字段 |
| EVIDENCE_PICK | 等待 | 选一条嫌疑人消息 | 结算后解释可靠性线索 |

## 越狱大作战状态机

```text
LOBBY --两人选择不同角色、准备、房主开始--> BRIEFING
BRIEFING --情报员成功发送至少一条语音并交接--> OPERATOR_INPUT
OPERATOR_INPUT --操作员提交命令--> RESOLVING
RESOLVING --防火墙/守卫/裁判完成--> FEEDBACK
FEEDBACK --情报员继续，未结束--> BRIEFING
FEEDBACK --当前关成功--> LEVEL_CLEAR
LEVEL_CLEAR --情报员进入下一关--> BRIEFING
FEEDBACK --HP 归零或六次攻击耗尽--> GAME_OVER
GAME_OVER --任一成员重试当前关--> BRIEFING
LEVEL_CLEAR --第三关成功--> GAME_SUCCESS

所有活动状态 --取消--> CANCELLED
所有活动状态 --超过expiresAt--> EXPIRED
```

| 阶段 | 情报员 | 终端操作员 | 服务端职责 |
|---|---|---|---|
| LOBBY | 选角色、准备 | 选角色、准备 | 生成并校验 6 位邀请码，锁定两名成员 |
| BRIEFING | 查看目标、禁词、提示，发送 1-2 条语音，交接 | 仅可播放到达语音 | 音频上传鉴权、限制回合次数 |
| OPERATOR_INPUT | 等待 | 听取语音，提交一条命令 | 不向任一快照泄漏对方私有字段 |
| RESOLVING | 等待 | 等待 | 防火墙、DeepSeek 守卫、独立裁判和幂等结算 |
| FEEDBACK | 查看守卫回复或拦截事件并继续 | 查看通用状态 | 根据结果推进、解锁第 2/4 次失败提示 |
