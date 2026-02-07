-- 1. 유저 설정 테이블 생성
CREATE TABLE user_settings (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_muted BOOLEAN DEFAULT FALSE,
    volume DOUBLE PRECISION DEFAULT 0.5,
    bgm_enabled BOOLEAN DEFAULT TRUE,
    sfx_enabled BOOLEAN DEFAULT TRUE,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 2. 인덱스 추가
CREATE INDEX idx_user_settings_user_id ON user_settings(user_id);

-- 3. 기존 유저들을 위한 기본 설정 데이터 삽입
INSERT INTO user_settings (user_id, is_muted, volume)
SELECT id, FALSE, 0.5 FROM users
ON CONFLICT (user_id) DO NOTHING;