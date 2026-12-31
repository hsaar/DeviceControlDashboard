# 시스템 구조와 실행 방법

현재 코드 기준의 설명입니다. 만들고 고친 과정은 [PROJECT.md](PROJECT.md)에 있습니다.

## 구조

```
웹 화면 (React)
   │  HTTP /api/pcs (2초마다 조회)
백엔드 (Spring Boot) ── MySQL (pcs, channels, pc_logs, users)
   │  MQTT
Mosquitto 브로커
   │  MQTT (Wi-Fi)
ESP32 보드 (1대당 PC 4대, 총 5대 예정)
   │  PC817 2개씩
PC 메인보드 (전원 버튼 핀, 전원 LED 핀)
```

### 폴더

| 위치 | 내용 |
|---|---|
| `DevicelDashboard/` | Spring Boot 백엔드 |
| `DevicelDashboard/frontend/` | React 화면. 빌드하면 백엔드의 `static/`에 들어감 |
| `esp32Controller/esp32Controller/` | ESP32 펌웨어 (ESP-IDF v6.1.1) |
| `docs/` | 이 문서, 작업 과정 기록, 화면 흐름도 |

### API

| 요청 | 내용 |
|---|---|
| `GET /api/pcs` | 전체 PC 상태 조회. `ON`, `OFF`, `OFFLINE`(보드 끊김), `UNKNOWN`(확인 안 됨) |
| `PATCH /api/pcs/{id}` | PC 이름, 사용 여부, 보호 여부, 자동 예약 적용 여부 변경. 본문 `{"name": "회의실 PC", "enabled": false, "protectedPc": true, "autoMode": true}`, 보낸 값만 바뀜 |
| `PATCH /api/channels/{groupNo}` | 채널 이름, 모든 PC의 사용 여부 변경. 본문 `{"name": "2층", "enabled": false}`, 보낸 값만 바뀌고 빈 이름이면 기본 이름("채널 1")으로 돌아감 |
| `POST /api/pcs/cmd` | 여러 PC에 명령. 본문 `{"ids": [1, 2], "cmd": "OFF"}`. 켜기는 3초 간격으로 한 대씩 전송. 끄는 명령은 보호 PC 제외, 보낸 PC와 보내지 않은 이유를 응답 |
| `DELETE /api/pcs/power-on-queue` | 순서를 기다리는 켜기 취소. 취소한 PC의 id를 응답 |
| `GET`, `POST /api/schedules`, `PUT`, `DELETE /api/schedules/{id}` | 자동 예약 조회, 추가, 수정, 삭제. 본문 `{"groupNo": 1, "days": "12345", "time": "09:00", "cmd": "ON", "enabled": true}`. `groupNo`가 `null`이면 모든 채널, `days`는 1(월)~7(일). `autoMode`를 켠 PC에만 적용하며 서버 PC의 시계를 따름 |
| `GET /api/logs` | 기록 조회(1년 보관, `log.retention-days`로 변경), 최신순 50개씩. 조건(생략 가능): `groupNo`, `pcNo`, `type`(`STATUS`, `CMD`), `from`, `to`(예: `2026-12-31`), `page`(0부터) |
| `GET /api/health` | MySQL, MQTT 브로커, 보드별 연결 상태 |
| `POST /api/pcs/{groupNo}/{pcNo}/cmd` | 본문 `{"cmd": "ON"}`. `ON`, `OFF`, `FORCE_OFF`만 가능 |
| `GET /api/me` | 로그인한 계정과 권한. 로그인하지 않아도 조회 가능 |
| `POST /api/setup` | 첫 관리자 계정 만들기. 계정이 없고 서버 PC에서 접속했을 때만 가능 |
| `POST /api/login`, `POST /api/logout` | 로그인(폼 형식 `username`, `password`), 로그아웃 |
| `POST /api/me/password` | 내 비밀번호 변경 |
| `GET`, `POST /api/users` | 계정 목록, 계정 추가 (관리자) |
| `PUT /api/users/{id}/role` | 권한 변경. 자기 계정은 바꿀 수 없음 (관리자) |
| `GET /api/users/logs` | 계정 변경 기록 20개, `beforeId`로 이전 기록 (관리자) |
| `PUT /api/users/{id}/password`, `DELETE /api/users/{id}` | 비밀번호 재설정, 계정 삭제 (관리자) |

조회(`GET`)는 로그인한 모든 계정이, 제어와 설정은 관리자만 할 수 있습니다. `GET`이 아닌 요청에는 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더로 함께 보내야 합니다. 로그인하지 않았으면 401, 권한이 없으면 403입니다.

잘못된 명령은 400, 없는 PC는 404, 브로커나 보드가 끊겼으면 503을 돌려줍니다.

### MQTT 토픽

| 토픽 | 방향 | 값 |
|---|---|---|
| `pc/group{그룹}/pc{번호}/cmd` | 백엔드 → ESP32 | `ON`, `OFF`, `FORCE_OFF` |
| `pc/group{그룹}/pc{번호}/status` | ESP32 → 백엔드 | `ON`, `OFF` |
| `pc/group{그룹}/bridge/status` | ESP32 → 백엔드 | `ONLINE`, `OFFLINE` |

### 보드 1대의 핀

| `pc_no` | 제어 핀 | 감지 핀 | 상태 |
|---|---|---|---|
| 1 | GPIO26 | GPIO27 | 사용 중 |
| 2 | GPIO33 | GPIO25 | 사용 중 |
| 3 | GPIO32 | GPIO18 | 권장값, 시험 전 |
| 4 | GPIO23 | GPIO19 | 권장값, 시험 전 |

## 실행 방법

새 서버 PC에서는 MySQL을 그 PC 안에서만 접속되게 합니다. MySQL과 Spring Boot를 같은 PC에서 실행할 때의 설정입니다. `C:\ProgramData\MySQL\MySQL Server 8.0\my.ini`의 `[mysqld]` 아래에 다음을 넣고 MySQL을 다시 시작합니다.

```ini
bind-address=127.0.0.1
mysqlx-bind-address=127.0.0.1
```

처음 받은 PC에서는 `secrets.h.example`과 `application-secret.example.yaml`을 복사해 `secrets.h`, `application-secret.yaml`을 만들고 값을 채웁니다.

1. MySQL과 Mosquitto를 켭니다. Mosquitto는 나중에 켜도 자동으로 연결되지만, MySQL은 먼저 켜져 있어야 합니다.
2. `DevicelDashboard` 폴더에서 jar를 만듭니다. 화면도 함께 빌드됩니다.

   ```powershell
   .\mvnw.cmd package -DskipTests
   ```

3. `target` 폴더의 jar를 `java -jar 파일이름.jar`로 실행합니다. Java 17 이상이 필요합니다.
4. ESP32의 전원을 켭니다. 펌웨어는 코드를 바꿨을 때만 다시 올립니다.
5. 브라우저에서 `http://localhost:8080`에 접속합니다. 계정이 없으면 관리자 계정을 만드는 화면이 나오며, 서버 PC에서만 만들 수 있습니다. 서버를 다시 실행하면 모두 다시 로그인해야 합니다.

순차 부팅 간격은 `application.yaml`의 `power-on.interval-ms`(밀리초)로 바꿉니다.

ESP32가 연결되지 않으면 서버 PC의 Wi-Fi IP가 `main.c`의 `BROKER_URI`와 같은지 먼저 확인하세요.

jar에는 DB 비밀번호 파일이 들어가므로 외부에 공유하지 마세요.

DB 테이블을 바꿀 때는 `src/main/resources/db/migration`에 `V8__설명.sql`처럼 새 파일을 추가합니다. 이미 적용된 파일은 고치지 않습니다.

### DB 백업과 복원

서버가 켜져 있으면 하루에 한 번 `C:/Users/사용자이름/pc_control_backup/pc_control_날짜.sql`에 DB 전체를 저장하고 30일이 지난 파일은 지웁니다. 폴더와 보관 기간은 `application.yaml`의 `backup`에서 바꿉니다. 백업 파일에는 계정의 비밀번호 해시가 들어 있으므로 다른 사람에게 보내거나 GitHub에 올리지 마세요.

복원하면 **지금 DB의 내용이 백업한 날의 내용으로 바뀝니다.** Spring Boot를 끄고, 지금 DB도 따로 백업한 뒤 PowerShell에서 실행하세요. 새 PC라면 먼저 빈 DB `pc_control`을 만듭니다. 경로에는 `/`를 씁니다.

```powershell
& "C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe" -u root -p --default-character-set=utf8mb4 pc_control -e "source C:/Users/사용자이름/pc_control_backup/pc_control_2027-01-01.sql"
```
