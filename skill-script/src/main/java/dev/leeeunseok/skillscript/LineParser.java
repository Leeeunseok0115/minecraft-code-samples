package dev.leeeunseok.skillscript;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 스킬 한 줄을 나눈다: {@code 효과{옵션=값; ...} @대상{...} ?조건{...} ?!조건}
 *
 * <p>여기서는 모양만 본다. 그런 효과나 옵션이 있는지는 효과를 만드는 쪽에서 확인한다.
 * 값에 {@code ;} 나 짝이 안 맞는 {@code }} 가 들어가면 따옴표로 감싼다.</p>
 */
public final class LineParser {

    public record Component(String name, Map<String, String> options, boolean negated) {

        public Component {
            options = Map.copyOf(options);
        }
    }

    public record ParsedLine(Component mechanic, Component targeter, List<Component> conditions) {

        public ParsedLine {
            conditions = List.copyOf(conditions);
        }
    }

    private final String s;
    private int pos;

    private LineParser(String s) {
        this.s = s;
    }

    public static ParsedLine parse(String line) throws SkillParseException {
        if (line == null || line.isBlank()) {
            throw new SkillParseException("줄이 비어 있습니다");
        }
        LineParser p = new LineParser(line.trim());
        Component mechanic = p.component(false);
        Component targeter = null;
        List<Component> conditions = new ArrayList<>();
        while (true) {
            p.skipSpace();
            if (p.pos >= p.s.length()) {
                break;
            }
            char c = p.s.charAt(p.pos);
            if (c == '@') {
                if (targeter != null) {
                    throw p.error("@대상은 한 줄에 하나만 쓸 수 있습니다");
                }
                p.pos++;
                targeter = p.component(false);
            } else if (c == '?') {
                p.pos++;
                boolean negated = p.pos < p.s.length() && p.s.charAt(p.pos) == '!';
                if (negated) {
                    p.pos++;
                }
                conditions.add(p.component(negated));
            } else {
                throw p.error("@대상이나 ?조건이 와야 하는데 '" + c + "' 가 있습니다");
            }
        }
        return new ParsedLine(mechanic, targeter, conditions);
    }

    private SkillParseException error(String message) {
        return new SkillParseException(message + " (" + (pos + 1) + "번째 글자)");
    }

    private void skipSpace() {
        while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
            pos++;
        }
    }

    private Component component(boolean negated) throws SkillParseException {
        int start = pos;
        while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_')) {
            pos++;
        }
        if (start == pos || !Character.isLetter(s.charAt(start))) {
            throw error("이름이 필요합니다");
        }
        String name = s.substring(start, pos).toLowerCase(Locale.ROOT);
        Map<String, String> options = new LinkedHashMap<>();
        if (pos < s.length() && s.charAt(pos) == '{') {
            pos++;
            options(name, options);
        }
        if (pos < s.length() && !Character.isWhitespace(s.charAt(pos))) {
            throw error(name + " 뒤에 올 수 없는 글자 '" + s.charAt(pos) + "'");
        }
        return new Component(name, options, negated);
    }

    private void options(String owner, Map<String, String> out) throws SkillParseException {
        while (true) {
            skipSpace();
            if (pos >= s.length()) {
                throw error(owner + " 의 '}' 가 없습니다");
            }
            char c = s.charAt(pos);
            if (c == '}') {
                pos++;
                return;
            }
            if (c == ';') {
                pos++;
                continue;
            }
            int keyStart = pos;
            while (pos < s.length() && (Character.isLetterOrDigit(s.charAt(pos)) || s.charAt(pos) == '_' || s.charAt(pos) == '-')) {
                pos++;
            }
            String key = s.substring(keyStart, pos).toLowerCase(Locale.ROOT);
            if (key.isEmpty()) {
                throw error(owner + " 에 옵션 이름이 필요합니다");
            }
            skipSpace();
            if (pos >= s.length() || s.charAt(pos) != '=') {
                throw error(key + " 다음에 '=' 가 필요합니다");
            }
            pos++;
            skipSpace();
            String value = value(owner);
            if (out.put(key, value) != null) {
                throw error(key + " 옵션이 두 번 있습니다");
            }
            skipSpace();
            if (pos < s.length() && s.charAt(pos) == ';') {
                pos++;
            } else if (pos < s.length() && s.charAt(pos) != '}') {
                throw error(key + "=" + value + " 다음에 ';' 나 '}' 가 필요합니다");
            }
        }
    }

    private String value(String owner) throws SkillParseException {
        if (pos < s.length() && (s.charAt(pos) == '"' || s.charAt(pos) == '\'')) {
            char quote = s.charAt(pos++);
            StringBuilder b = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '\\' && pos < s.length()) {
                    b.append(s.charAt(pos++));
                } else if (c == quote) {
                    return b.toString();
                } else {
                    b.append(c);
                }
            }
            throw error("닫는 " + quote + " 가 없습니다");
        }
        int start = pos;
        int depth = 0;
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                if (depth == 0) {
                    break;
                }
                depth--;
            } else if (c == ';' && depth == 0) {
                break;
            }
            pos++;
        }
        String value = s.substring(start, pos).trim();
        if (value.isEmpty()) {
            throw error(owner + " 옵션의 값이 비어 있습니다");
        }
        return value;
    }
}
