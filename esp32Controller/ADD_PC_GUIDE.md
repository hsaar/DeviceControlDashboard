# PC 추가 가이드

ESP32 보드 1대에 PC 4대를 연결합니다. 보드 번호가 DB의 `group_no`, 보드 안의 PC 번호가 `pc_no`입니다.

| 상황 | 할 일 |
|---|---|
| 이미 쓰는 보드에 PC를 추가 (보드당 4대까지) | **A**만 |
| 보드에 자리가 없어 새 보드를 추가 | **B**를 한 뒤 PC마다 **A** |

백엔드와 화면은 수정하지 않습니다. DB에 등록된 PC가 자동으로 나옵니다.

---

## 0. 처음 한 번만: 핀 4개를 미리 등록

`esp32Controller/main/main.c`에 4대분을 미리 넣어 두면, 다음부터는 **배선만** 하면 됩니다. 아직 연결하지 않은 자리는 OFF로 표시됩니다.

```c
#define PC_COUNT            4
```

```c
static pc_channel_t pcs[PC_COUNT] = {
    //         pc_no, 제어 핀,   감지 핀
    PC_CHANNEL(1, GPIO_NUM_26, GPIO_NUM_27),
    PC_CHANNEL(2, GPIO_NUM_33, GPIO_NUM_25),
    PC_CHANNEL(3, GPIO_NUM_32, GPIO_NUM_18),
    PC_CHANNEL(4, GPIO_NUM_23, GPIO_NUM_19),
};
```

`PC_COUNT`와 표의 줄 수는 같아야 합니다. 수정한 뒤 빌드해서 보드에 올립니다 (아래 "빌드와 업로드").

### 핀 표 (모든 보드 공통)

| `pc_no` | 제어 핀 | 감지 핀 |
|---|---|---|
| 1 | GPIO26 | GPIO27 |
| 2 | GPIO33 | GPIO25 |
| 3 | GPIO32 | GPIO18 |
| 4 | GPIO23 | GPIO19 |

3, 4번은 권장 핀입니다. 다른 핀을 쓰면 `main.c`와 이 표, 아래 그림을 함께 고치세요.

### 보드 전체 연결

![보드 1대에 PC 4대를 연결한 그림](images/wiring-board.svg)

+와 − 두 선을 하나로 줄여 그렸습니다. 선 하나하나의 연결은 A의 배선 그림을 보세요.

---

## A. 기존 보드에 PC 추가

### 준비물 (PC 1대당)

- PC817 2개
- 1kΩ 저항 2개
- 10kΩ 저항 1개

### 1) DB 번호 확인

```sql
SELECT group_no, pc_no, name, status FROM pcs WHERE group_no = 1 ORDER BY pc_no;
```

연결할 `group_no`, `pc_no`가 있으면 넘어갑니다. 없을 때만 추가합니다.

```sql
INSERT INTO pcs (group_no, pc_no, name, status) VALUES (1, 3, 'PC-03', 'UNKNOWN');
```

### 2) 배선

**PC 전원을 끄고 전원 코드를 뽑은 뒤**, ESP32 전원도 끄고 작업합니다.

![PC 1대 배선도](images/wiring-one-pc.svg)

그림은 PC 1 기준입니다. 다른 PC는 제어 핀과 감지 핀 번호만 위 핀 표대로 바꾸세요. PC817 #1과 #2는 **방향이 서로 반대**이니 1번 핀 표시(동그란 점)를 확인하고 꽂으세요.

전원 제어 (PC817 #1)

| PC817 핀 | 연결할 곳 |
|---|---|
| 1 | 1kΩ → 제어 핀 |
| 2 | ESP32 GND |
| 3 | 메인보드 PWR_SW − |
| 4 | 메인보드 PWR_SW + |

10kΩ 저항은 제어 핀과 ESP32 GND 사이에 답니다 (1kΩ보다 ESP32 쪽).

상태 감지 (PC817 #2)

| PC817 핀 | 연결할 곳 |
|---|---|
| 1 | 1kΩ → 메인보드 PWR_LED + |
| 2 | 메인보드 PWR_LED − |
| 3 | ESP32 GND |
| 4 | 감지 핀 |

ESP32 GND와 PC GND는 서로 연결하지 않습니다.

### 3) 확인

버튼을 누르기 전에 **상태 표시부터** 확인합니다.

1. Mosquitto → Spring Boot → ESP32 순서로 켭니다.
2. PC 본체 버튼으로 켜고 꺼 보면서 화면(`localhost:8080`)의 ON/OFF가 따라 바뀌는지 봅니다.
3. 상태가 맞으면 화면의 POWER로 켜기와 끄기를 확인합니다.
4. STOP(강제 종료)은 저장할 작업이 없을 때 확인합니다.

---

## B. 새 보드 추가

`main.c`에서 **`GROUP_NO` 하나만** 새 보드 번호로 바꿉니다. 아래는 2번 보드 예시입니다.

```c
#define GROUP_NO            2
```

토픽과 `client_id`는 이 번호로 자동으로 만들어집니다. 핀 번호와 `pc_no`(1~4)는 모든 보드가 같습니다.

- **번호가 겹치는 보드가 있으면 안 됩니다.** 두 보드가 서로 연결을 끊고, 한 PC에 보낸 명령에 다른 PC가 반응할 수 있습니다.
- 보드에 번호 스티커를 붙여 두고, 기존 보드에 다른 번호의 코드를 올리지 않게 주의하세요.

### Mosquitto 비밀번호

보드마다 계정과 비밀번호가 다릅니다. 계정 이름은 `group`에 보드 번호를 붙인 것이고, 펌웨어가 `GROUP_NO`로 자동으로 만듭니다.

1. 영문과 숫자로 16자 이상의 새 비밀번호를 정해 비밀번호 관리 앱에 적어 둡니다. 한글 입력 상태에서 치면 다른 비밀번호가 됩니다.
2. `secrets.h`의 `MQTT_PASSWORD`를 새 비밀번호로 바꿉니다. Wi-Fi 정보는 그대로 둡니다.

   ```c
   #define MQTT_PASSWORD       "group2 비밀번호"
   ```

3. 아래 명령으로 계정을 추가합니다. 비밀번호는 `secrets.h`에서 따옴표 없이 복사해 붙여 넣습니다. `-c`는 기존 계정을 모두 지우므로 붙이지 않습니다.

```powershell
& "D:\Mosquitto\mosquitto_passwd.exe" D:\Mosquitto\passwd group2
```

4. Mosquitto를 다시 시작합니다.

`secrets.h`에는 지금 올릴 보드의 비밀번호 하나만 들어갑니다. **`GROUP_NO`와 `MQTT_PASSWORD`는 항상 함께 바꿉니다.** 예전 보드에 다시 올릴 때도 그 보드의 번호와 비밀번호로 되돌립니다. 둘이 맞지 않으면 모니터에 `not authorized`가 나옵니다.

빌드해서 새 보드에 올린 뒤, PC마다 **A**를 진행합니다.

### 20대 배치

| 보드 | `GROUP_NO` (= `group_no`) | `pc_no` |
|---|---|---|
| 1번 | 1 | 1~4 |
| 2번 | 2 | 1~4 |
| 3번 | 3 | 1~4 |
| 4번 | 4 | 1~4 |
| 5번 | 5 | 1~4 |

---

## 빌드와 업로드

VS Code에서 `esp32Controller/esp32Controller` 폴더를 열고 ESP-IDF 확장을 사용합니다.

1. 폴더를 옮긴 뒤 처음 빌드한다면 **Full Clean**을 먼저 실행합니다. 예전 경로가 남아 있으면 빌드가 실패합니다.
2. `main/secrets.h`(Wi-Fi 정보와 MQTT 비밀번호)와 `BROKER_URI`(서버 PC의 IP)를 확인합니다.
3. ESP32를 USB로 연결하고 포트를 고릅니다.
4. **Build → Flash → Monitor** 순서로 실행합니다.
5. 모니터에 `MQTT Connected!`와 `Subscribed to pc/group…/cmd` 4줄이 나오면 정상입니다.

---

## 안 될 때

ESP32가 보내는 값을 직접 볼 수 있습니다.

```powershell
& "D:\Mosquitto\mosquitto_sub.exe" -h localhost -t "pc/#" -v
```

| 증상 | 확인할 것 |
|---|---|
| 화면에 PC가 없음 | DB `pcs` 테이블에 해당 번호가 있는지 |
| 계속 `UNKNOWN` | 토픽의 그룹·PC 번호가 DB와 같은지, ESP32가 MQTT에 연결됐는지 |
| PC가 켜졌는데 `OFF` | PC817 #2의 1번과 2번 극성, 감지 핀 번호 |
| 상태는 맞는데 버튼에 반응 없음 | PC817 #1의 3번과 4번 극성, 제어 핀 번호 |
| 다른 PC가 켜지거나 꺼짐 | **즉시 ESP32 전원을 끄고** `GROUP_NO`와 배선 확인 |
| 버튼을 연달아 눌렀는데 한 번만 동작 | 정상. 상태가 안 바뀌면 3초 동안 다시 누르지 않음 (강제 종료는 예외) |
| ESP32가 연결과 끊김을 반복 | 다른 보드와 `GROUP_NO`가 겹치는지 |
| ESP32가 MQTT에 연결 못 함 | `BROKER_URI`의 IP, Mosquitto 실행 여부, 방화벽의 1883 포트, `secrets.h`의 `MQTT_PASSWORD` |
| Spring Boot가 시작 안 됨 | Mosquitto와 MySQL이 먼저 켜져 있는지 |

ESP32가 꺼져 있어도 화면에는 마지막 상태가 그대로 남습니다.
