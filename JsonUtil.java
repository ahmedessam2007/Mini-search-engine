import java.util.*;

public class JsonUtil {

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    public static String quote(String s) {
        return s == null ? "null" : "\"" + escape(s) + "\"";
    }

    public static String stringListToJson(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(quote(items.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String documentToJson(Document doc) {
        if (doc == null) return "null";
        return "{"
                + "\"id\":" + doc.getId() + ","
                + "\"title\":" + quote(doc.getTitle()) + ","
                + "\"content\":" + quote(doc.getContent())
                + "}";
    }

    /**
     * Minimal zero-dependency parser for flat JSON objects with string values,
     * e.g. {"title":"My Doc","content":"Line 1\nLine 2"}.
     */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> map = new LinkedHashMap<>();
        if (json == null) return map;
        String trimmed = json.trim();
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return map;
        }

        int i = 1;
        int len = trimmed.length() - 1;
        while (i < len) {
            i = skipWhitespaceAndCommas(trimmed, i, len);
            if (i >= len) break;

            if (trimmed.charAt(i) != '"') break;
            int[] keyEnd = new int[1];
            String key = readJsonString(trimmed, i, keyEnd);
            i = skipWhitespace(trimmed, keyEnd[0], len);

            if (i >= len || trimmed.charAt(i) != ':') break;
            i = skipWhitespace(trimmed, i + 1, len);
            if (i >= len) break;

            String value;
            if (trimmed.charAt(i) == '"') {
                int[] valEnd = new int[1];
                value = readJsonString(trimmed, i, valEnd);
                i = valEnd[0];
            } else {
                int start = i;
                while (i < len && trimmed.charAt(i) != ',' && trimmed.charAt(i) != '}') {
                    i++;
                }
                value = trimmed.substring(start, i).trim();
            }
            map.put(key, value);
        }
        return map;
    }

    private static int skipWhitespace(String s, int i, int len) {
        while (i < len && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int skipWhitespaceAndCommas(String s, int i, int len) {
        while (i < len && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == ',')) {
            i++;
        }
        return i;
    }

    private static String readJsonString(String s, int startQuote, int[] outNextIndex) {
        StringBuilder sb = new StringBuilder();
        int i = startQuote + 1;
        int len = s.length();
        while (i < len) {
            char c = s.charAt(i++);
            if (c == '"') {
                outNextIndex[0] = i;
                return sb.toString();
            }
            if (c == '\\' && i < len) {
                char esc = s.charAt(i++);
                switch (esc) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 <= len) {
                            String hex = s.substring(i, i + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            i += 4;
                        }
                        break;
                    default: sb.append(esc);
                }
            } else {
                sb.append(c);
            }
        }
        outNextIndex[0] = i;
        return sb.toString();
    }
}
