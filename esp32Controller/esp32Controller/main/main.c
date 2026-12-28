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
#include "secrets.h"   // WIFI_SSID, WIFI_PASSWORD (secrets.h.example 참고)

// 1. 본인 Windows PC IP로 수정하세요 (Wi-Fi 정보는 secrets.h)
#define BROKER_URI          "mqtt://192.168.0.18:1883"

#define TOPIC_BRIDGE_STATUS "pc/group1/bridge/status"
#define PC_COUNT            2

typedef struct {
    int id;
    gpio_num_t ctrl_gpio;
    gpio_num_t sense_gpio;
    const char *topic_cmd;
    const char *topic_status;
    int last_state;
    volatile bool is_pulsing;
} pc_channel_t;

typedef struct {
    int pc_idx;
    int duration_ms;
} pulse_args_t;

static pc_channel_t pcs[PC_COUNT] = {
    { 1, GPIO_NUM_26, GPIO_NUM_27, "pc/group1/pc1/cmd", "pc/group1/pc1/status", -1, false },
    { 2, GPIO_NUM_33, GPIO_NUM_25, "pc/group1/pc2/cmd", "pc/group1/pc2/status", -1, false },
};

static const char *TAG = "MQTT_MULTI_PC";
static esp_mqtt_client_handle_t mqtt_client = NULL;
static bool mqtt_connected = false;

static int get_pc_power_state(int idx)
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
    pcs[idx].is_pulsing = false;
    free(args);
    vTaskDelete(NULL);
}

static void trigger_power_pulse(int idx, int duration_ms)
{
    if (pcs[idx].is_pulsing) {
        ESP_LOGW(TAG, "[PC #%d] Pulse already running. Ignored.", pcs[idx].id);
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
            int state = get_pc_power_state(i);
            pcs[i].last_state = state;
            esp_mqtt_client_publish(mqtt_client, pcs[i].topic_status, state ? "ON" : "OFF", 0, 1, 1);
            esp_mqtt_client_subscribe(mqtt_client, pcs[i].topic_cmd, 1);
            ESP_LOGI(TAG, "Subscribed to %s", pcs[i].topic_cmd);
        }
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
                int current_on = get_pc_power_state(i);
                if (event->data_len == 9 && strncmp(event->data, "FORCE_OFF", 9) == 0) {
                    if (current_on) trigger_power_pulse(i, 5000);
                    else ESP_LOGW(TAG, "[PC #%d] Interlock: Already OFF", pcs[i].id);
                } else if (event->data_len == 2 && strncmp(event->data, "ON", 2) == 0) {
                    if (!current_on) trigger_power_pulse(i, 500);
                    else ESP_LOGW(TAG, "[PC #%d] Interlock: Already ON", pcs[i].id);
                } else if (event->data_len == 3 && strncmp(event->data, "OFF", 3) == 0) {
                    if (current_on) trigger_power_pulse(i, 500);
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
        .credentials.client_id = "esp32_group_1",
        .session.last_will = {
            .topic = TOPIC_BRIDGE_STATUS,
            .msg = "OFFLINE",
            .qos = 1,
            .retain = 1,
        },
    };

    mqtt_client = esp_mqtt_client_init(&mqtt_cfg);
    esp_mqtt_client_register_event(mqtt_client, ESP_EVENT_ANY_ID, mqtt_event_handler, NULL);
    esp_mqtt_client_start(mqtt_client);
}

static void pc_state_monitor_task(void *pvParameters)
{
    while (1) {
        for (int i = 0; i < PC_COUNT; i++) {
            int current_state = get_pc_power_state(i);
            if (current_state != pcs[i].last_state) {
                const char *state_str = current_state ? "ON" : "OFF";
                ESP_LOGI(TAG, "[PC #%d] State Changed: %s", pcs[i].id, state_str);
                if (mqtt_connected) {
                    esp_mqtt_client_publish(mqtt_client, pcs[i].topic_status, state_str, 0, 1, 1);
                }
                pcs[i].last_state = current_state;
            }
        }
        vTaskDelay(pdMS_TO_TICKS(200));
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

    xTaskCreate(pc_state_monitor_task, "pc_state_mon", 2048, NULL, 5, NULL);
    wifi_init_sta();
}
