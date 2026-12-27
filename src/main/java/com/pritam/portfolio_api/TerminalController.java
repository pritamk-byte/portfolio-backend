package com.pritam.portfolio_api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/terminal")
@CrossOrigin(origins = "https://portfolio-frontend-vert-alpha.vercel.app")
public class TerminalController {

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
        "(?i)(password|passwd|secret|token|api[_-]?key|authorization|bearer|jdbc:|mongodb\\+srv://|postgres://)"
    );

    private final TerminalLogRepository logRepository;

    public TerminalController(TerminalLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> getTerminalHistory() {
        List<Map<String, Object>> safeLogs = logRepository.findTop20ByOrderByTimestampDesc().stream()
            .filter(log -> log.getCommand() != null && !SENSITIVE_PATTERN.matcher(log.getCommand()).find())
            .map(log -> Map.<String, Object>of(
                "id", log.getId(),
                "command", sanitizeForDisplay(log.getCommand(), 80),
                "response", sanitizeForDisplay(log.getResponse(), 240),
                "timestamp", log.getTimestamp()
            ))
            .toList();
        return ResponseEntity.ok(safeLogs);
    }

    @PostMapping("/execute")
    public ResponseEntity<String> executeCommand(@RequestBody(required = false) Map<String, String> payload) {
        if (payload == null) {
            return ResponseEntity.badRequest().body("Invalid payload.");
        }
        String rawCommand = payload.getOrDefault("command", "").trim();
        if (rawCommand.length() > 120) {
            return ResponseEntity.badRequest().body("Command exceeds maximum length.");
        }

        String command = rawCommand.toLowerCase();
        if (SENSITIVE_PATTERN.matcher(command).find()) {
            return ResponseEntity.badRequest().body("Command rejected: potential credential input is not permitted.");
        }

        String response = switch (command) {
            case "help" -> "Available commands: status, whoami, skills --core, clear";
            case "status" -> "System Online. 3D Engine Active. Database connection established.";
            case "whoami" -> "Pritam - Software Engineer bridging complex computational logic with raw visual aesthetics.";
            case "skills --core" -> "Java, Spring Boot, SQL Database Management, Data Manipulation (Pandas/DSA). HackerRank 5-Star Rating.";
            case "" -> "";
            default -> "Command not found. Type 'help' for available commands.";
        };

        if (!command.isEmpty()) {
            TerminalLog log = new TerminalLog(command, response);
            logRepository.save(log);
        }

        return ResponseEntity.ok(response);
    }

    private static String sanitizeForDisplay(String value, int maxLen) {
        if (value == null) return "";
        String cleaned = value.replaceAll("[\\r\\n]+", " ").trim();
        if (SENSITIVE_PATTERN.matcher(cleaned).find()) {
            return "[REDACTED]";
        }
        return cleaned.length() > maxLen ? cleaned.substring(0, maxLen) : cleaned;
    }
}