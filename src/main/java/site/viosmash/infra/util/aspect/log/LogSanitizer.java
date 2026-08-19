package site.viosmash.infra.util.aspect.log;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class LogSanitizer {

    private final ObjectMapper objectMapper;

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
            "password|secret|token|privateKey|credential|private_key|auth_token|client_secret",
            Pattern.CASE_INSENSITIVE
    );

    public String sanitizeAndSerialize(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.valueToTree(obj);
            sanitizeNode(node);
            return objectMapper.writeValueAsString(node);
        } catch (Exception e) {
            return null;
        }
    }

    private void sanitizeNode(JsonNode node) {
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                String key = field.getKey();
                JsonNode value = field.getValue();
                
                if (SENSITIVE_PATTERN.matcher(key).find()) {
                    objectNode.put(key, "[MASKED]");
                } else {
                    sanitizeNode(value);
                }
            }
        } else if (node.isArray()) {
            for (JsonNode element : node) {
                sanitizeNode(element);
            }
        }
    }
}
