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
