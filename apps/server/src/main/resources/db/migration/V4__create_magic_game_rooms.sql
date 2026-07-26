CREATE TABLE magic_game_rooms (
    id VARCHAR(36) PRIMARY KEY,
    mentor_user_id VARCHAR(36) NOT NULL,
    novice_user_id VARCHAR(36),
    invite_code VARCHAR(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    mentor_terms TEXT,
    mentor_prompt TEXT,
    mentor_image_url VARCHAR(1000),
    novice_terms TEXT,
    novice_prompt TEXT,
    novice_image_url VARCHAR(1000),
    match_score INT,
    create_request_id VARCHAR(36) NOT NULL,
    join_request_id VARCHAR(36),
    mentor_cast_request_id VARCHAR(36),
    novice_cast_request_id VARCHAR(36),
    swap_request_id VARCHAR(36),
    expires_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_magic_create_request UNIQUE (create_request_id),
    CONSTRAINT uk_magic_join_request UNIQUE (join_request_id),
    CONSTRAINT uk_magic_mentor_cast_request UNIQUE (mentor_cast_request_id),
    CONSTRAINT uk_magic_novice_cast_request UNIQUE (novice_cast_request_id),
    CONSTRAINT uk_magic_swap_request UNIQUE (swap_request_id),
    CONSTRAINT fk_magic_mentor FOREIGN KEY (mentor_user_id) REFERENCES users(id),
    CONSTRAINT fk_magic_novice FOREIGN KEY (novice_user_id) REFERENCES users(id)
);

CREATE INDEX idx_magic_invite_status ON magic_game_rooms(invite_code, status);
CREATE INDEX idx_magic_mentor_status ON magic_game_rooms(mentor_user_id, status);
CREATE INDEX idx_magic_novice_status ON magic_game_rooms(novice_user_id, status);
