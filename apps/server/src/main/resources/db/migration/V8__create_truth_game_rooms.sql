CREATE TABLE truth_game_rooms (
    id VARCHAR(36) PRIMARY KEY,
    undercover_user_id VARCHAR(36) NOT NULL,
    detective_user_id VARCHAR(36),
    invite_code VARCHAR(6) NOT NULL,
    status VARCHAR(24) NOT NULL,
    character_id VARCHAR(40),
    human_slot VARCHAR(8),
    round_number INT NOT NULL DEFAULT 1,
    pending_constraint VARCHAR(24),
    signal_pending BOOLEAN NOT NULL DEFAULT FALSE,
    mirror_used BOOLEAN NOT NULL DEFAULT FALSE,
    signal_used BOOLEAN NOT NULL DEFAULT FALSE,
    peek_used BOOLEAN NOT NULL DEFAULT FALSE,
    reveal_at TIMESTAMP(6),
    vote_slot VARCHAR(8),
    evidence_message_id VARCHAR(36),
    create_request_id VARCHAR(36) NOT NULL,
    join_request_id VARCHAR(36),
    constraint_request_id VARCHAR(36),
    signal_request_id VARCHAR(36),
    peek_request_id VARCHAR(36),
    mirror_request_id VARCHAR(36),
    vote_request_id VARCHAR(36),
    evidence_request_id VARCHAR(36),
    swap_request_id VARCHAR(36),
    next_room_id VARCHAR(36),
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_truth_create_request UNIQUE (create_request_id),
    CONSTRAINT uk_truth_join_request UNIQUE (join_request_id),
    CONSTRAINT uk_truth_constraint_request UNIQUE (constraint_request_id),
    CONSTRAINT uk_truth_signal_request UNIQUE (signal_request_id),
    CONSTRAINT uk_truth_peek_request UNIQUE (peek_request_id),
    CONSTRAINT uk_truth_mirror_request UNIQUE (mirror_request_id),
    CONSTRAINT uk_truth_vote_request UNIQUE (vote_request_id),
    CONSTRAINT uk_truth_evidence_request UNIQUE (evidence_request_id),
    CONSTRAINT uk_truth_swap_request UNIQUE (swap_request_id),
    CONSTRAINT fk_truth_undercover FOREIGN KEY (undercover_user_id) REFERENCES users(id),
    CONSTRAINT fk_truth_detective FOREIGN KEY (detective_user_id) REFERENCES users(id)
);

CREATE TABLE truth_game_messages (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    request_id VARCHAR(36),
    round_number INT NOT NULL,
    speaker VARCHAR(12) NOT NULL,
    ai_generated BOOLEAN NOT NULL DEFAULT FALSE,
    body VARCHAR(120) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    released_at TIMESTAMP(6),
    CONSTRAINT uk_truth_message_request UNIQUE (request_id),
    CONSTRAINT fk_truth_message_room FOREIGN KEY (room_id) REFERENCES truth_game_rooms(id)
);

CREATE INDEX idx_truth_invite_status ON truth_game_rooms(invite_code, status);
CREATE INDEX idx_truth_undercover_status ON truth_game_rooms(undercover_user_id, status);
CREATE INDEX idx_truth_detective_status ON truth_game_rooms(detective_user_id, status);
CREATE INDEX idx_truth_messages_room ON truth_game_messages(room_id, round_number, created_at);
