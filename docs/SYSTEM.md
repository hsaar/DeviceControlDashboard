# 시스템 구조와 실행 방법

현재 코드 기준의 설명입니다. 만들고 고친 과정은 [PROJECT.md](PROJECT.md)에 있습니다.

## 구조

```
웹 화면 (React)
   │  HTTP /api/pcs (2초마다 조회)
백엔드 (Spring Boot) ── MySQL (pcs, channels, pc_logs, connection_logs, users)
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
| `GET /api/status` | 서버를 켠 시각, 마지막 백업, Mosquitto(`groupNo` 0)와 보드별 연결 시작 시각, 마지막 메시지 시각, 최근 7일 끊김 횟수 |
| `GET /api/connection-logs` | 연결 이력, 최신순 30개씩(1년 보관). 조건(생략 가능): `groupNo`, `before`(이 id보다 오래된 이력) |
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
| `pc/group{그룹}/bridge/rssi` | ESP32 → 백엔드 | Wi-Fi 신호 세기(dBm, 예: `-60`). 접속할 때와 1분마다 |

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

DB 테이블을 바꿀 때는 `src/main/resources/db/migration`에 `V9__설명.sql`처럼 새 파일을 추가합니다. 이미 적용된 파일은 고치지 않습니다.

### Mosquitto 계정 적용

계정을 적용하면 비밀번호를 아는 서버와 보드만 접속할 수 있고, 보드는 자기 그룹의 토픽만 쓸 수 있습니다. **순서를 지켜야 보드와 서버가 끊기지 않습니다.** 비밀번호 없는 접속은 마지막에 막습니다. 아래는 Mosquitto가 `D:\Mosquitto`에 있는 경우입니다.

1. 서버용 `server`와 보드용 `group1` 계정을 만듭니다. 비밀번호는 서로 다르게, 영문과 숫자로 길게 정합니다. 입력해도 화면에는 보이지 않으므로 **영문 입력 상태인지 먼저 확인**하고, 되도록 복사해서 붙여 넣습니다. `-c`는 파일을 새로 만들므로 첫 계정에만 씁니다.

   ```powershell
   & "D:\Mosquitto\mosquitto_passwd.exe" -c D:\Mosquitto\passwd server
   ```

   ```powershell
   & "D:\Mosquitto\mosquitto_passwd.exe" D:\Mosquitto\passwd group1
   ```

2. `mosquitto.conf`에 다음 줄을 추가하고 Mosquitto를 다시 시작합니다. `allow_anonymous true`는 아직 그대로 둡니다.

   ```
   password_file D:\Mosquitto\passwd
   ```

3. `application-secret.yaml`에 `server`의 비밀번호를 넣고 Spring Boot를 다시 실행합니다.

   ```yaml
   mqtt:
     password: "server 비밀번호"
   ```

4. 보드의 `secrets.h`에 `group1`의 비밀번호를 넣고 펌웨어를 올립니다.

   ```c
   #define MQTT_PASSWORD       "group1 비밀번호"
   ```

5. 시스템 상태 화면에서 Mosquitto와 모든 보드가 "연결됨"이고 보드의 Wi-Fi 신호가 보이는지 확인합니다.
6. 프로젝트의 `mosquitto/aclfile`을 `D:\Mosquitto\aclfile`로 복사합니다. `mosquitto.conf`의 `allow_anonymous`를 `false`로 바꾸고 다음 줄을 추가한 뒤 Mosquitto를 다시 시작합니다.

   ```
   acl_file D:\Mosquitto\aclfile
   ```

Mosquitto를 Windows 서비스로 실행하면 서비스가 계정 파일을 읽을 수 있어야 합니다. `mosquitto_passwd`가 만든 파일은 만든 사람만 읽을 수 있으므로 `SYSTEM`의 읽기 권한을 추가합니다. `/inheritance:r`를 빼면 PC의 다른 사용자도 읽을 수 있게 되니 꼭 함께 씁니다. 처음 한 번만 하면 되고, 계정을 추가해도 권한은 유지됩니다.

```powershell
icacls D:\Mosquitto\passwd /inheritance:r /grant:r "SYSTEM:(R)" "${env:USERNAME}:(F)"
```

문제가 생기면 `allow_anonymous`를 `true`로 되돌리고 `acl_file` 줄을 지운 뒤 다시 시작합니다. 적용한 뒤 `mosquitto_sub`로 확인할 때는 `-u server -P 비밀번호`를 붙입니다. 비밀번호는 네트워크에 암호화되지 않고 전송되므로 내부망에서만 씁니다.

### DB 백업과 복원

서버가 켜져 있으면 하루에 한 번 `C:/Users/사용자이름/pc_control_backup/pc_control_날짜.sql`에 DB 전체를 저장하고 30일이 지난 파일은 지웁니다. 폴더와 보관 기간은 `application.yaml`의 `backup`에서 바꿉니다. 백업 파일에는 계정의 비밀번호 해시가 들어 있으므로 다른 사람에게 보내거나 GitHub에 올리지 마세요.

복원하면 **지금 DB의 내용이 백업한 날의 내용으로 바뀝니다.** Spring Boot를 끄고, 지금 DB도 따로 백업한 뒤 PowerShell에서 실행하세요. 새 PC라면 먼저 빈 DB `pc_control`을 만듭니다. 경로에는 `/`를 씁니다.

```powershell
& "C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe" -u root -p --default-character-set=utf8mb4 pc_control -e "source C:/Users/사용자이름/pc_control_backup/pc_control_2027-01-01.sql"
```
