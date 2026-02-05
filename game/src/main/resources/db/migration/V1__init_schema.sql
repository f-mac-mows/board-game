-- 업적 마스터
CREATE TABLE achievement (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) UNIQUE NOT NULL,
    category VARCHAR(50),
    title VARCHAR(255),
    description TEXT,
    icon VARCHAR(255),
    max_progress INTEGER NOT NULL,
    "type" VARCHAR(50),
    "value" VARCHAR(255),
    label VARCHAR(255),
    is_hidden BOOLEAN DEFAULT FALSE
);

-- 게임 마스터 (MMR/EXP 밸런스 데이터)
CREATE TABLE game_master (
    game_type VARCHAR(50) PRIMARY KEY,
    win_exp BIGINT,
    loss_exp BIGINT,
    draw_exp BIGINT,
    win_mmr INTEGER,
    loss_mmr INTEGER,
    win_reward_type VARCHAR(50), win_reward_value VARCHAR(255), win_reward_label VARCHAR(255),
    loss_reward_type VARCHAR(50), loss_reward_value VARCHAR(255), loss_reward_label VARCHAR(255),
    draw_reward_type VARCHAR(50), draw_reward_value VARCHAR(255), draw_reward_label VARCHAR(255)
);

-- 유저 및 자산
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    nickname VARCHAR(50) UNIQUE NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    oauth_provider VARCHAR(50),
    oauth_id VARCHAR(255),
    is_profile_completed BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    last_login_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE TABLE user_assets (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT UNIQUE NOT NULL REFERENCES users(id),
    gold BIGINT DEFAULT 0,
    point BIGINT DEFAULT 0
);

CREATE TABLE user_stats (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    game_type VARCHAR(50) NOT NULL,
    level INTEGER DEFAULT 1,
    exp BIGINT DEFAULT 0,
    required_exp BIGINT,
    wins INTEGER DEFAULT 0,
    losses INTEGER DEFAULT 0,
    draws INTEGER DEFAULT 0,
    mmr INTEGER DEFAULT 1000
);

-- 계정 통합 통계 (전체 레벨/경험치)
CREATE TABLE user_account_stat (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    level INTEGER DEFAULT 1,
    exp BIGINT DEFAULT 0,
    required_exp BIGINT DEFAULT 100,
    total_games_played INTEGER DEFAULT 0
);

-- 게임방 및 게임
CREATE TABLE game_rooms (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255),
    host_nickname VARCHAR(50),
    game_type VARCHAR(50),
    status VARCHAR(50) DEFAULT 'WAITING',
    max_players INTEGER NOT NULL,
    current_players INTEGER DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT game_rooms_game_type_check 
    CHECK (game_type IN (
        'YACHT', 
        'GOMOKU', 
        'ONECARD', 
        'BLACKJACK', 
        'COCKROACH_POKER', 
        'NO_THANKS', 
        'LEXIO', 
        'RUMMIKUB', 
        'DALMUTI'
    ))
);

-- 야추 게임 데이터
CREATE TABLE yacht_game (
    id BIGSERIAL PRIMARY KEY,
    room_id BIGINT REFERENCES game_rooms(id),
    turn_nickname VARCHAR(50),
    dice_values VARCHAR(50) DEFAULT 'e,e,e,e,e',
    remaining_rolls INTEGER DEFAULT 3,
    winner_nickname VARCHAR(50),
    status VARCHAR(50) DEFAULT 'IN_PROGRESS'
);

-- 루미큐브 게임 데이터
CREATE TABLE rummikub_game (
    room_id BIGINT PRIMARY KEY REFERENCES game_rooms(id),
    tile_pool TEXT,
    current_turn_nickname VARCHAR(50),
    status VARCHAR(50) DEFAULT 'IN_PROGRESS'
);

CREATE TABLE rummikub_player (
    id BIGSERIAL PRIMARY KEY,
    game_id BIGINT REFERENCES rummikub_game(room_id),
    nickname VARCHAR(50),
    hand_tiles TEXT,
    has_melded BOOLEAN DEFAULT FALSE
);

-- 1. 이메일 블랙리스트
CREATE TABLE email_blacklist (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 2. 칭호 마스터 (Title)
CREATE TABLE title (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    color_code VARCHAR(7)
);

-- 3. 유저-칭호 (N:M 매핑 테이블)
CREATE TABLE user_title (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    title_id BIGINT NOT NULL REFERENCES title(id),
    is_equipped BOOLEAN DEFAULT FALSE,
    acquired_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_user_title UNIQUE (user_id, title_id)
);

-- 4. 퀘스트 마스터
CREATE TABLE quest (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255),
    description TEXT,
    task_type VARCHAR(50),
    game_type VARCHAR(50),
    target_value INTEGER,
    "type" VARCHAR(50),
    "value" VARCHAR(255),
    label VARCHAR(255)
);

-- 5. 유저-퀘스트 (진행 상태)
CREATE TABLE user_quest (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    quest_id BIGINT NOT NULL REFERENCES quest(id),
    current_value INTEGER DEFAULT 0,
    is_completed BOOLEAN DEFAULT FALSE,
    is_claimed BOOLEAN DEFAULT FALSE,
    assigned_date DATE NOT NULL,
    CONSTRAINT uq_user_quest_date UNIQUE (user_id, quest_id, assigned_date)
);

-- 유저 업적 진행도 및 달성 기록
CREATE TABLE user_achievement (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    achievement_id BIGINT NOT NULL REFERENCES achievement(id) ON DELETE CASCADE,
    current_progress INTEGER DEFAULT 0,
    is_completed BOOLEAN DEFAULT FALSE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    is_rewarded BOOLEAN DEFAULT FALSE,
    -- 동일 유저가 동일 업적을 중복으로 가질 수 없도록 유니크 제약 조건 추가
    CONSTRAINT uq_user_achievement UNIQUE (user_id, achievement_id)
);

-- 6. 루미큐브 테이블 세트 (바닥에 놓인 타일들)
CREATE TABLE rummikub_table_set (
    id BIGSERIAL PRIMARY KEY,
    game_id BIGINT REFERENCES rummikub_game(room_id),
    tiles TEXT,
    set_order INTEGER
);

-- 7. 야추 스코어카드
CREATE TABLE yacht_score_card (
    id BIGSERIAL PRIMARY KEY,
    game_id BIGINT REFERENCES yacht_game(id),
    nickname VARCHAR(50),
    ones INTEGER, twos INTEGER, threes INTEGER, fours INTEGER, fives INTEGER, sixes INTEGER,
    choice INTEGER, four_of_a_kind INTEGER, full_house INTEGER, 
    small_straight INTEGER, large_straight INTEGER, yacht INTEGER,
    total_score INTEGER DEFAULT 0
);

-- 레벨 마스터 (경험치 및 레벨업 보상 데이터)
CREATE TABLE level_master (
    id BIGSERIAL PRIMARY KEY,
    level_type VARCHAR(50) NOT NULL, 
    game_type VARCHAR(50),           
    level INTEGER NOT NULL,
    required_exp BIGINT NOT NULL,
    "type" VARCHAR(50),
    "value" VARCHAR(255),
    label VARCHAR(255)
);