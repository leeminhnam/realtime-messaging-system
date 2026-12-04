package util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Locale;

/*
    Chuẩn hóa từ khóa và so khớp nội dung tin nhắn không phân biệt hoa thường (hỗ trợ tiếng Việt).
    Với tin nhắn media dạng JSON, chỉ tìm trên fileName và caption để không khớp nhầm tên trường JSON.
*/
public final class MessageSearchUtil {
    private MessageSearchUtil() {
    }

    public static String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return "";
        }
        return keyword.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean matches(String content, String normalizedKeyword) {
        if (content == null || normalizedKeyword == null || normalizedKeyword.isEmpty()) {
            return false;
        }
        String searchable = extractSearchableText(content);
        return !searchable.isEmpty() && searchable.toLowerCase(Locale.ROOT).contains(normalizedKeyword);
    }

    public static String extractSearchableText(String content) {
        if (content == null || content.isEmpty()) {
            return "";
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("{")) {
            try {
                JsonElement elem = JsonParser.parseString(trimmed);
                if (elem.isJsonObject()) {
                    JsonObject obj = elem.getAsJsonObject();
                    if (obj.has("isMedia")
                            && obj.get("isMedia").isJsonPrimitive()
                            && obj.get("isMedia").getAsJsonPrimitive().isBoolean()
                            && obj.get("isMedia").getAsBoolean()) {
                        StringBuilder sb = new StringBuilder();
                        appendStringField(sb, obj, "fileName");
                        appendStringField(sb, obj, "caption");
                        return sb.toString().trim();
                    }
                }
            } catch (RuntimeException ignored) {
                // Không phải JSON media hợp lệ thì coi như tin nhắn chữ bình thường
            }
        }
        return content;
    }

    private static void appendStringField(StringBuilder sb, JsonObject obj, String field) {
        if (obj.has(field) && obj.get(field).isJsonPrimitive() && obj.get(field).getAsJsonPrimitive().isString()) {
            String value = obj.get(field).getAsString().trim();
            if (!value.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(value);
            }
        }
    }
}
