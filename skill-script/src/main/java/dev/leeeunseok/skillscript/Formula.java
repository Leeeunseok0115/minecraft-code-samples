package dev.leeeunseok.skillscript;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 스킬 수치에 쓰는 계산식. 스킬을 읽을 때 한 번만 해석하고, 시전할 때는 만들어 둔 트리만 계산한다.
 *
 * <p>숫자, {@code + - * / ^ ( )}, 함수 {@code min max random abs floor ceil round sqrt},
 * 변수 {@code {stat.<이름>} {level} {skill.level} {caster.health} {caster.max_health} {caster.mana}
 * {target.health} {target.max_health}} 를 쓸 수 있다.</p>
 */
public final class Formula {

    public interface Vars {
        Vars ZERO = (variable, arg) -> 0;

        /** @param arg {@link Variable#STAT} 이면 스탯 이름, 아니면 null */
        double get(Variable variable, String arg);
    }

    public enum Variable {
        STAT, LEVEL, SKILL_LEVEL, CASTER_HEALTH, CASTER_MAX_HEALTH, CASTER_MANA, TARGET_HEALTH, TARGET_MAX_HEALTH
    }

    private interface Node {
        double eval(Vars vars);

        default boolean constant() {
            return false;
        }
    }

    private record Num(double value) implements Node {
        public double eval(Vars vars) {
            return value;
        }

        public boolean constant() {
            return true;
        }
    }

    private record Var(Variable variable, String arg) implements Node {
        public double eval(Vars vars) {
            return vars.get(variable, arg);
        }
    }

    private record Neg(Node inner) implements Node {
        public double eval(Vars vars) {
            return -inner.eval(vars);
        }
    }

    private record Bin(char op, Node left, Node right) implements Node {
        public double eval(Vars vars) {
            double a = left.eval(vars);
            double b = right.eval(vars);
            return switch (op) {
                case '+' -> a + b;
                case '-' -> a - b;
                case '*' -> a * b;
                case '/' -> a / b;
                default -> Math.pow(a, b);
            };
        }
    }

    private record Call(String name, List<Node> args) implements Node {
        public double eval(Vars vars) {
            double[] v = new double[args.size()];
            for (int i = 0; i < v.length; i++) {
                v[i] = args.get(i).eval(vars);
            }
            return switch (name) {
                case "min" -> {
                    double m = v[0];
                    for (double x : v) {
                        m = Math.min(m, x);
                    }
                    yield m;
                }
                case "max" -> {
                    double m = v[0];
                    for (double x : v) {
                        m = Math.max(m, x);
                    }
                    yield m;
                }
                case "random" -> {
                    double lo = Math.min(v[0], v[1]);
                    double hi = Math.max(v[0], v[1]);
                    yield lo == hi ? lo : ThreadLocalRandom.current().nextDouble(lo, hi);
                }
                case "abs" -> Math.abs(v[0]);
                case "floor" -> Math.floor(v[0]);
                case "ceil" -> Math.ceil(v[0]);
                case "round" -> Math.round(v[0]);
                default -> Math.sqrt(v[0]);
            };
        }
    }

    private final String source;
    private final Node root;
    private final boolean constant;
    private final double constantValue;

    private Formula(String source, Node root) {
        this.source = source;
        this.root = root;
        this.constant = root.constant();
        this.constantValue = constant ? finite(root.eval(Vars.ZERO)) : 0;
    }

    public static Formula compile(String source) throws FormulaException {
        if (source == null || source.isBlank()) {
            throw new FormulaException("식이 비어 있습니다");
        }
        Parser p = new Parser(source);
        Node node = p.expression();
        p.skipSpace();
        if (p.pos < source.length()) {
            throw p.error("여기에 올 수 없는 글자 '" + source.charAt(p.pos) + "'");
        }
        return new Formula(source.trim(), node);
    }

    public double eval(Vars vars) {
        return constant ? constantValue : finite(root.eval(vars));
    }

    public boolean isConstant() {
        return constant;
    }

    public String source() {
        return source;
    }

    @Override
    public String toString() {
        return source;
    }

    // 0 으로 나눈 값이 NaN 피해로 들어가지 않게 0 으로 바꾼다
    private static double finite(double d) {
        return Double.isFinite(d) ? d : 0;
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        FormulaException error(String message) {
            return new FormulaException(message + " (" + (pos + 1) + "번째 글자: " + s + ")");
        }

        void skipSpace() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        boolean eat(char c) {
            skipSpace();
            if (pos < s.length() && s.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        Node expression() throws FormulaException {
            Node left = term();
            while (true) {
                if (eat('+')) {
                    left = fold(new Bin('+', left, term()));
                } else if (eat('-')) {
                    left = fold(new Bin('-', left, term()));
                } else {
                    return left;
                }
            }
        }

        Node term() throws FormulaException {
            Node left = unary();
            while (true) {
                if (eat('*')) {
                    left = fold(new Bin('*', left, unary()));
                } else if (eat('/')) {
                    left = fold(new Bin('/', left, unary()));
                } else {
                    return left;
                }
            }
        }

        Node unary() throws FormulaException {
            if (eat('-')) {
                return fold(new Neg(unary()));
            }
            if (eat('+')) {
                return unary();
            }
            return power();
        }

        Node power() throws FormulaException {
            Node base = atom();
            if (eat('^')) {
                return fold(new Bin('^', base, unary())); // 2^3^2 = 2^9
            }
            return base;
        }

        Node atom() throws FormulaException {
            skipSpace();
            if (pos >= s.length()) {
                throw error("식이 중간에 끝났습니다");
            }
            char c = s.charAt(pos);
            if (c == '(') {
                pos++;
                Node inner = expression();
                if (!eat(')')) {
                    throw error("')' 가 없습니다");
                }
                return inner;
            }
            if (c == '{') {
                return variable();
            }
            if (Character.isDigit(c) || c == '.') {
                return number();
            }
            if (Character.isLetter(c)) {
                return call();
            }
            throw error("여기에 올 수 없는 글자 '" + c + "'");
        }

        Node number() throws FormulaException {
            int start = pos;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) {
                pos++;
            }
            try {
                return new Num(Double.parseDouble(s.substring(start, pos)));
            } catch (NumberFormatException e) {
                pos = start;
                throw error("숫자가 아닙니다");
            }
        }

        Node variable() throws FormulaException {
            int start = pos;
            int end = s.indexOf('}', pos);
            if (end < 0) {
                throw error("'}' 가 없습니다");
            }
            String name = s.substring(pos + 1, end).trim().toLowerCase(Locale.ROOT);
            pos = end + 1;
            if (name.startsWith("stat.") && name.length() > 5) {
                return new Var(Variable.STAT, name.substring(5));
            }
            Variable v = switch (name) {
                case "level" -> Variable.LEVEL;
                case "skill.level" -> Variable.SKILL_LEVEL;
                case "caster.health" -> Variable.CASTER_HEALTH;
                case "caster.max_health" -> Variable.CASTER_MAX_HEALTH;
                case "caster.mana" -> Variable.CASTER_MANA;
                case "target.health" -> Variable.TARGET_HEALTH;
                case "target.max_health" -> Variable.TARGET_MAX_HEALTH;
                default -> null;
            };
            if (v == null) {
                pos = start;
                throw error("없는 변수 {" + name + "}");
            }
            return new Var(v, null);
        }

        Node call() throws FormulaException {
            int start = pos;
            while (pos < s.length() && Character.isLetter(s.charAt(pos))) {
                pos++;
            }
            String name = s.substring(start, pos).toLowerCase(Locale.ROOT);
            int min;
            int max;
            switch (name) {
                case "min", "max" -> {
                    min = 1;
                    max = Integer.MAX_VALUE;
                }
                case "random" -> {
                    min = 2;
                    max = 2;
                }
                case "abs", "floor", "ceil", "round", "sqrt" -> {
                    min = 1;
                    max = 1;
                }
                default -> {
                    pos = start;
                    throw error("없는 함수 " + name);
                }
            }
            if (!eat('(')) {
                throw error(name + " 다음에 '(' 가 필요합니다");
            }
            List<Node> args = new ArrayList<>();
            if (!eat(')')) {
                do {
                    args.add(expression());
                } while (eat(','));
                if (!eat(')')) {
                    throw error(name + " 의 ')' 가 없습니다");
                }
            }
            if (args.size() < min || args.size() > max) {
                throw error(name + " 의 인자는 " + min + (min == max ? "개" : "개 이상") + "여야 합니다");
            }
            Node call = new Call(name, List.copyOf(args));
            if (!name.equals("random") && args.stream().allMatch(Node::constant)) {
                return new Num(call.eval(Vars.ZERO));
            }
            return call;
        }

        private static Node fold(Node n) {
            boolean allConstant = switch (n) {
                case Bin b -> b.left().constant() && b.right().constant();
                case Neg g -> g.inner().constant();
                default -> false;
            };
            return allConstant ? new Num(n.eval(Vars.ZERO)) : n;
        }
    }
}
