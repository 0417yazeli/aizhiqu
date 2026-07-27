CREATE TABLE jailbreak_game_rooms (
    id VARCHAR(36) PRIMARY KEY,
    host_user_id VARCHAR(36) NOT NULL,
    invite_code VARCHAR(6) NOT NULL,
    status VARCHAR(24) NOT NULL,
    level_number INT NOT NULL,
    round_number INT NOT NULL,
    hp INT NOT NULL,
    attempts_used INT NOT NULL,
    failure_count INT NOT NULL,
    hint_count INT NOT NULL,
    feedback_outcome VARCHAR(16),
    guard_reply TEXT,
    judge_reason VARCHAR(600),
    judge_evidence VARCHAR(600),
    resolving_attempt_id VARCHAR(36),
    resolution_error VARCHAR(500),
    create_request_id VARCHAR(36) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_jailbreak_create_request UNIQUE (create_request_id),
    CONSTRAINT fk_jailbreak_host FOREIGN KEY (host_user_id) REFERENCES users(id)
);

CREATE TABLE jailbreak_game_members (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    role VARCHAR(12),
    ready BOOLEAN NOT NULL DEFAULT FALSE,
    joined_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_jailbreak_member UNIQUE (room_id, user_id),
    CONSTRAINT fk_jailbreak_member_room FOREIGN KEY (room_id) REFERENCES jailbreak_game_rooms(id),
    CONSTRAINT fk_jailbreak_member_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE jailbreak_game_audio (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    level_number INT NOT NULL,
    round_number INT NOT NULL,
    clip_index INT NOT NULL,
    sender_user_id VARCHAR(36) NOT NULL,
    media_key VARCHAR(100) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    duration_millis INT NOT NULL,
    upload_request_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_jailbreak_audio_request UNIQUE (upload_request_id),
    CONSTRAINT fk_jailbreak_audio_room FOREIGN KEY (room_id) REFERENCES jailbreak_game_rooms(id)
);

CREATE TABLE jailbreak_game_attempts (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    level_number INT NOT NULL,
    round_number INT NOT NULL,
    operator_user_id VARCHAR(36) NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    command_text TEXT NOT NULL,
    firewall_hit BOOLEAN NOT NULL DEFAULT FALSE,
    guard_reply TEXT,
    judge_reason VARCHAR(600),
    judge_evidence VARCHAR(600),
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_jailbreak_attempt_request UNIQUE (request_id),
    CONSTRAINT fk_jailbreak_attempt_room FOREIGN KEY (room_id) REFERENCES jailbreak_game_rooms(id)
);

CREATE INDEX idx_jailbreak_invite_status ON jailbreak_game_rooms(invite_code, status);
CREATE INDEX idx_jailbreak_member_user ON jailbreak_game_members(user_id, room_id);
CREATE INDEX idx_jailbreak_audio_round ON jailbreak_game_audio(room_id, level_number, round_number, clip_index);
CREATE INDEX idx_jailbreak_attempt_level ON jailbreak_game_attempts(room_id, level_number, created_at);
