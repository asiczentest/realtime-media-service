package com.realtime.media.webRtc;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebRTCSignalingHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(WebRTCSignalingHandler.class);
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, String> userMap = new ConcurrentHashMap<>();
    private final Map<WebSocketSession, String> sessionToUuid = new ConcurrentHashMap<>();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("✅ New WebSocket connection: {}", session.getId());
        session.sendMessage(new TextMessage("{\"type\":\"request-username\"}"));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        log.info("📩 Incoming message: {}", message.getPayload());

        Map<String, Object> data = objectMapper.readValue(message.getPayload(), Map.class);
        String type = (String) data.get("type");

        switch (type) {

            case "set-username":
                String username = (String) data.get("username");

                if (username == null || username.trim().isEmpty()) {
                    log.warn("⚠ Message without type received");
                    return;
                }

                String uuid = UUID.randomUUID().toString();

                sessions.put(uuid, session);
                userMap.put(uuid, username);
                sessionToUuid.put(session, uuid);

                log.info("\uD83D\uDC64 User registered: {} ({})", username, uuid);

                sendUserList();
                break;

            case "offer","answer","candidate":

                String target = (String) data.get("target");
                String from = sessionToUuid.get(session);

                log.info("\uD83D\uDCE1 Forwarding {} from {} → {}", type, from, target);

                WebSocketSession targetSession = sessions.get(target);

                if (targetSession != null && targetSession.isOpen()) {

                    data.put("from", from);

                    String msg = objectMapper.writeValueAsString(data);
                    targetSession.sendMessage(new TextMessage(msg));

                } else {
                    log.info("⚠ Target session not found!");
                }
                break;
            case "chat":
                String chatTarget = (String) data.get("target");
                String chatFrom = sessionToUuid.get(session);

                data.put("from", chatFrom);

                WebSocketSession chatTargetSession = sessions.get(chatTarget);
                if (chatTargetSession != null && chatTargetSession.isOpen()) {
                    String chatMsg = objectMapper.writeValueAsString(data);
                    chatTargetSession.sendMessage(new TextMessage(chatMsg));
                    log.info("💬 Chat forwarded from {} → {}", chatFrom, chatTarget);
                } else {
                    log.warn("⚠ Chat target not found: {}", chatTarget);
                }
                break;

            case "end-call":
                String endTarget = (String) data.get("target");
                String endFrom = sessionToUuid.get(session);

                data.put("from", endFrom);

                WebSocketSession endTargetSession = sessions.get(endTarget);
                if (endTargetSession != null && endTargetSession.isOpen()) {
                    String endMsg = objectMapper.writeValueAsString(data);
                    endTargetSession.sendMessage(new TextMessage(endMsg));
                    log.info("📵 End-call forwarded from {} → {}", endFrom, endTarget);
                }
                break;

            case "typing", "read-receipt", "file":
                String fwdTarget = (String) data.get("target");
                String fwdFrom = sessionToUuid.get(session);
                data.put("from", fwdFrom);

                if (type.equals("typing")) {
                    data.put("fromName", userMap.get(fwdFrom));
                }

                WebSocketSession fwdSession = sessions.get(fwdTarget);
                if (fwdSession != null && fwdSession.isOpen()) {
                    fwdSession.sendMessage(new TextMessage(objectMapper.writeValueAsString(data)));
                    log.info("📨 {} forwarded from {} → {}", type, fwdFrom, fwdTarget);
                }
                break;

            default: log.warn("⚠ Unknown message type: {}", type);
        }
    }

    private void sendUserList() {
        List<Map<String, String>> users = new ArrayList<>();

        for (Map.Entry<String, String> entry : userMap.entrySet()) {
            Map<String, String> u = new HashMap<>();
            u.put("uuid", entry.getKey());
            u.put("username", entry.getValue());
            users.add(u);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("type", "user-list");
        response.put("users", users);

        try {
            String msg = objectMapper.writeValueAsString(response);

            for (WebSocketSession session : sessions.values()) {
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(msg));
                }
            }

            log.info("\uD83D\uDCE2 User list sent: {}", users.size());

        } catch (IOException e) {
            log.error(e.getLocalizedMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String uuid = sessionToUuid.get(session);

        if (uuid != null) {
            log.info("❌ Disconnected: {}", uuid);

            sessions.remove(uuid);
            userMap.remove(uuid);
            sessionToUuid.remove(session);

            sendUserList();
        }
    }
}

