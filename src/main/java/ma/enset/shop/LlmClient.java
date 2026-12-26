package ma.enset.shop;

import java.util.List;
import java.util.Map;

/** Acces au modele de langage. Les tests le remplacent par un faux modele deterministe. */
public interface LlmClient {

    record ToolCall(String id, String name, Map<String, Object> arguments) {}

    record Reply(String content, List<ToolCall> toolCalls) {}

    Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools);
}
