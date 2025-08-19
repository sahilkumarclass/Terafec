package com.sahilkumar.pathfinderaibackend.controller;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.HashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
public class RobotWebSocketController {

    private final SimpMessagingTemplate messagingTemplate;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final Logger logger = LoggerFactory.getLogger(RobotWebSocketController.class);

    public RobotWebSocketController(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    // Receive messages from client at /app/command
    @MessageMapping("/command")
    public void receiveCommand(String message) {
        // Always echo to updates for visibility
        messagingTemplate.convertAndSend("/topic/updates", message);

        try {
            Map<?, ?> payload = objectMapper.readValue(message, Map.class);
            Object typeValue = payload.get("type");
            if (typeValue != null && "capture_image_response".equals(String.valueOf(typeValue))) {
                Object imageData = payload.get("image");
                if (imageData instanceof String) {
                    // Forward to Flask AI microservice
                    Map<String, Object> requestBody = new HashMap<>();
                    requestBody.put("image", imageData);

                    @SuppressWarnings("unchecked")
                    Map<String, Object> aiResponse = restTemplate.postForObject(
                            "http://127.0.0.1:5001/process-image",
                            requestBody,
                            Map.class
                    );

                    Map<String, Object> outbound = new HashMap<>();
                    outbound.put("type", "ai_result");
                    outbound.put("result", aiResponse);
                    // optional: include pose/metadata back
                    outbound.put("meta", payload);

                    messagingTemplate.convertAndSend("/topic/ai", outbound);
                }
            }
        } catch (Exception ex) {
            logger.warn("Failed to process message for AI forwarding: {}", ex.getMessage());
        }
    }

    // You can add methods to send updates about collisions, goals, etc.
    public void sendCollisionUpdate(String collisionMessage) {
        messagingTemplate.convertAndSend("/topic/collisions", collisionMessage);
    }
}