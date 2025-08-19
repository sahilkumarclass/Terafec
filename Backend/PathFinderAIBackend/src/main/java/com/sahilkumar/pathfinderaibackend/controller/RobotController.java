package com.sahilkumar.pathfinderaibackend.controller;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class RobotController {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @PostMapping("/move")
    public ResponseEntity<?> move(@RequestBody Map<String, Object> payload) {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "move", "target", payload));
        return ResponseEntity.ok(Map.of("status", "move command sent"));
    }

    @PostMapping("/move_rel")
    public ResponseEntity<?> moveRel(@RequestBody Map<String, Object> payload) {
        Object turnObj = payload.get("turn");
        Object distanceObj = payload.get("distance");
        if (turnObj == null || distanceObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "turn and distance are required"));
        }

        messagingTemplate.convertAndSend(
                "/topic/commands",
                Map.of(
                        "command", "move_relative",
                        "turn", turnObj,
                        "distance", distanceObj
                )
        );
        return ResponseEntity.ok(Map.of("status", "move relative command sent", "turn", turnObj, "distance", distanceObj));
    }

    @PostMapping("/stop")
    public ResponseEntity<?> stop() {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "stop"));
        return ResponseEntity.ok(Map.of("status", "stop command sent"));
    }

    @PostMapping("/capture")
    public ResponseEntity<?> capture() {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "capture_image"));
        return ResponseEntity.ok(Map.of("status", "capture command sent"));
    }

    @PostMapping("/goal")
    public ResponseEntity<?> setGoal(@RequestBody Map<String, Object> payload) {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "set_goal", "position", payload));
        return ResponseEntity.ok(Map.of("status", "goal set"));
    }

    @PostMapping("/obstacles/motion")
    public ResponseEntity<?> setObstacleMotion(@RequestBody Map<String, Object> payload) {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "set_obstacle_motion", "config", payload));
        return ResponseEntity.ok(Map.of("status", "obstacle motion updated"));
    }

    @PostMapping("/reset")
    public ResponseEntity<?> reset() {
        messagingTemplate.convertAndSend("/topic/commands", Map.of("command", "reset"));
        return ResponseEntity.ok(Map.of("status", "reset command sent"));
    }

    // Convenience: drive using simple directions (up/down/left/right)
    @PostMapping({"/drive", "/drive/{dir}"})
    public ResponseEntity<?> drive(@PathVariable(name = "dir", required = false) String dir,
                                   @RequestBody(required = false) Map<String, Object> body) {
        String direction = dir != null ? dir : (body != null ? String.valueOf(body.get("direction")) : null);
        if (direction == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "direction is required"));
        }
        direction = direction.toLowerCase();

        double turn;
        double distance;
        switch (direction) {
            case "up":
                turn = 0; distance = 1.0; break;
            case "down":
                turn = 0; distance = -1.0; break;
            case "left":
                turn = -15.0; distance = 1.0; break;
            case "right":
                turn = 15.0; distance = 1.0; break;
            default:
                return ResponseEntity.badRequest().body(Map.of("error", "unknown direction: " + direction));
        }

        messagingTemplate.convertAndSend(
                "/topic/commands",
                Map.of(
                        "command", "move_relative",
                        "turn", turn,
                        "distance", distance
                )
        );
        return ResponseEntity.ok(Map.of("status", "drive command sent", "direction", direction, "turn", turn, "distance", distance));
    }
}
