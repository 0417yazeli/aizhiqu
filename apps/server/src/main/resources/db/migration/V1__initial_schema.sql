CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,
    username VARCHAR(24) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    nickname VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE TABLE refresh_tokens (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    revoked_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE INDEX idx_refresh_user ON refresh_tokens(user_id);

CREATE TABLE categories (
    id VARCHAR(36) PRIMARY KEY,
    slug VARCHAR(40) NOT NULL,
    name VARCHAR(40) NOT NULL,
    sort_order INT NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT uk_category_slug UNIQUE (slug)
);

CREATE TABLE contents (
    id VARCHAR(36) PRIMARY KEY,
    category_id VARCHAR(36) NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(120) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    body TEXT,
    cover_url VARCHAR(500),
    media_url VARCHAR(500),
    source_name VARCHAR(100) NOT NULL,
    age_min INT NOT NULL,
    age_max INT NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    duration_minutes INT NOT NULL,
    featured_weight INT NOT NULL,
    view_count BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_content_category FOREIGN KEY (category_id) REFERENCES categories(id)
);

CREATE INDEX idx_contents_status ON contents(status);
CREATE INDEX idx_contents_category ON contents(category_id);

CREATE TABLE favorites (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    content_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_favorite_user_content UNIQUE (user_id, content_id),
    CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_favorite_content FOREIGN KEY (content_id) REFERENCES contents(id)
);

CREATE TABLE viewing_history (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    content_id VARCHAR(36) NOT NULL,
    progress_seconds INT NOT NULL,
    completed BOOLEAN NOT NULL,
    last_viewed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_history_user_content UNIQUE (user_id, content_id),
    CONSTRAINT fk_history_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_history_content FOREIGN KEY (content_id) REFERENCES contents(id)
);

CREATE TABLE learning_tasks (
    id VARCHAR(36) PRIMARY KEY,
    slug VARCHAR(50) NOT NULL,
    title VARCHAR(80) NOT NULL,
    description VARCHAR(500) NOT NULL,
    version INT NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT uk_learning_task_slug UNIQUE (slug)
);

CREATE TABLE task_items (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    item_type VARCHAR(30) NOT NULL,
    item_value VARCHAR(200) NOT NULL,
    sort_order INT NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT fk_task_item_task FOREIGN KEY (task_id) REFERENCES learning_tasks(id)
);

CREATE INDEX idx_task_items_task ON task_items(task_id, item_type, sort_order);

CREATE TABLE mentor_rooms (
    id VARCHAR(36) PRIMARY KEY,
    task_id VARCHAR(36) NOT NULL,
    mentor_user_id VARCHAR(36) NOT NULL,
    novice_user_id VARCHAR(36),
    invite_code VARCHAR(6) NOT NULL,
    status VARCHAR(40) NOT NULL,
    create_request_id VARCHAR(36) NOT NULL,
    join_request_id VARCHAR(36),
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_room_create_request UNIQUE (create_request_id),
    CONSTRAINT uk_room_join_request UNIQUE (join_request_id),
    CONSTRAINT fk_room_task FOREIGN KEY (task_id) REFERENCES learning_tasks(id),
    CONSTRAINT fk_room_mentor FOREIGN KEY (mentor_user_id) REFERENCES users(id),
    CONSTRAINT fk_room_novice FOREIGN KEY (novice_user_id) REFERENCES users(id)
);

CREATE INDEX idx_room_invite_status ON mentor_rooms(invite_code, status);
CREATE INDEX idx_room_mentor_status ON mentor_rooms(mentor_user_id, status);
CREATE INDEX idx_room_novice_status ON mentor_rooms(novice_user_id, status);

CREATE TABLE task_submissions (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    novice_user_id VARCHAR(36) NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    role_item VARCHAR(200) NOT NULL,
    scene_item VARCHAR(200) NOT NULL,
    tone_item VARCHAR(200) NOT NULL,
    requirement_item VARCHAR(200) NOT NULL,
    prompt_text TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_submission_room UNIQUE (room_id),
    CONSTRAINT uk_submission_request UNIQUE (request_id),
    CONSTRAINT fk_submission_room FOREIGN KEY (room_id) REFERENCES mentor_rooms(id),
    CONSTRAINT fk_submission_novice FOREIGN KEY (novice_user_id) REFERENCES users(id)
);

CREATE TABLE mentor_reviews (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    mentor_user_id VARCHAR(36) NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    goal_checked BOOLEAN NOT NULL,
    context_checked BOOLEAN NOT NULL,
    format_checked BOOLEAN NOT NULL,
    constraint_checked BOOLEAN NOT NULL,
    suggestion VARCHAR(1000) NOT NULL,
    optimized_prompt TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_review_room UNIQUE (room_id),
    CONSTRAINT uk_review_request UNIQUE (request_id),
    CONSTRAINT fk_review_room FOREIGN KEY (room_id) REFERENCES mentor_rooms(id),
    CONSTRAINT fk_review_mentor FOREIGN KEY (mentor_user_id) REFERENCES users(id)
);

CREATE TABLE learning_results (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    badge_code VARCHAR(50) NOT NULL,
    completed_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_result_room UNIQUE (room_id),
    CONSTRAINT uk_result_request UNIQUE (request_id),
    CONSTRAINT fk_result_room FOREIGN KEY (room_id) REFERENCES mentor_rooms(id)
);
