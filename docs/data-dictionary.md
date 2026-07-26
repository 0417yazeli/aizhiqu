# 数据字典

## 通用约定

- 主键统一使用 UUID，API 中使用字符串表示。
- 时间统一保存 UTC，API 使用 ISO 8601，例如 `2026-07-25T08:30:00Z`。
- 所有业务枚举在数据库中保存大写字符串。
- 所有写请求接收 `requestId` 时必须具有幂等性。
- 业务数据默认不物理删除；账号注销和隐私删除另按合规规则处理。

## users

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 用户标识 |
| username | VARCHAR(24) | UNIQUE, NOT NULL | 登录名，按小写比较 |
| password_hash | VARCHAR(100) | NOT NULL | BCrypt 哈希 |
| nickname | VARCHAR(20) | NOT NULL | 页面显示名 |
| status | VARCHAR(20) | NOT NULL | ACTIVE、SUSPENDED、DELETED |
| created_at | TIMESTAMP | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP | NOT NULL | 更新时间 |

## refresh_tokens

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 令牌记录 |
| user_id | UUID | FK users, NOT NULL | 所属用户 |
| token_hash | VARCHAR(64) | UNIQUE, NOT NULL | 原始令牌的 SHA-256，不保存原文 |
| expires_at | TIMESTAMP | NOT NULL | 过期时间 |
| revoked_at | TIMESTAMP | NULL | 退出或轮换后的吊销时间 |
| created_at | TIMESTAMP | NOT NULL | 创建时间 |

## categories

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 分类标识 |
| slug | VARCHAR(40) | UNIQUE, NOT NULL | 稳定英文编码 |
| name | VARCHAR(40) | NOT NULL | 中文名称 |
| sort_order | INT | NOT NULL | 显示顺序 |
| active | BOOLEAN | NOT NULL | 是否启用 |

## contents

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 内容标识 |
| category_id | UUID | FK categories, NOT NULL | 分类 |
| type | VARCHAR(20) | NOT NULL | ARTICLE 或 VIDEO |
| title | VARCHAR(120) | NOT NULL | 标题 |
| summary | VARCHAR(500) | NOT NULL | 摘要 |
| body | TEXT | NULL | 图文正文或视频介绍 |
| cover_url | VARCHAR(500) | NULL | 封面地址 |
| media_url | VARCHAR(500) | NULL | 视频地址 |
| source_name | VARCHAR(100) | NOT NULL | 来源名称 |
| age_min | INT | NOT NULL | 最小年龄 |
| age_max | INT | NOT NULL | 最大年龄 |
| difficulty | VARCHAR(20) | NOT NULL | BEGINNER、INTERMEDIATE |
| duration_minutes | INT | NOT NULL | 预计学习时长 |
| featured_weight | INT | NOT NULL | 规则推荐权重 |
| view_count | BIGINT | NOT NULL | 浏览量 |
| status | VARCHAR(20) | NOT NULL | DRAFT、PUBLISHED、ARCHIVED |
| created_at | TIMESTAMP | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP | NOT NULL | 更新时间 |

## favorites

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 收藏记录 |
| user_id | UUID | FK users, NOT NULL | 用户 |
| content_id | UUID | FK contents, NOT NULL | 内容 |
| created_at | TIMESTAMP | NOT NULL | 收藏时间 |

唯一约束：`user_id + content_id`。

## viewing_history

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 历史记录 |
| user_id | UUID | FK users, NOT NULL | 用户 |
| content_id | UUID | FK contents, NOT NULL | 内容 |
| progress_seconds | INT | NOT NULL | 视频进度；图文为 0 |
| completed | BOOLEAN | NOT NULL | 是否完成 |
| last_viewed_at | TIMESTAMP | NOT NULL | 最近浏览时间 |

唯一约束：`user_id + content_id`。

## learning_tasks

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 关卡标识 |
| slug | VARCHAR(50) | UNIQUE, NOT NULL | 稳定编码 |
| title | VARCHAR(80) | NOT NULL | 关卡名称 |
| description | VARCHAR(500) | NOT NULL | 关卡说明 |
| version | INT | NOT NULL | 内容版本 |
| active | BOOLEAN | NOT NULL | 是否可创建房间 |

## task_items

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 词条标识 |
| task_id | UUID | FK learning_tasks, NOT NULL | 所属关卡 |
| item_type | VARCHAR(30) | NOT NULL | ROLE、SCENE、TONE、REQUIREMENT、CHECK_ITEM |
| item_value | VARCHAR(200) | NOT NULL | 展示文本 |
| sort_order | INT | NOT NULL | 排序 |
| active | BOOLEAN | NOT NULL | 是否启用 |

## mentor_rooms

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 房间标识 |
| task_id | UUID | FK learning_tasks, NOT NULL | 关卡 |
| mentor_user_id | UUID | FK users, NOT NULL | 创建者/老手 |
| novice_user_id | UUID | FK users, NULL | 加入者/新手 |
| invite_code | VARCHAR(6) | NOT NULL | 6 位数字邀请码 |
| status | VARCHAR(40) | NOT NULL | 房间状态 |
| expires_at | TIMESTAMP | NOT NULL | 邀请和任务过期时间 |
| created_at | TIMESTAMP | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP | NOT NULL | 状态更新时间 |
| completed_at | TIMESTAMP | NULL | 完成时间 |

有效邀请码必须唯一。用户同一时间最多参与一个未结束房间，由服务层和事务保证。

## task_submissions

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 提交标识 |
| room_id | UUID | FK mentor_rooms, UNIQUE | 每房间一份首版提交 |
| novice_user_id | UUID | FK users, NOT NULL | 提交者 |
| request_id | UUID | UNIQUE, NOT NULL | 幂等标识 |
| role_item | VARCHAR(200) | NOT NULL | 角色骰子 |
| scene_item | VARCHAR(200) | NOT NULL | 场景骰子 |
| tone_item | VARCHAR(200) | NOT NULL | 语气骰子 |
| requirement_item | VARCHAR(200) | NOT NULL | 要求骰子 |
| prompt_text | TEXT | NOT NULL | 新手最终提示词 |
| created_at | TIMESTAMP | NOT NULL | 提交时间 |

## mentor_reviews

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 指导标识 |
| room_id | UUID | FK mentor_rooms, UNIQUE | 每房间一份首版指导 |
| mentor_user_id | UUID | FK users, NOT NULL | 指导者 |
| request_id | UUID | UNIQUE, NOT NULL | 幂等标识 |
| goal_checked | BOOLEAN | NOT NULL | 目标检查 |
| context_checked | BOOLEAN | NOT NULL | 背景检查 |
| format_checked | BOOLEAN | NOT NULL | 格式检查 |
| constraint_checked | BOOLEAN | NOT NULL | 限制检查 |
| suggestion | VARCHAR(1000) | NOT NULL | 指导说明 |
| optimized_prompt | TEXT | NOT NULL | 优化提示词 |
| created_at | TIMESTAMP | NOT NULL | 指导时间 |

## learning_results

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 完成记录 |
| room_id | UUID | FK mentor_rooms, UNIQUE | 房间 |
| request_id | UUID | UNIQUE, NOT NULL | 确认完成幂等标识 |
| badge_code | VARCHAR(50) | NOT NULL | 徽章编码 |
| completed_at | TIMESTAMP | NOT NULL | 完成时间 |

## magic_game_rooms

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 游戏房间标识 |
| mentor_user_id | UUID | FK users, NOT NULL | 本局老手 |
| novice_user_id | UUID | FK users, NULL | 本局新手 |
| invite_code | VARCHAR(6) | NOT NULL | 6 位数字邀请码 |
| status | VARCHAR(20) | NOT NULL | LOBBY、ROUND_1、ROUND_2、RESULT、CANCELLED、EXPIRED |
| mentor_terms | TEXT | NULL | 老手选择的词条，以受控分隔符存储 |
| mentor_prompt | TEXT | NULL | 老手用于生图的完整提示词 |
| mentor_image_url | VARCHAR(1000) | NULL | Pollinations 原图 URL |
| novice_terms | TEXT | NULL | 新手猜测词条 |
| novice_prompt | TEXT | NULL | 新手用于生图的完整提示词 |
| novice_image_url | VARCHAR(1000) | NULL | Pollinations 猜图 URL |
| match_score | INT | NULL | 35-95 的受控词条契合度 |
| next_room_id | UUID | NULL | 角色互换后下一局房间，用于通知另一台设备进入 |
| create_request_id | UUID | UNIQUE, NOT NULL | 创建幂等标识 |
| join_request_id | UUID | UNIQUE, NULL | 加入幂等标识 |
| mentor_cast_request_id | UUID | UNIQUE, NULL | 老手施法幂等标识 |
| novice_cast_request_id | UUID | UNIQUE, NULL | 新手施法幂等标识 |
| expires_at | TIMESTAMP | NOT NULL | 有效期 |
| created_at / updated_at / completed_at | TIMESTAMP | NOT NULL / NOT NULL / NULL | 生命周期时间 |

同一用户同一时间最多参与一个活动魔法房间。图片 URL 的访问成功与否不改变 `status`；客户端必须提供视觉兜底。

## blind_box_tasks

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 任务标识 |
| source | VARCHAR(16) | NOT NULL | `SEED` 为内置任务，`AI` 为 Qwen 即兴生成任务 |
| sketch_url | VARCHAR(1000) | NOT NULL | A 端需求线稿 URL |
| vague_requirement | VARCHAR(500) | NOT NULL | 对 A 端展示的表面需求 |
| hidden_details | TEXT | NOT NULL | 真实隐藏需求；仅服务端和 RESULT 快照可访问 |
| questions | TEXT | NOT NULL | 三条预设追问，以受控分隔符存储 |
| created_at | TIMESTAMP | NOT NULL | 生成或入库时间 |

内置任务池初始为 5 条。AI 任务必须经服务端 JSON 校验；生成或校验失败时不会写入任务表，改用内置任务。

## blind_box_rooms

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | UUID | PK | 房间标识 |
| boss_user_id | UUID | FK users, NOT NULL | 创建者，需求沟通师 |
| designer_user_id | UUID | FK users, NULL | 加入者，AI 咒语师 |
| task_id | UUID | FK blind_box_tasks, NOT NULL | 本局任务 |
| invite_code | VARCHAR(6) | NOT NULL | 6 位数字邀请码，在活动房间中唯一 |
| status | VARCHAR(24) | NOT NULL | `LOBBY`、`DISCOVERY`、`VOICE_BRIEFING`、`PROMPT_WRITING`、`IMAGE_GENERATING`、`AI_JUDGING`、`RESULT`、`EXPIRED`、`CANCELLED` |
| asked_question_indexes | TEXT | NULL | 已使用的预设追问索引 |
| discovery_history | TEXT | NULL | A 端追问和内置甲方答复，以受控分隔符存储 |
| free_question_used | BOOLEAN | NOT NULL | 每局最多一次自由追问 |
| audio_media_key / audio_mime_type | VARCHAR | NULL | 需求录音在本地媒体存储的安全键和 MIME；最大 30 秒、5 MB |
| designer_prompt | TEXT | NULL | B 端提交的 Prompt，最大 1000 字 |
| image_media_key | VARCHAR(100) | NULL | Pollinations 生图下载后的本地安全键 |
| prompt_score / image_score / total_score | INT | NULL | Qwen 评分，Prompt 60% + 图片 40% |
| judge_comment | VARCHAR(500) | NULL | 甲方验收点评 |
| matched_details / missing_details | TEXT | NULL | 命中和遗漏细节，以受控分隔符存储 |
| judge_error | VARCHAR(500) | NULL | 两次重试失败后的可重试错误提示 |
| next_room_id | UUID | NULL | 角色互换后的下一局 |
| *_request_id | UUID | 见迁移唯一约束 | 创建、加入、录音、Prompt、重试、互换等幂等键 |
| expires_at | TIMESTAMP | NOT NULL | 创建后 30 分钟自动过期 |
| created_at / updated_at / completed_at | TIMESTAMP | NOT NULL / NOT NULL / NULL | 生命周期时间 |
| row_version | BIGINT | NOT NULL | 乐观并发版本 |

访问规则：房间成员才能读取快照和媒体；`hidden_details` 永不通过常规任务或进行中房间接口下发；`realRequirements` 仅在 `RESULT` 下发。录音与生成图均保存在服务器媒体卷，不把 DashScope Key 或第三方下载地址交给客户端。
