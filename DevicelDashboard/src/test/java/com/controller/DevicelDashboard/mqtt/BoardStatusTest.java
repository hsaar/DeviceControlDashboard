package com.controller.DevicelDashboard.mqtt;

import com.controller.DevicelDashboard.entity.PcEntity;
import com.controller.DevicelDashboard.repository.ChannelRepository;
import com.controller.DevicelDashboard.repository.PcLogRepository;
import com.controller.DevicelDashboard.repository.PcRepository;
import com.controller.DevicelDashboard.service.ConnectionHistory;
import com.controller.DevicelDashboard.service.DatabaseHealth;
import com.controller.DevicelDashboard.service.PcService;
import com.controller.DevicelDashboard.service.PowerOnQueue;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// DB와 브로커 없이 실행되는 테스트
class BoardStatusTest {

    private final PcRepository pcs = mock(PcRepository.class);
    private final PcLogRepository logs = mock(PcLogRepository.class);
    private final MqttClient client = mock(MqttClient.class);
    private final BoardRegistry boards = new BoardRegistry(client);
    private final PcService service = new PcService(pcs, logs, mock(ChannelRepository.class), client, boards,
            new PowerOnQueue(60_000));
    private final ConnectionHistory history = mock(ConnectionHistory.class);
    private final MqttMessageHandler handler = new MqttMessageHandler(service, boards, history);
    private final PcEntity pc = new PcEntity(1L, 1, 1, "PC 1", "ON", LocalDateTime.now(), true, false, false);

    @BeforeEach
    void setUp() {
        when(client.isConnected()).thenReturn(true);
        when(pcs.findAll()).thenReturn(List.of(pc));
        when(pcs.findByGroupNoAndPcNo(1, 1)).thenReturn(Optional.of(pc));
    }

    private void receive(String topic, String payload) {
        handler.messageArrived(topic, new MqttMessage(payload.getBytes()));
    }

    private String shownStatus() {
        return service.getAllPcs().get(0).status();
    }

    @Test
    void showsSavedStatusOnlyWhileBoardIsOnline() {
        assertEquals("UNKNOWN", shownStatus());
        receive("pc/group1/bridge/status", "ONLINE");
        assertEquals("ON", shownStatus());
        receive("pc/group2/bridge/status", "OFFLINE");
        assertEquals("ON", shownStatus());
        receive("pc/group1/bridge/status", "OFFLINE");
        assertEquals("OFFLINE", shownStatus());
        when(client.isConnected()).thenReturn(false);
        assertEquals("UNKNOWN", shownStatus());
    }

    @Test
    void sendsAndLogsCommandOnlyWhenBoardIsOnline() throws Exception {
        receive("pc/group1/bridge/status", "OFFLINE");
        assertThrows(ResponseStatusException.class, () -> service.sendCommand(1, 1, "OFF", "tester"));
        verify(client, never()).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
        verifyNoInteractions(logs);

        receive("pc/group1/bridge/status", "ONLINE");
        service.sendCommand(1, 1, "OFF", "tester");
        verify(client).publish(eq("pc/group1/pc1/cmd"), aryEq("OFF"), eq(1), eq(false));
        verify(logs).save(any());
    }

    @Test
    void bulkCommandSkipsProtectedAndUnsuitablePcs() throws Exception {
        PcEntity protectedPc = new PcEntity(2L, 1, 2, "PC 2", "ON", null, true, true, false);
        PcEntity off = new PcEntity(3L, 1, 3, "PC 3", "OFF", null, true, false, false);
        PcEntity unknown = new PcEntity(4L, 1, 4, "PC 4", "UNKNOWN", null, true, false, false);
        PcEntity otherBoard = new PcEntity(5L, 2, 1, "PC 5", "ON", null, true, false, false);
        PcEntity hidden = new PcEntity(6L, 1, 5, "PC 6", "ON", null, false, false, false);
        List<Long> ids = List.of(1L, 2L, 3L, 4L, 5L, 6L);
        when(pcs.findAllById(ids)).thenReturn(List.of(pc, protectedPc, off, unknown, otherBoard, hidden));
        receive("pc/group1/bridge/status", "ONLINE");
        receive("pc/group2/bridge/status", "OFFLINE");

        for (String cmd : List.of("OFF", "FORCE_OFF")) {
            assertEquals(List.of(1L), service.sendBulkCommand(ids, cmd, "tester").sent());
            verify(client).publish(eq("pc/group1/pc1/cmd"), aryEq(cmd), eq(1), eq(false));
        }
        protectedPc.setStatus("OFF");
        assertEquals(List.of(2L, 3L), service.sendBulkCommand(ids, "ON", "tester").sent());
        verify(logs, times(2)).save(any()); // ON은 아직 순서를 기다린다.
    }

    @Test
    void turnsOnOneByOneAndOffCancelsWaitingPcs() throws Exception {
        PcEntity a = new PcEntity(2L, 1, 2, "PC 2", "OFF", null, true, false, false);
        PcEntity b = new PcEntity(3L, 1, 3, "PC 3", "OFF", null, true, false, false);
        when(pcs.findAllById(any())).thenReturn(List.of(a, b));
        when(pcs.findById(2L)).thenReturn(Optional.of(a));
        when(pcs.findById(3L)).thenReturn(Optional.of(b));
        receive("pc/group1/bridge/status", "ONLINE");

        service.sendBulkCommand(List.of(2L, 3L), "ON", "tester");
        verify(client, never()).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
        service.sendNextPowerOn();
        service.sendNextPowerOn(); // 간격이 지나지 않아 보내지 않는다.
        verify(client).publish(eq("pc/group1/pc2/cmd"), aryEq("ON"), eq(1), eq(false));
        verify(client, times(1)).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());

        when(pcs.findAllById(any())).thenReturn(List.of(b));
        assertEquals(List.of(3L), service.sendBulkCommand(List.of(3L), "OFF", "tester").sent());
        assertEquals(List.of(), service.cancelPowerOn());
        verify(client, times(1)).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
    }

    @Test
    void waitingPcIsCheckedAgainBeforeSending() throws Exception {
        PowerOnQueue queue = new PowerOnQueue(0);
        PcService fast = new PcService(pcs, logs, mock(ChannelRepository.class), client, boards, queue);
        PcEntity a = new PcEntity(2L, 1, 2, "PC 2", "OFF", null, true, false, false);
        when(pcs.findAllById(any())).thenReturn(List.of(a));
        when(pcs.findById(2L)).thenReturn(Optional.of(a));
        receive("pc/group1/bridge/status", "ONLINE");
        for (Runnable change : List.<Runnable>of(() -> a.setStatus("ON"), () -> a.setEnabled(false),
                () -> receive("pc/group1/bridge/status", "OFFLINE"))) {
            fast.sendBulkCommand(List.of(2L), "ON", "tester");
            change.run();
            fast.sendNextPowerOn();
            assertTrue(queue.ids().isEmpty());
            a.setStatus("OFF");
            a.setEnabled(true);
        }
        verify(client, never()).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
    }

    @Test
    void bulkCommandStopsAfterSendFailure() throws Exception {
        PcEntity second = new PcEntity(2L, 1, 2, "PC 2", "ON", null, true, false, false);
        when(pcs.findAllById(List.of(1L, 2L))).thenReturn(List.of(pc, second));
        receive("pc/group1/bridge/status", "ONLINE");
        doThrow(new MqttException(0)).when(client).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
        assertEquals(2, service.sendBulkCommand(List.of(1L, 2L), "OFF", "tester").skipped().size());
        verify(client, times(1)).publish(anyString(), any(byte[].class), anyInt(), anyBoolean());
        verifyNoInteractions(logs);
    }

    @Test
    void logsStatusOnlyWhenChangedAndIgnoresBadMessages() {
        receive("pc/group1/pc1/status", "ON");
        receive("pc/group1/pc1/status", "이상한 값");
        receive("pc/group99999999999/pc1/status", "ON");
        verifyNoInteractions(logs);
        receive("pc/group1/pc1/status", "OFF");
        verify(logs).save(any());
        assertEquals("OFF", pc.getStatus());
    }

    @Test
    void receivesStatusAgainAfterDatabaseRecovers() throws Exception {
        DatabaseHealth database = mock(DatabaseHealth.class);
        MqttConnector connector = new MqttConnector(client, new MqttConnectOptions(), handler, boards, database, history);
        when(pcs.findByGroupNoAndPcNo(1, 1)).thenThrow(new IllegalStateException("DB down"));
        receive("pc/group1/pc1/status", "OFF");

        connector.connectIfNeeded();
        verify(client, never()).subscribe(any(String[].class), any(int[].class));

        when(database.isUp()).thenReturn(true);
        connector.connectIfNeeded();
        connector.connectIfNeeded();
        verify(client, times(1)).subscribe(any(String[].class), any(int[].class));
    }

    @Test
    void recordsBoardChangesAndLastMessage() {
        MqttMessage retained = new MqttMessage("ONLINE".getBytes());
        retained.setRetained(true);
        handler.messageArrived("pc/group1/bridge/status", retained);
        verify(history).recordBoard(1, true, true);
        assertNull(boards.getLastMessageAt(1)); // 남아 있던 값은 방금 받은 소식이 아니다.

        receive("pc/group1/bridge/status", "OFFLINE");
        verify(history).recordBoard(1, false, false);
        assertNull(boards.getLastMessageAt(1));
        receive("pc/group1/pc1/status", "ON");
        assertNotNull(boards.getLastMessageAt(1));
    }

    @Test
    void keepsSignalOnlyWhileBoardIsOnline() {
        receive("pc/group1/bridge/status", "ONLINE");
        assertNull(boards.getRssi(1));
        receive("pc/group1/bridge/rssi", "-61");
        receive("pc/group1/bridge/rssi", "abc");
        assertEquals(-61, boards.getRssi(1));
        assertNotNull(boards.getLastMessageAt(1));
        receive("pc/group1/bridge/status", "OFFLINE");
        receive("pc/group1/bridge/status", "ONLINE");
        assertNull(boards.getRssi(1));
    }

    @Test
    void recordsBrokerDropEvenIfItReconnectsQuickly() throws Exception {
        MqttConnector connector = new MqttConnector(client, new MqttConnectOptions(), handler, boards, mock(DatabaseHealth.class), history);
        when(client.isConnected()).thenReturn(false);
        connector.connectIfNeeded();
        verify(history).recordBroker(true, true);
        verify(history, never()).recordBroker(eq(false), anyBoolean());

        connector.connectIfNeeded();
        verify(history).recordBroker(false, false);
        verify(history).recordBroker(true, false);

        doThrow(new MqttException(0)).when(client).connect(any());
        connector.connectIfNeeded();
        verify(history, times(3)).recordBroker(eq(false), eq(false));
    }

    private static byte[] aryEq(String value) {
        return org.mockito.AdditionalMatchers.aryEq(value.getBytes());
    }
}
