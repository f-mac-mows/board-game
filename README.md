# 🎲 Multi-BoardGame Platform: Walrung

> 기획부터 인프라, 하이브리드 스토리지 파이프라인 및 실시간 네트워킹까지 전 과정을 주도한 1인 풀스택 보드게임 플랫폼입니다. AI Agent와의 긴밀한 사전 설계 검증(Architecture-Driven Development)을 거쳐 구현되었으며, 실시간 트래픽 최적화와 해킹 방지를 위한 서버 사이드 데이터 무결성 검증에 초점을 맞추었습니다.

🔗 **Live Demo:** [https://walrung.com](https://walrung.com) *(현재 Frontend 활성화)*

## 🎬 Core Gameplay Demo
*(여기에 플레이 영상 GIF 또는 유튜브 미등록 링크를 1~2개 추가해 주세요. 예: 실시간 좌표 동기화, 타임아웃 패널티 복구 장면)*
- **Rummikub:** 실시간 타일 드래그 동기화 및 턴 타임아웃 시 보드판 스냅샷 롤백 데모
- **Yacht Dice:** 실시간 턴 마스터 제어 및 스코어 매트릭스 동기화 데모

---

## 🚀 Key Architecture Points
- **Polyglot Persistence (다원화 저장소):** 비즈니스 성격에 따른 PostgreSQL, MongoDB, Redis 분산 설계
- **Real-time Networking Optimization:** STOMP 웹소켓 레이어 Throttling 적용을 통한 패킷 오버헤드 80% 절감
- **Event-Driven Timeout Guard:** Redis Keyspace Notification을 활용한 WAS 스레드-프리(Thread-free) 비동기 타임아웃 정산
- **Strict Data Integrity:** 클라이언트 변조를 원천 차단하는 서버 사이드 패킷 매트릭스 전수 검증 기법 도입

---

## 🛠️ Tech Stack
- **Language & Toolchain:** Java 17
- **Framework:** Spring Boot 3.5.9, Spring Security, Spring Messaging
- **Persistence & Migration:** PostgreSQL, MongoDB, Redis, Flyway
- **Infrastructure:** Docker, Ubuntu (UTM Virtualization), Nginx, Cloudflare Pages/Workers
- **Real-time Engine:** WebSocket (STOMP Protocol)
- **Testing:** JUnit 5, Mockito

---

## 🗄️ System Architecture & Data Flow

### 1. Hybrid Storage Layer
- **PostgreSQL (`game_db`)**: 유저 프로필, 재화 자산, 게임 타입별 독립적 숙련도 기반 MMR(랭킹) 트랜잭션 관리 (`ddl-auto: none` 및 `Flyway` 형상 관리 일원화)
- **MongoDB (`game_logs`)**: 대용량 복기 스냅샷 데이터 및 플레이어별 최종 판정 아카이브 유연 적재
- **Redis Cache**: 실시간 룸 세션 데이터 정보 저장, Matchmaking Queue 제어, 웹소켓 인증 세션 관리

### 2. Live Core Logic Game Engine
- **Rummikub Engine:** 수평 X 좌표 기준 오름차순 정렬 및 조커(Joker) 와일드카드의 수학적 연속성/가상 스케일 값 동적 역산 알고리즘 탑재 (`RummikubValidator`)
- **Yacht Dice Engine:** 실시간 턴 마스터 제어, 스코어 매트릭스 중복 기입(어뷰징) 원천 차단 가드 및 타임아웃 0점 패널티 강제 정산 구현

---

## 💻 Infrastructure Configuration

고정 인프라 비용 제로화(Zero-Cost)를 위해 로컬 가상화 환경(Ubuntu Linux on UTM) 위에 Docker Compose를 활용하여 전체 백엔드 시스템을 오케스트레이션합니다.

```bash
# 1. UTM 가상화 Linux 환경 내 하이브리드 인프라 컨테이너 구동 (PostgreSQL, MongoDB, Redis)
docker compose up -d

# 2. 애플리케이션 빌드 및 애플리케이션 가동
./gradlew bootRun

# 3. Docker Compose Services
board-game-db (PostgreSQL 15): 로컬 영속 볼륨 분리 (./data/postgres)
board-game-mongo (MongoDB latest): 로그 적재용 영속 볼륨 분리 (./data/mongo)
board-game-redis (Redis latest): redis-server --notify-keyspace-events Ex 옵션을 통한 만료 이벤트 브로드캐스트 활성화