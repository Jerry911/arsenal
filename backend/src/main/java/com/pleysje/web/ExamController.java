package com.pleysje.web;

import com.pleysje.config.ArsenalProperties;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Practice exam for the theory test of the sport shooter licence. Public: no account needed.
 * Question banks are JSON files in the jar (exam/*.json) or in &lt;data dir&gt;/exam/*.json.
 */
@RestController
public class ExamController {

    private static final Logger log = LoggerFactory.getLogger(ExamController.class);

    private final Map<String, JsonNode> banks = new LinkedHashMap<>();

    public ExamController(JsonMapper json, ArsenalProperties props) {
        try {
            for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath*:exam/*.json")) {
                try (InputStream in = r.getInputStream()) {
                    add(json.readTree(in));
                }
            }
            Path dir = Path.of(props.dataDir(), "exam");
            if (Files.isDirectory(dir)) {
                try (var files = Files.list(dir)) {
                    for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                        add(json.readTree(Files.readString(p)));
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Could not load exam question banks: {}", e.getMessage());
        }
    }

    private void add(JsonNode bank) {
        if (bank.hasNonNull("id") && bank.path("questions").isArray()) {
            banks.put(bank.get("id").asString(), bank);
        }
    }

    public record BankInfo(String id, String title, String federation, String language, int year, int questionCount,
                           JsonNode exam, String source) {
    }

    @GetMapping("/api/public/exam/banks")
    public List<BankInfo> list() {
        List<BankInfo> out = new ArrayList<>();
        banks.values().forEach(b -> out.add(new BankInfo(b.get("id").asString(), b.path("title").asString(""),
                b.path("federation").asString(""), b.path("language").asString("nl"), b.path("year").asInt(0),
                b.get("questions").size(), b.path("exam"), b.path("source").asString(""))));
        return out;
    }

    @GetMapping("/api/public/exam/banks/{id}")
    public JsonNode bank(@PathVariable String id) {
        JsonNode b = banks.get(id);
        if (b == null) {
            throw ApiException.notFound();
        }
        return b;
    }
}
