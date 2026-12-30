package com.controller.DevicelDashboard.controller;

import org.eclipse.paho.client.mqttv3.MqttException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

// 모든 API의 오류를 상태 코드와 한 줄 안내로 바꾼다. 화면은 이 문장을 그대로 보여 준다.
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<String> handleStatus(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(e.getReason());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleInvalid(MethodArgumentNotValidException e) {
        return ResponseEntity.badRequest().body(e.getBindingResult().getAllErrors().get(0).getDefaultMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<String> handleUnreadable(Exception e) {
        return ResponseEntity.badRequest().body("요청 형식이 올바르지 않습니다.");
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    public ResponseEntity<String> handleDatabase(Exception e) {
        System.out.println("[DB] 연결 실패: " + e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("DB에 연결할 수 없습니다.");
    }

    @ExceptionHandler(MqttException.class)
    public ResponseEntity<String> handleMqtt(MqttException e) {
        System.out.println("[MQTT] 발행 실패: " + e);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("MQTT 브로커로 명령을 보내지 못했습니다.");
    }
}
