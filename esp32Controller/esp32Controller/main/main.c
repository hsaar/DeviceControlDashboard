#include <stdio.h>
#include <string.h>
#include <stdint.h>
#include "freertos/FreeRTOS.h"
#include "freertos/task.h"
#include "esp_wifi.h"
#include "esp_event.h"
#include "esp_log.h"
#include "esp_netif.h"
#include "nvs_flash.h"
#include "driver/gpio.h"
#include "mqtt_client.h"
#include "secrets.h"   // WIFI_SSID, WIFI_PASSWORD, MQTT_PASSWORD (secrets.h.example 참고)

#ifndef MQTT_PASSWORD
#define MQTT_PASSWORD       ""      // 비어 있으면 계정 없이 접속
#endif

// 1. 본인 Windows PC IP로 수정하세요 (Wi-Fi 정보는 secrets.h)
#define BROKER_URI          "mqtt://192.168.0.18:1883"

// 2. 보드 번호 (DB의 group_no). 보드마다 이 숫자 하나만 바꾸세요.
#define GROUP_NO            1

// 3. 이 보드에 연결한 PC 수. 바꾸면 아래 pcs 표의 줄 수도 맞추세요.
#define PC_COUNT            2

#define SENSE_SAMPLE_MS     20      // 감지 핀을 읽는 간격
#define SENSE_STABLE_COUNT  5       // 같은 값이 연속 5번(100ms) 나와야 상태 변화로 인정
#define COOLDOWN_MS         3000    // 상태가 안 바뀌었을 때 버튼을 다시 누르기까지의 대기
#define KEEPALIVE_SEC       30      // 보드 전원이 끊기면 이 시간의 1.5배쯤 뒤에 끊김으로 표시됨
#define RSSI_INTERVAL_MS    60000   // Wi-Fi 신호 세기를 보내는 간격

// 토픽과 client_id는 GROUP_NO로 자동 생성됩니다.
#define STR_(x)             #x
#define STR(x)              STR_(x)
#define TOPIC_GROUP         "pc/group" STR(GROUP_NO)
#define TOPIC_BRIDGE_STATUS TOPIC_GROUP "/bridge/status"
#define TOPIC_BRIDGE_RSSI   TOPIC_GROUP "/bridge/rssi"
#define MQTT_USERNAME       "group" STR(GROUP_NO)   // Mosquitto의 aclfile이 이 이름으로 토픽을 제한함
#define MQTT_CLIENT_ID      "esp32_group_" STR(GROUP_NO)
#define PC_CHANNEL(pc_no, ctrl, sense) \
    { .id = pc_no, .ctrl_gpio = ctrl, .sense_gpio = sense, \
      .topic_cmd = TOPIC_GROUP "/pc" #pc_no "/cmd", \
      .topic_status = TOPIC_GROUP "/pc" #pc_no "/status" }

typedef struct {
    int id;
    gpio_num_t ctrl_gpio;
    gpio_num_t sense_gpio;
    const char *topic_cmd;
    const char *topic_status;
    volatile int last_state;        // 안정화된 전원 상태 (1=ON, 0=OFF)
    int change_count;               // last_state와 다른 값이 연속으로 나온 횟수
    volatile bool is_pulsing;
    bool has_pulsed;
    int state_at_pulse;             // 마지막으로 버튼을 누를 때의 상태
    volatile TickType_t pulse_end;  // 마지막 펄스가 끝난 시각
} pc_channel_t;

typedef struct {
    int pc_idx;
    int duration_ms;
} pulse_args_t;

static pc_channel_t pcs[PC_COUNT] = {
    //         pc_no, 제어 핀,   감지 핀
    PC_CHANNEL(1, GPIO_NUM_26, GPIO_NUM_27),
    PC_CHANNEL(2, GPIO_NUM_33, GPIO_NUM_25),
};

static const char *TAG = "MQTT_MULTI_PC";
static esp_mqtt_client_handle_t mqtt_client = NULL;
static volatile bool mqtt_connected = false;
static volatile bool rssi_due = false;  // 접속하면 바로 한 번 보낸다.

static int read_sense_pin(int idx)
{
    return (gpio_get_level(pcs[idx].sense_gpio) == 0) ? 1 : 0;
}

static void power_pulse_task(void *pvParameters)
{
    pulse_args_t *args = (pulse_args_t *)pvParameters;
    int idx = args->pc_idx;
    int duration_ms = args->duration_ms;

    ESP_LOGI(TAG, "[PC #%d] Executing Power Pulse: %d ms", pcs[idx].id, duration_ms);
    gpio_set_level(pcs[idx].ctrl_gpio, 1);
    vTaskDelay(pdMS_TO_TICKS(duration_ms));
    gpio_set_level(pcs[idx].ctrl_gpio, 0);

    ESP_LOGI(TAG, "[PC #%d] Power Pulse Finished", pcs[idx].id);
    pcs[idx].pulse_end = xTaskGetTickCount();
    pcs[idx].is_pulsing = false;
    free(args);
    vTaskDelete(NULL);
}

static void trigger_power_pulse(int idx, int duration_ms, bool is_force)
{
    if (pcs[idx].is_pulsing) {
        ESP_LOGW(TAG, "[PC #%d] Pulse already running. Ignored.", pcs[idx].id);
        return;
    }
    // 방금 눌렀는데 상태가 아직 그대로면 다시 누르지 않는다. 강제 종료는 기다리지 않는다.
    if (!is_force && pcs[idx].has_pulsed && pcs[idx].last_state == pcs[idx].state_at_pulse &&
        xTaskGetTickCount() - pcs[idx].pulse_end < pdMS_TO_TICKS(COOLDOWN_MS)) {
        ESP_LOGW(TAG, "[PC #%d] Cooldown: waiting for state change. Ignored.", pcs[idx].id);
        return;
    }
    pcs[idx].is_pulsing = true;
    pulse_args_t *args = malloc(sizeof(pulse_args_t));
    if (args == NULL) {
        pcs[idx].is_pulsing = false;
        return;
    }
    args->pc_idx = idx;
    args->duration_ms = duration_ms;
    pcs[idx].state_at_pulse = pcs[idx].last_state;
    pcs[idx].has_pulsed = true;
    xTaskCreate(power_pulse_task, "pwr_pulse", 2048, args, 5, NULL);
}

static void mqtt_event_handler(void *handler_args, esp_event_base_t base, int32_t event_id, void *event_data)
{
    esp_mqtt_event_handle_t event = event_data;

    switch ((esp_mqtt_event_id_t)event_id) {
    case MQTT_EVENT_CONNECTED:
        ESP_LOGI(TAG, "MQTT Connected!");
        mqtt_connected = true;

        esp_mqtt_client_publish(mqtt_client, TOPIC_BRIDGE_STATUS, "ONLINE", 0, 1, 1);

        for (int i = 0; i < PC_COUNT; i++) {
            esp_mqtt_client_publish(mqtt_client, pcs[i].topic_status, pcs[i].last_state ? "ON" : "OFF", 0, 1, 1);
            esp_mqtt_client_subscribe(mqtt_client, pcs[i].topic_cmd, 1);
            ESP_LOGI(TAG, "Subscribed to %s", pcs[i].topic_cmd);
        }
        rssi_due = true;
        break;

    case MQTT_EVENT_DISCONNECTED:
        ESP_LOGW(TAG, "MQTT Disconnected");
        mqtt_connected = false;
        break;

    case MQTT_EVENT_DATA:
        ESP_LOGI(TAG, "MQTT Received -> Topic: %.*s | Payload: %.*s (len=%d)",
                 event->topic_len, event->topic, event->data_len, event->data, event->data_len);

        for (int i = 0; i < PC_COUNT; i++) {
            size_t tlen = strlen(pcs[i].topic_cmd);
            if (event->topic_len == tlen && strncmp(event->topic, pcs[i].topic_cmd, tlen) == 0) {
                int current_on = pcs[i].last_state;
                if (event->data_len == 9 && strncmp(event->data, "FORCE_OFF", 9) == 0) {
                    if (current_on) trigger_power_pulse(i, 5000, true);
                    else ESP_LOGW(TAG, "[PC #%d] Interlock: Already OFF", pcs[i].id);
                } else if (event->data_len == 2 && strncmp(event->data, "ON", 2) == 0) {
                    if (!current_on) trigger_power_pulse(i, 500, false);
                    else ESP_LOGW(TAG, "[PC #%d] Interlock: Already ON", pcs[i].id);
                } else if (event->data_len == 3 && strncmp(event->data, "OFF", 3) == 0) {
                    if (current_on) trigger_power_pulse(i, 500, false);
                    else ESP_LOGW(TAG, "[PC #%d] Interlock: Already OFF", pcs[i].id);
                } else {
                    ESP_LOGW(TAG, "[PC #%d] Unknown payload!", pcs[i].id);
                }
                break;
            }
        }
        break;

    case MQTT_EVENT_ERROR:
        ESP_LOGE(TAG, "MQTT_EVENT_ERROR");
        break;

    default:
        break;
    }
}

static void mqtt_app_start(void)
{
    esp_mqtt_client_config_t mqtt_cfg = {
        .broker.address.uri = BROKER_URI,
        .credentials.client_id = MQTT_CLIENT_ID,
        .session.keepalive = KEEPALIVE_SEC,
        .session.last_will = {
            .topic = TOPIC_BRIDGE_STATUS,
            .msg = "OFFLINE",
            .qos = 1,
            .retain = 1,
        },
    };

    if (strlen(MQTT_PASSWORD) > 0) {
        mqtt_cfg.credentials.username = MQTT_USERNAME;
        mqtt_cfg.credentials.authentication.password = MQTT_PASSWORD;
    }

    mqtt_client = esp_mqtt_client_init(&mqtt_cfg);
    esp_mqtt_client_register_event(mqtt_client, ESP_EVENT_ANY_ID, mqtt_event_handler, NULL);
    esp_mqtt_client_start(mqtt_client);
}

static void publish_rssi(void)
{
    static TickType_t last_sent = 0;
    if (!mqtt_connected || (!rssi_due && xTaskGetTickCount() - last_sent < pdMS_TO_TICKS(RSSI_INTERVAL_MS))) {
        return;
    }
    rssi_due = false;
    last_sent = xTaskGetTickCount();
    int rssi;
    if (esp_wifi_sta_get_rssi(&rssi) == ESP_OK) {
        char text[12];
        snprintf(text, sizeof(text), "%d", rssi);
        esp_mqtt_client_publish(mqtt_client, TOPIC_BRIDGE_RSSI, text, 0, 0, 0);
    }
}

static void pc_state_monitor_task(void *pvParameters)
{
    while (1) {
        for (int i = 0; i < PC_COUNT; i++) {
            int current_state = read_sense_pin(i);
            if (current_state == pcs[i].last_state) {
                pcs[i].change_count = 0;
            } else if (++pcs[i].change_count >= SENSE_STABLE_COUNT) {
                pcs[i].change_count = 0;
                pcs[i].last_state = current_state;
                const char *state_str = current_state ? "ON" : "OFF";
                ESP_LOGI(TAG, "[PC #%d] State Changed: %s", pcs[i].id, state_str);
                if (mqtt_connected) {
                    esp_mqtt_client_publish(mqtt_client, pcs[i].topic_status, state_str, 0, 1, 1);
                }
            }
        }
        publish_rssi();
        vTaskDelay(pdMS_TO_TICKS(SENSE_SAMPLE_MS));
    }
}

static void wifi_event_handler(void *arg, esp_event_base_t event_base, int32_t event_id, void *event_data)
{
    if (event_base == WIFI_EVENT && (event_id == WIFI_EVENT_STA_START || event_id == WIFI_EVENT_STA_DISCONNECTED)) {
        esp_wifi_connect();
    } else if (event_base == IP_EVENT && event_id == IP_EVENT_STA_GOT_IP) {
        ip_event_got_ip_t *event = (ip_event_got_ip_t *)event_data;
        ESP_LOGI(TAG, "Got IP: " IPSTR, IP2STR(&event->ip_info.ip));
        if (mqtt_client == NULL) {
            mqtt_app_start();
        }
    }
}

static void wifi_init_sta(void)
{
    esp_err_t ret = nvs_flash_init();
    if (ret == ESP_ERR_NVS_NO_FREE_PAGES || ret == ESP_ERR_NVS_NEW_VERSION_FOUND) {
        ESP_ERROR_CHECK(nvs_flash_erase());
        ret = nvs_flash_init();
    }
    ESP_ERROR_CHECK(ret);

    ESP_ERROR_CHECK(esp_netif_init());
    ESP_ERROR_CHECK(esp_event_loop_create_default());
    esp_netif_create_default_wifi_sta();

    wifi_init_config_t cfg = WIFI_INIT_CONFIG_DEFAULT();
    ESP_ERROR_CHECK(esp_wifi_init(&cfg));
    ESP_ERROR_CHECK(esp_event_handler_register(WIFI_EVENT, ESP_EVENT_ANY_ID, wifi_event_handler, NULL));
    ESP_ERROR_CHECK(esp_event_handler_register(IP_EVENT, IP_EVENT_STA_GOT_IP, wifi_event_handler, NULL));

    wifi_config_t wifi_config = {0};
    strcpy((char *)wifi_config.sta.ssid, WIFI_SSID);
    strcpy((char *)wifi_config.sta.password, WIFI_PASSWORD);

    ESP_ERROR_CHECK(esp_wifi_set_mode(WIFI_MODE_STA));
    ESP_ERROR_CHECK(esp_wifi_set_config(WIFI_IF_STA, &wifi_config));
    ESP_ERROR_CHECK(esp_wifi_start());
}

void app_main(void)
{
    for (int i = 0; i < PC_COUNT; i++) {
        gpio_reset_pin(pcs[i].ctrl_gpio);
        gpio_set_direction(pcs[i].ctrl_gpio, GPIO_MODE_OUTPUT);
        gpio_set_level(pcs[i].ctrl_gpio, 0);

        gpio_reset_pin(pcs[i].sense_gpio);
        gpio_set_direction(pcs[i].sense_gpio, GPIO_MODE_INPUT);
        gpio_set_pull_mode(pcs[i].sense_gpio, GPIO_PULLUP_ONLY);
    }

    // 풀업이 안정된 뒤 시작 상태를 읽는다.
    vTaskDelay(pdMS_TO_TICKS(50));
    for (int i = 0; i < PC_COUNT; i++) {
        pcs[i].last_state = read_sense_pin(i);
    }

    xTaskCreate(pc_state_monitor_task, "pc_state_mon", 3072, NULL, 5, NULL);
    wifi_init_sta();
}
