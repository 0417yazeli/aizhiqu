CREATE TABLE blind_box_tasks (
    id VARCHAR(36) PRIMARY KEY,
    source VARCHAR(16) NOT NULL,
    sketch_url VARCHAR(1000) NOT NULL,
    vague_requirement VARCHAR(500) NOT NULL,
    hidden_details TEXT NOT NULL,
    questions TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL
);

CREATE TABLE blind_box_rooms (
    id VARCHAR(36) PRIMARY KEY,
    boss_user_id VARCHAR(36) NOT NULL,
    designer_user_id VARCHAR(36),
    task_id VARCHAR(36) NOT NULL,
    invite_code VARCHAR(6) NOT NULL,
    status VARCHAR(24) NOT NULL,
    asked_question_indexes TEXT,
    discovery_history TEXT,
    free_question_used BOOLEAN NOT NULL DEFAULT FALSE,
    audio_media_key VARCHAR(100),
    audio_mime_type VARCHAR(100),
    designer_prompt TEXT,
    image_media_key VARCHAR(100),
    prompt_score INT,
    image_score INT,
    total_score INT,
    judge_comment VARCHAR(500),
    matched_details TEXT,
    missing_details TEXT,
    judge_error VARCHAR(500),
    next_room_id VARCHAR(36),
    create_request_id VARCHAR(36) NOT NULL,
    join_request_id VARCHAR(36),
    finish_discovery_request_id VARCHAR(36),
    audio_request_id VARCHAR(36),
    prompt_request_id VARCHAR(36),
    retry_request_id VARCHAR(36),
    swap_request_id VARCHAR(36),
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_blind_box_create_request UNIQUE (create_request_id),
    CONSTRAINT uk_blind_box_join_request UNIQUE (join_request_id),
    CONSTRAINT uk_blind_box_audio_request UNIQUE (audio_request_id),
    CONSTRAINT uk_blind_box_prompt_request UNIQUE (prompt_request_id),
    CONSTRAINT uk_blind_box_retry_request UNIQUE (retry_request_id),
    CONSTRAINT uk_blind_box_swap_request UNIQUE (swap_request_id),
    CONSTRAINT fk_blind_box_boss FOREIGN KEY (boss_user_id) REFERENCES users(id),
    CONSTRAINT fk_blind_box_designer FOREIGN KEY (designer_user_id) REFERENCES users(id),
    CONSTRAINT fk_blind_box_task FOREIGN KEY (task_id) REFERENCES blind_box_tasks(id)
);

CREATE INDEX idx_blind_box_invite_status ON blind_box_rooms(invite_code, status);
CREATE INDEX idx_blind_box_boss_status ON blind_box_rooms(boss_user_id, status);
CREATE INDEX idx_blind_box_designer_status ON blind_box_rooms(designer_user_id, status);
