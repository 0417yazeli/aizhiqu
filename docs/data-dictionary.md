# 智趣AI学堂数据字典

> 版本：V1.0.0
>
> 状态：正式生效
>
> 上位规格：[AI产品转向总规划.md](../AI产品转向总规划.md)

## 1. 通用约定

- 主键统一使用 UUID，数据库使用 `VARCHAR(36)`，API 使用字符串。
- 时间统一保存 UTC，API 使用 ISO 8601，例如 `2026-07-27T08:30:00Z`。
- 业务枚举在数据库保存大写字符串，未知值不得静默映射。
- 所有可重试写请求使用 UUID `request_id`；服务端必须保证幂等。
- 已执行的 Flyway 迁移不得修改；新结构通过后续迁移增量实现。
- 业务数据默认软删除或下架；账号注销按表级删除规则处理。
- 永久公开媒体 URL 不保存到客户端业务表；云点播使用资产 ID 和短期播放凭证。

## 2. 核心枚举

| 枚举 | 允许值 |
|---|---|
| StudentStage | `PRIMARY_LOWER`、`PRIMARY_UPPER`、`JUNIOR` |
| ContentType | `ARTICLE`、`VIDEO`；V0.1 学习页只展示 `VIDEO` |
| Difficulty | `BEGINNER`、`INTERMEDIATE`、`CHALLENGE` |
| LearningStatus | `NOT_STARTED`、`IN_PROGRESS`、`COMPLETED`；由历史数据计算 |
| PublishStatus | `DRAFT`、`PROCESSING`、`PUBLISHED`、`ARCHIVED` |
| ReviewStatus | `PENDING`、`APPROVED`、`REJECTED` |
| SubtitleSize | `SMALL`、`MEDIUM`、`LARGE` |
| ChapterType | `KNOWLEDGE`、`EXAMPLE`、`VERIFY`、`QUIZ` |
| XpEventType | `CORE_COURSE`、`SHORT_COURSE`、`QUIZ_SET`、`WRONG_CORRECTED`、`GAME_FIRST_COMPLETE`、`GAME_REFLECTION`、`CATEGORY_SET` |

## 3. 账号与偏好

### users

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 用户标识 |
| username | VARCHAR(24) | UNIQUE, NOT NULL | 登录名，按小写比较 |
| password_hash | VARCHAR(100) | NOT NULL | 慢哈希结果，不保存明文 |
| nickname | VARCHAR(20) | NOT NULL | 页面显示名 |
| status | VARCHAR(20) | NOT NULL | `ACTIVE`、`SUSPENDED`、`DELETED` |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP(6) | NOT NULL | 更新时间 |
| deleted_at | TIMESTAMP(6) | NULL | 注销完成时间 |

### user_preferences

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| user_id | VARCHAR(36) | PK, FK users | 用户 |
| student_stage | VARCHAR(24) | NOT NULL | 三学段之一 |
| comfortable_display | BOOLEAN | NOT NULL | 舒适显示，默认 false |
| reduce_motion | BOOLEAN | NOT NULL | 减少动画，默认 false |
| subtitle_size | VARCHAR(16) | NOT NULL | `SMALL`、`MEDIUM`、`LARGE` |
| updated_at | TIMESTAMP(6) | NOT NULL | 最近修改时间 |

不保存精确生日、真实姓名、学校、班级、地址、手机号或位置。

### refresh_tokens

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 令牌记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 所属用户 |
| token_hash | VARCHAR(64) | UNIQUE, NOT NULL | 原始令牌的 SHA-256 |
| expires_at | TIMESTAMP(6) | NOT NULL | 过期时间 |
| revoked_at | TIMESTAMP(6) | NULL | 退出、轮换或注销后的撤销时间 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |

## 4. 分类、课程与标签

### categories

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 分类标识 |
| slug | VARCHAR(40) | UNIQUE, NOT NULL | 稳定英文编码 |
| name | VARCHAR(40) | NOT NULL | 中文全称 |
| short_name | VARCHAR(20) | NOT NULL | 紧凑页面名称 |
| icon_name | VARCHAR(40) | NOT NULL | 客户端图标编码 |
| sort_order | INT | NOT NULL | 1-6 |
| active | BOOLEAN | NOT NULL | 是否启用 |

V0.1 固定六类：`ai-awareness`、`data-basics`、`algorithm-logic`、`smart-hardware`、`ai-life`、`ai-ethics`。

### contents

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 课程标识 |
| category_id | VARCHAR(36) | FK categories, NOT NULL | 所属分类 |
| type | VARCHAR(20) | NOT NULL | `ARTICLE` 或 `VIDEO` |
| title | VARCHAR(120) | NOT NULL | 课程标题 |
| summary | VARCHAR(500) | NOT NULL | 学生可见摘要 |
| body | TEXT | NULL | 视频知识摘要或旧图文正文 |
| cover_url | VARCHAR(500) | NULL | 审核后的封面 CDN 地址 |
| media_url | VARCHAR(500) | NULL | 旧兼容字段；新视频不再写入 |
| source_name | VARCHAR(100) | NOT NULL | 来源名称 |
| source_reference | VARCHAR(500) | NULL | 参考资料或内部来源记录 |
| copyright_status | VARCHAR(24) | NOT NULL | `ORIGINAL`、`LICENSED`、`RESTRICTED` |
| ai_assisted | BOOLEAN | NOT NULL | 是否 AI 辅助制作 |
| difficulty | VARCHAR(20) | NOT NULL | 三档难度 |
| duration_seconds | INT | NOT NULL | 真实视频时长 |
| featured_weight | INT | NOT NULL | 编辑精选权重 |
| view_count | BIGINT | NOT NULL | 匿名聚合播放次数 |
| is_core_course | BOOLEAN | NOT NULL | 3-5 分钟精品课标记 |
| review_status | VARCHAR(20) | NOT NULL | 内容审核状态 |
| status | VARCHAR(20) | NOT NULL | 发布状态 |
| published_at | TIMESTAMP(6) | NULL | 正式上架时间 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP(6) | NOT NULL | 更新时间 |

发布条件：`review_status=APPROVED` 且视频资产可播放、字幕已审核、至少 3 个大纲节点、1 张透明卡和 1 道节点题。

### content_stages

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| content_id | VARCHAR(36) | PK 组成, FK contents | 课程 |
| student_stage | VARCHAR(24) | PK 组成 | 适用学段 |

### tags

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 知识点标识 |
| slug | VARCHAR(60) | UNIQUE, NOT NULL | 稳定编码 |
| name | VARCHAR(40) | NOT NULL | 展示名称 |
| synonyms | TEXT | NULL | 审核后的搜索同义词 JSON 数组 |
| active | BOOLEAN | NOT NULL | 是否启用 |

### content_tags

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| content_id | VARCHAR(36) | PK 组成, FK contents | 课程 |
| tag_id | VARCHAR(36) | PK 组成, FK tags | 知识点 |
| sort_order | INT | NOT NULL | 展示顺序 |

## 5. 视频伴随包

### video_assets

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 视频资产记录 |
| content_id | VARCHAR(36) | UNIQUE, FK contents | 所属课程 |
| provider | VARCHAR(24) | NOT NULL | `ALIYUN_VOD`、`TENCENT_VOD` 或测试提供方 |
| provider_asset_id | VARCHAR(120) | UNIQUE, NOT NULL | 云点播资产 ID |
| transcode_status | VARCHAR(20) | NOT NULL | `UPLOADED`、`PROCESSING`、`READY`、`FAILED` |
| available_qualities | VARCHAR(100) | NOT NULL | 审核后的清晰度 JSON 数组 |
| duration_seconds | INT | NOT NULL | 点播返回时长 |
| poster_url | VARCHAR(500) | NULL | 播放器封面 |
| last_verified_at | TIMESTAMP(6) | NULL | 最近播放探测时间 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |
| updated_at | TIMESTAMP(6) | NOT NULL | 更新时间 |

API 返回短期播放凭证，不直接返回 `provider_asset_id` 的管理信息或永久源地址。

### subtitle_tracks

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 字幕轨 |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 课程 |
| language | VARCHAR(16) | NOT NULL | V0.1 为 `zh-CN` |
| format | VARCHAR(12) | NOT NULL | `WEBVTT` |
| file_url | VARCHAR(500) | NOT NULL | CDN 地址 |
| review_status | VARCHAR(20) | NOT NULL | 人工校对状态 |
| is_default | BOOLEAN | NOT NULL | 默认轨 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |

唯一约束：`content_id + language`。

### video_chapters

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 大纲节点 |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 课程 |
| start_seconds | INT | NOT NULL | 开始秒数，0 到视频时长 |
| title | VARCHAR(80) | NOT NULL | 节点标题 |
| chapter_type | VARCHAR(20) | NOT NULL | 四类节点之一 |
| sort_order | INT | NOT NULL | 播放顺序 |

唯一约束：`content_id + start_seconds + chapter_type`。

### ai_transparency_cards

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 透明卡 |
| content_id | VARCHAR(36) | UNIQUE, FK contents | 课程 |
| input_text | VARCHAR(300) | NOT NULL | 输入了什么 |
| process_text | VARCHAR(500) | NOT NULL | AI 如何处理 |
| output_text | VARCHAR(300) | NOT NULL | 得到了什么 |
| risk_text | VARCHAR(500) | NOT NULL | 风险或核验方法 |
| review_status | VARCHAR(20) | NOT NULL | 审核状态 |
| updated_at | TIMESTAMP(6) | NOT NULL | 更新时间 |

### video_quizzes

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 节点题 |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 课程 |
| trigger_seconds | INT | NOT NULL | 触发秒数 |
| question | VARCHAR(500) | NOT NULL | 单选题面 |
| explanation | VARCHAR(1000) | NOT NULL | 答案解释 |
| knowledge_tag_id | VARCHAR(36) | FK tags, NOT NULL | 错题知识点 |
| replay_from_seconds | INT | NOT NULL | 建议回看位置 |
| review_status | VARCHAR(20) | NOT NULL | 审核状态 |
| sort_order | INT | NOT NULL | 题目顺序 |

### video_quiz_options

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 选项 |
| quiz_id | VARCHAR(36) | FK video_quizzes, NOT NULL | 所属题目 |
| option_key | VARCHAR(8) | NOT NULL | `A`、`B`、`C`、`D` |
| option_text | VARCHAR(300) | NOT NULL | 选项文本 |
| correct | BOOLEAN | NOT NULL | 是否正确；每题必须恰好一个 true |
| sort_order | INT | NOT NULL | 显示顺序 |

唯一约束：`quiz_id + option_key`。

## 6. 学习记录

### favorites

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 收藏记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 用户 |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 课程 |
| created_at | TIMESTAMP(6) | NOT NULL | 收藏时间 |

唯一约束：`user_id + content_id`。

### viewing_history

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 进度记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 用户 |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 课程 |
| progress_seconds | INT | NOT NULL | 最远有效进度 |
| completed | BOOLEAN | NOT NULL | 是否完成 |
| completed_at | TIMESTAMP(6) | NULL | 首次完成时间 |
| last_viewed_at | TIMESTAMP(6) | NOT NULL | 最近播放时间 |

唯一约束：`user_id + content_id`。更新只允许进度前进、完成状态从 false 变为 true。

### quiz_attempts

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 答题记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 学生 |
| quiz_id | VARCHAR(36) | FK video_quizzes, NOT NULL | 题目 |
| option_id | VARCHAR(36) | FK video_quiz_options, NOT NULL | 选择项 |
| correct | BOOLEAN | NOT NULL | 提交时结果快照 |
| request_id | VARCHAR(36) | UNIQUE, NOT NULL | 答题幂等键 |
| attempted_at | TIMESTAMP(6) | NOT NULL | 答题时间 |

### wrong_answers

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 错题聚合记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 学生 |
| quiz_id | VARCHAR(36) | FK video_quizzes, NOT NULL | 题目 |
| first_wrong_at | TIMESTAMP(6) | NOT NULL | 首次答错时间 |
| last_attempt_at | TIMESTAMP(6) | NOT NULL | 最近练习时间 |
| mastered_at | TIMESTAMP(6) | NULL | 首次订正正确时间 |

唯一约束：`user_id + quiz_id`。题目下架后保留知识点与解释快照所需字段或归档关联。

### daily_facts

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 每日知识 |
| fact_text | VARCHAR(240) | NOT NULL | 一句话知识 |
| source_name | VARCHAR(100) | NOT NULL | 来源名称 |
| source_reference | VARCHAR(500) | NULL | 来源记录 |
| review_status | VARCHAR(20) | NOT NULL | 审核状态 |
| active_from | DATE | NULL | 指定开始日期；为空时进入轮播池 |
| active | BOOLEAN | NOT NULL | 是否启用 |

## 7. 经验、等级与徽章

### xp_ledger

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 经验账目 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 学生 |
| event_type | VARCHAR(32) | NOT NULL | 经验事件类型 |
| source_id | VARCHAR(80) | NOT NULL | 课程、题目、游戏或分类业务 ID |
| nominal_amount | INT | NOT NULL | 规则原始经验值 |
| awarded_amount | INT | NOT NULL | 实际入账值，达到每日上限时可以为 0 或剩余额度 |
| capped | BOOLEAN | NOT NULL | 是否因每日上限被截断 |
| rule_version | INT | NOT NULL | 发奖规则版本 |
| occurred_on | DATE | NOT NULL | 每日上限统计日期，按用户时区 |
| created_at | TIMESTAMP(6) | NOT NULL | 入账时间 |

唯一约束：`user_id + event_type + source_id`。达到上限仍写入 `awarded_amount=0` 的事件记录，防止次日重试补发；补发使用事件原始 `occurred_on` 计算上限。客户端不得提交任何经验数值。

### achievements

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 徽章定义 |
| code | VARCHAR(60) | UNIQUE, NOT NULL | 稳定编码 |
| name | VARCHAR(40) | NOT NULL | 名称 |
| description | VARCHAR(240) | NOT NULL | 能力说明 |
| criteria_text | VARCHAR(300) | NOT NULL | 学生可见获得条件 |
| icon_name | VARCHAR(60) | NOT NULL | 图标资源编码 |
| rule_version | INT | NOT NULL | 判定规则版本 |
| active | BOOLEAN | NOT NULL | 是否启用 |

等级不单独建表，由总经验按正式阈值计算。

### user_achievements

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 获得记录 |
| user_id | VARCHAR(36) | FK users, NOT NULL | 学生 |
| achievement_id | VARCHAR(36) | FK achievements, NOT NULL | 徽章 |
| source_event_id | VARCHAR(36) | FK xp_ledger, NULL | 触发事件 |
| earned_at | TIMESTAMP(6) | NOT NULL | 获得时间 |

唯一约束：`user_id + achievement_id`。

## 8. 课程与游戏关联

### game_content_links

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 关联记录 |
| game_code | VARCHAR(40) | NOT NULL | `MAGIC`、`BLIND_BOX`、`TRUTH`、`JAILBREAK` |
| content_id | VARCHAR(36) | FK contents, NOT NULL | 关联课程 |
| knowledge_text | VARCHAR(300) | NOT NULL | 结算页知识解释 |
| sort_order | INT | NOT NULL | 推荐顺序 |
| active | BOOLEAN | NOT NULL | 是否启用 |

唯一约束：`game_code + content_id`。

## 9. 邀请码游戏数据

### 通用约束

- 邀请码为 `VARCHAR(6)` 数字字符串，必须保留前导零。
- 活动邀请码在对应游戏类型中唯一。
- 房间状态以服务端数据库为真相，WebSocket 不保存业务状态。
- 所有房间操作必须校验成员、角色、状态、过期时间和幂等键。
- 游戏结算通过独立奖励服务写入 `xp_ledger`，重复打开结果不得重复发奖。

### magic_game_rooms

沿用现有字段：`id`、`mentor_user_id`、`novice_user_id`、`invite_code`、`status`、两组词条/Prompt/图片、`match_score`、各操作 `request_id`、`next_room_id`、生命周期时间和 `row_version`。

兼容说明：`mentor/novice` 是已落库的内部旧字段名，V0.1 界面和新产品文档分别展示为先手创作者与猜想者，不再表达师徒关系。后续仅在需要数据迁移时更名，不修改旧迁移。

### blind_box_tasks

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 任务 |
| source | VARCHAR(16) | NOT NULL | `SEED` 或 `AI` |
| sketch_url | VARCHAR(1000) | NOT NULL | 需求线稿 |
| vague_requirement | VARCHAR(500) | NOT NULL | 表面需求 |
| hidden_details | TEXT | NOT NULL | 真实隐藏需求，仅结果阶段可见 |
| questions | TEXT | NOT NULL | 三条预设问题 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |

### blind_box_rooms

沿用现有老板、设计者、任务、邀请码、状态、发现记录、音频媒体键、提示词、生成图、评分、重试、互换、生命周期和乐观锁字段。`hidden_details` 永不通过普通任务或进行中快照下发，`realRequirements` 只在 `RESULT` 返回。

### truth_game_rooms

沿用现有卧底、侦探、邀请码、角色卡、人类槽位、回合、道具、延迟公开、投票、证据、互换、生命周期和乐观锁字段。结果前不得通过任何快照或事件泄露 AI 槽位、原始 Prompt 或生成耗时。

### truth_game_messages

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | VARCHAR(36) | PK | 消息 |
| room_id | VARCHAR(36) | FK truth_game_rooms, NOT NULL | 房间 |
| request_id | VARCHAR(36) | UNIQUE, NULL | 人类提交幂等键 |
| round_number | INT | NOT NULL | 回合 |
| speaker | VARCHAR(12) | NOT NULL | 发言槽位 |
| ai_generated | BOOLEAN | NOT NULL | 服务端内部标记，结果前不得下发 |
| body | VARCHAR(120) | NOT NULL | 文本 |
| created_at | TIMESTAMP(6) | NOT NULL | 创建时间 |
| released_at | TIMESTAMP(6) | NULL | 可同时公开时间 |

### jailbreak_game_rooms

沿用现有房主、邀请码、状态、关卡、回合、HP、攻击/失败/提示次数、反馈、守卫回复、裁判结果、处理中攻击、错误、生命周期和乐观锁字段。

### jailbreak_game_members

保存 `room_id`、`user_id`、互斥角色、准备状态和加入时间；唯一约束 `room_id + user_id`。

### jailbreak_game_audio

保存房间、关卡、回合、片段序号、发送者、媒体安全键、MIME、时长、上传幂等键和创建时间。每回合最多 2 条，每条不超过 15 秒和 3 MB。

### jailbreak_game_attempts

保存房间、关卡、回合、操作员、提交幂等键、命令、是否命中防火墙、守卫回复、裁判原因/证据和创建时间。

角色投影：目标、禁词、提示、守卫回复和裁判证据只向情报员返回；操作员只接收当前回合语音与通用反馈；操作员命令不回显给情报员。

## 10. 旧师徒数据退役规则

`learning_tasks`、`task_items`、`mentor_rooms`、`task_submissions`、`mentor_reviews` 和旧 `learning_results` 属于已废止师徒方案。

- V0.1 新客户端和新接口不得创建、查询或展示这些数据。
- 现有迁移和表暂时保留，避免破坏已有开发数据库和历史记录。
- 正式发布前通过新迁移关闭相关入口，并在确认无保留要求后制定归档或删除迁移。
- 旧师徒徽章不得迁移为新奖励系统徽章；新徽章只使用 `achievements` 与 `user_achievements`。

## 11. 注销与删除规则

| 数据 | 注销处理 |
|---|---|
| refresh_tokens | 立即撤销并删除 |
| user_preferences、favorites、viewing_history、quiz_attempts、wrong_answers | 删除 |
| xp_ledger、user_achievements | 删除 |
| 未完成游戏房间 | 取消并移除媒体访问 |
| 已完成游戏记录 | 用户 ID 替换为不可逆匿名标识；媒体按保留期删除 |
| 安全审计 | 仅保留最小化匿名记录和法定必要期限 |

注销操作必须可重试，并通过独立审计确认全部处理步骤完成。
