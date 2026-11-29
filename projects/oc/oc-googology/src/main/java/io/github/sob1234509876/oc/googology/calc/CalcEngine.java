package io.github.sob1234509876.oc.googology.calc;

import io.github.sob1234509876.oc.googology.ComparisonResult;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalFormat;
import io.github.sob1234509876.oc.googology.Ordinal;
import io.github.sob1234509876.oc.googology.TransfiniteHyperoperation;
import io.github.sob1234509876.oc.googology.bms.BmsMatrix;
import io.github.sob1234509876.oc.googology.bms.BmsOrdinal;
import io.github.sob1234509876.oc.googology.bms.BmsOrdinalNotation;
import lombok.AccessLevel;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The pure command engine of the debugging calculator: {@link #execute(String)} turns one input line into
 * one output text and never throws, so the interactive REPL in {@link Calc} is a bare read-print loop and
 * the self check can drive the exact same code paths without a console.
 *
 * <p><b>Commands</b> (a line whose first word is a command runs that command; anything else is a natural
 * expression to evaluate):
 *
 * <ul>
 *   <li>a <b>natural expression</b>: {@code + - * / mod} at the usual precedence, and the arrow family
 *       {@code ^, ^^, ↑, ↑↑, ...} right associative on top ({@code 2^3^2} is {@code 2^(3^2)}); a
 *       parenthesized group {@code ( ... )} nests arbitrarily and overrides every operator precedence;
 *       atoms are whatever {@link Natural#parse(String)} reads - decimal digits, {@code 1e100},
 *       {@code beyond};</li>
 *   <li>{@code cmp a b} - the three comparison channels: the total order's sign, the four-valued proof
 *       (or {@code UNKNOWN}), and the documented lean;</li>
 *   <li>{@code log base x}, {@code slog base x}, {@code root d x}, {@code hyperinv arrows base x} - the
 *       level-resolved inverses of {@link Natural};</li>
 *   <li>{@code hyp base level height} - {@code base{level}height} through
 *       {@link TransfiniteHyperoperation}; the level is a Bashicu matrix in text form ({@code (0)(1)} is
 *       {@code ω}) or a plain number for a finite level;</li>
 *   <li>{@code rank x} - the hyperoperation rank of a tower and its level reduced at the tower's own
 *       height;</li>
 *   <li>{@code ord matrix}, {@code ordcmp a b}, {@code ordseq matrix [n]}, {@code ordexp matrix n} - read a
 *       Bashicu ordinal, compare two (the exact lexicographic proof plus the verdict), print the first
 *       {@code n} fundamental sequence elements in the {@code ω[m] = m+1} convention, and run the bad-root
 *       expansion chain {@code S[n] = G ~ B_0 ~ ... ~ B_{n-1}} one element per line, where an element above
 *       the notation's column bound reports as 不可物化 instead of crashing;</li>
 *   <li>{@code format plain|ascii|latex} - the output rendering, backed by {@link NaturalFormat};</li>
 *   <li>{@code help}, {@code quit}.</li>
 * </ul>
 *
 * <p><b>Forgiving by design.</b> Whitespace is optional around operators, every bad input produces a
 * message naming what went wrong, and no command mutates anything except the output format. Every
 * expression argument slot splits at whitespace outside parentheses, so {@code cmp (2 + 3) 6} keeps the
 * group as one argument; ordinal arguments stay single whitespace-delimited tokens: the parentheses of
 * the matrix writing are not grouped expressions, which keeps the two grammars from ever colliding.
 *
 * @see Calc
 * @since 2.0a
 */
public final class CalcEngine {

    /** A rejected input: carries the message the REPL prints and never a stack trace. */
    private static final class CalcError extends RuntimeException {

        private CalcError(String message) {
            super(message);
        }
    }

    /**
     * Splits an expression into atoms, operators and parentheses: runs of carets, runs of up arrows, the
     * four written operators, {@code mod} and the two grouping brackets. Kept as one pattern so the
     * tokenizer and its arrow counting stay together.
     */
    private static final Pattern OPERATOR = Pattern.compile("(\\^+|↑+|\\+|\\*|/|mod|\\(|\\)|-)");

    private static final List<String> COMMANDS = List.of(
            "<表达式>", "cmp a b", "log base x", "slog base x", "root d x", "hyperinv arrows base x",
            "hyp base level height", "rank x", "ord matrix", "ordcmp a b", "ordseq matrix [n]",
            "ordexp matrix n（展开份数 0 到 64，超过 2048 列的项显示为不可物化）",
            "format plain|ascii|latex", "help");

    private @NonNull String format = "ascii";

    /**
     * Executes one line and returns the output, empty for a blank line or a silent success. This is the
     * one entry point both the REPL and the self check drive, and it never throws: a rejected input comes
     * back as an {@code 错误：...} line, and so does an unexpected runtime failure or a pathologically
     * deep expression. Only fatal {@link Error}s such as {@link OutOfMemoryError} can still escape.
     */
    public @NonNull String execute(@Nullable String line) {
        if (line == null) {
            return "";
        }
        String trimmed = line.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        try {
            return dispatch(trimmed);
        } catch (CalcError | IllegalArgumentException | IllegalStateException | UnsupportedOperationException |
                 ArithmeticException error) {
            return "错误：" + error.getMessage();
        } catch (RuntimeException error) {
            // Contract backstop: a bug such as a NullPointerException must not escape the never-throws
            // entry point. The message of an unexpected error can be null, so render the whole exception.
            return "错误：" + error;
        } catch (StackOverflowError deep) {
            return "错误：表达式嵌套过深";
        }
    }

    /** The current output format, for the prompt-less scripted use. */
    public @NonNull String format() {
        return format;
    }

    private @NonNull String dispatch(@NonNull String line) {
        String head = firstWord(line);
        String rest = line.substring(head.length()).trim();
        return switch (head) {
            case "help" -> help();
            case "quit", "exit" -> "quit";
            case "format" -> setFormat(rest);
            case "cmp" -> compare(rest);
            case "log" -> inverse(rest, 1);
            case "slog" -> inverse(rest, 2);
            case "root" -> root(rest);
            case "hyperinv" -> hyperInverse(rest);
            case "hyp" -> hyperoperation(rest);
            case "rank" -> rank(rest);
            case "ord" -> ordinal(rest);
            case "ordcmp" -> ordinalCompare(rest);
            case "ordseq" -> ordinalSequence(rest);
            case "ordexp" -> ordinalExpansion(rest);
            default -> {
                if (looksLikeCommand(head)) {
                    throw new CalcError("命令 " + head + " 需要参数，用法见 help");
                }
                yield formatNatural(evalNatural(line));
            }
        };
    }

    private static boolean looksLikeCommand(@NonNull String head) {
        return switch (head) {
            case "cmp", "log", "slog", "root", "hyperinv", "hyp", "rank", "ord", "ordcmp", "ordseq", "ordexp",
                    "format" -> true;
            default -> false;
        };
    }

    private static @NonNull String firstWord(@NonNull String line) {
        int end = 0;
        while (end < line.length() && !Character.isWhitespace(line.charAt(end))) {
            end++;
        }
        return line.substring(0, end);
    }

    private static @NonNull String help() {
        StringBuilder text = new StringBuilder();
        text.append("调试用大数计算器。表达式：+ - * / mod，幂与箭头 ^ ^^ ↑ ↑↑ …（右结合），括号 ( … ) 覆盖优先级，1e100、beyond。命令：");
        for (String command : COMMANDS) {
            text.append("\n  ").append(command);
        }
        text.append("\n  quit             退出（管道模式下到输入末尾自然退出）");
        return text.toString();
    }

    private @NonNull String setFormat(@NonNull String rest) {
        if (rest.equals("plain") || rest.equals("ascii") || rest.equals("latex")) {
            format = rest;
            return "输出格式已切换为 " + rest;
        }
        if (rest.isEmpty()) {
            return "当前输出格式：" + format;
        }
        throw new CalcError("format 需要 plain、ascii 或 latex，当前是 " + format);
    }

    /** Renders a natural result in the current format, with a describe line underneath. */
    private @NonNull String formatNatural(@NonNull Natural value) {
        String main;
        if (format.equals("plain")) {
            main = value.toString();
        } else if (format.equals("latex")) {
            main = NaturalFormat.latex(value);
        } else {
            main = NaturalFormat.ascii(value);
        }
        return main + "\n" + value.describe();
    }

    // ------------------------------------------------------------------ natural expressions

    /**
     * Evaluates a natural expression: tokens the line into atoms, operators and parentheses and runs the
     * precedence climb from {@code + -} over {@code * / mod} to the arrows, with {@code ( ... )} groups
     * restarting the climb at the top. Right associativity on the arrow level is what makes {@code 2^3^2}
     * read as {@code 2^(3^2)}.
     *
     * @throws CalcError when any atom is not something {@link Natural#parse(String)} understands or the
     *         parentheses do not balance
     */
    public @NonNull Natural evalNatural(@NonNull String text) {
        List<String> tokens = tokenize(text);
        if (tokens.isEmpty()) {
            throw new CalcError("空表达式：" + text);
        }
        Parser parser = new Parser(tokens);
        Natural value = parser.parseSum();
        if (!parser.done()) {
            throw new CalcError(parser.peek().equals(")")
                    ? "括号不匹配：多余的 )：" + text
                    : "表达式没读完，多余的部分从 " + parser.peek() + " 开始：" + text);
        }
        return value;
    }

    private static @NonNull List<String> tokenize(@NonNull String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = OPERATOR.matcher(text);
        int start = 0;
        while (matcher.find()) {
            addAtom(tokens, text.substring(start, matcher.start()));
            tokens.add(matcher.group());
            start = matcher.end();
        }
        addAtom(tokens, text.substring(start));
        return tokens;
    }

    /** Adds an atom token unless it is blank; atoms are read with {@link Natural#parse(String)}. */
    private static void addAtom(@NonNull List<String> tokens, @NonNull String raw) {
        String atom = raw.trim();
        if (!atom.isEmpty()) {
            tokens.add(atom);
        }
    }

    /** The precedence climb over a finished token list. The constructor is a pure field assignment, so Lombok generates it. */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    private static final class Parser {

        @NonNull
        private final List<String> tokens;
        private int position;

        boolean done() {
            return position >= tokens.size();
        }

        @NonNull String peek() {
            return done() ? "" : tokens.get(position);
        }

        private @NonNull String next() {
            if (done()) {
                throw new CalcError("表达式在运算符处结束");
            }
            return tokens.get(position++);
        }

        @NonNull Natural parseSum() {
            Natural value = parseProduct();
            while (peek().equals("+") || peek().equals("-")) {
                String operator = next();
                Natural right = parseProduct();
                value = operator.equals("+") ? value.add(right) : value.subtractClamped(right);
            }
            return value;
        }

        @NonNull Natural parseProduct() {
            Natural value = parseArrows();
            while (peek().equals("*") || peek().equals("/") || peek().equalsIgnoreCase("mod")) {
                String operator = next();
                Natural right = parseArrows();
                if (operator.equals("*")) {
                    value = value.multiply(right);
                } else if (operator.equals("/")) {
                    value = value.divide(right);
                } else {
                    Natural dividend = value;
                    value = value.remainder(right).orElseThrow(() -> new CalcError(
                            dividend + " mod " + right + " 的余数在结构分辨率下不可知"));
                }
            }
            return value;
        }

        @NonNull Natural parseArrows() {
            Natural value = parseAtom();
            int arrows = arrowCount(peek());
            if (arrows > 0) {
                next();
                Natural height = parseArrows();   // right associative: 2^3^2 = 2^(3^2)
                return Natural.arrow(value, arrows, height);
            }
            return value;
        }

        private @NonNull Natural parseAtom() {
            String token = next();
            if (token.equals("(")) {
                Natural value = parseSum();
                if (!peek().equals(")")) {
                    throw new CalcError("括号不匹配：( 之后缺少 )");
                }
                next();
                return value;
            }
            if (token.equals(")")) {
                throw new CalcError("括号不匹配：出现了没有开始括号的 )");
            }
            Optional<Natural> parsed = Natural.parse(token);
            if (parsed.isEmpty()) {
                throw new CalcError("无法解析 " + token + "（数字、1e100、beyond、括号或运算符）");
            }
            return parsed.get();
        }

        private static int arrowCount(@NonNull String token) {
            if (token.isEmpty()) {
                return 0;
            }
            int arrows = 0;
            while (arrows < token.length() && (token.charAt(arrows) == '^' || token.charAt(arrows) == '↑')) {
                arrows++;
            }
            return arrows == token.length() ? arrows : 0;
        }
    }

    private @NonNull Natural evalOne(@NonNull String text, @NonNull String what) {
        if (text.isEmpty()) {
            throw new CalcError(what + " 缺少参数");
        }
        return evalNatural(text);
    }

    /** Splits the rest of a two-argument command at the first whitespace run outside parentheses. */
    private static @NonNull String[] twoArguments(@NonNull String rest, @NonNull String command) {
        int split = splitIndex(rest);
        if (split < 0) {
            throw new CalcError(command + " 需要两个参数");
        }
        return new String[]{rest.substring(0, split).trim(), rest.substring(split).trim()};
    }

    /** The first whitespace at paren depth zero: a {@code ( ... )} group keeps its inner spaces. */
    private static int splitIndex(@NonNull String rest) {
        int depth = 0;
        for (int index = 0; index < rest.length(); index++) {
            char current = rest.charAt(index);
            if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && Character.isWhitespace(current)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * Splits the rest of a command into argument tokens at depth-zero whitespace runs, so a parenthesized
     * expression stays one argument while the matrix writing {@code (0)(1)} still comes out as one token.
     */
    private static @NonNull List<String> depthTokens(@NonNull String rest) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        int depth = 0;
        for (int index = 0; index < rest.length(); index++) {
            char current = rest.charAt(index);
            if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth = Math.max(0, depth - 1);
            }
            if (depth == 0 && Character.isWhitespace(current)) {
                if (token.length() > 0) {
                    tokens.add(token.toString());
                    token.setLength(0);
                }
            } else {
                token.append(current);
            }
        }
        if (token.length() > 0) {
            tokens.add(token.toString());
        }
        return tokens;
    }

    // ------------------------------------------------------------------ comparison and inverses

    private @NonNull String compare(@NonNull String rest) {
        String[] parts = twoArguments(rest, "cmp");
        Natural left = evalOne(parts[0], "cmp");
        Natural right = evalOne(parts[1], "cmp");
        ComparisonResult proof = left.compareMagnitude(right);
        ComparisonResult lean = left.compareWithLean(right);
        int order = left.compareTo(right);
        String text = "全序：" + relative(left, right, order) +
                "\n四值证明：" + proof +
                "\n带倾向：" + lean +
                "\nlog10 ≈ " + logText(left) + " 与 " + logText(right);
        return text;
    }

    private static @NonNull String relative(@NonNull Natural left, @NonNull Natural right, int order) {
        if (order == 0) {
            return left + " = " + right;
        }
        return order < 0 ? left + " < " + right : left + " > " + right;
    }

    private static @NonNull String logText(@NonNull Natural value) {
        double log = value.log10Approx();
        return log >= 1.0e300 ? "≥1e300" : String.valueOf(Math.round(log * 1000.0) / 1000.0);
    }

    /** The inverses {@code log} and {@code slog}: the base comes first, the value second. */
    private @NonNull String inverse(@NonNull String rest, int arrows) {
        String[] parts = twoArguments(rest, arrows == 1 ? "log" : "slog");
        Natural base = evalOne(parts[0], arrows == 1 ? "log" : "slog");
        Natural value = evalOne(parts[1], "值");
        Optional<Natural> result = arrows == 1 ? value.log(base) : value.superLog(base);
        if (result.isEmpty()) {
            return arrows == 1
                    ? "log_" + base + "(" + value + ") 在这个结构分辨率下不可知"
                    : "slog_" + base + "(" + value + ") 在这个结构分辨率下不可知";
        }
        return formatNatural(result.get());
    }

    private @NonNull String root(@NonNull String rest) {
        String[] parts = twoArguments(rest, "root");
        Natural degree = evalOne(parts[0], "root");
        Natural value = evalOne(parts[1], "值");
        return formatNatural(value.root(degree).orElseThrow(() -> new CalcError(
                value + " 的 " + degree + " 次方根在结构分辨率下不可知")));
    }

    private @NonNull String hyperInverse(@NonNull String rest) {
        List<String> arguments = depthTokens(rest);
        if (arguments.size() != 3) {
            throw new CalcError("hyperinv 需要三个参数：arrows base value");
        }
        int arrows;
        try {
            arrows = Integer.parseInt(arguments.get(0));
        } catch (NumberFormatException error) {
            throw new CalcError("箭头数必须是整数：" + arguments.get(0));
        }
        Natural base = evalOne(arguments.get(1), "hyperinv");
        Natural value = evalOne(arguments.get(2), "hyperinv");
        Optional<Natural> result = value.hyperInverse(base, arrows);
        if (result.isEmpty()) {
            return "hyperInverse(" + base + ", " + arrows + ") 对 " + value + " 不可证，返回空";
        }
        return formatNatural(result.get());
    }

    // ------------------------------------------------------------------ transfinite levels

    private @NonNull String hyperoperation(@NonNull String rest) {
        List<String> arguments = depthTokens(rest);
        if (arguments.size() != 3) {
            throw new CalcError("hyp 需要三个参数：base level height（级别写 BMS 矩阵或数字）");
        }
        Natural base = evalOne(arguments.get(0), "hyp");
        Ordinal level = evalLevel(arguments.get(1));
        Natural height = evalOne(arguments.get(2), "hyp");
        Natural value = TransfiniteHyperoperation.apply(base, level, height);
        String levelText = level.finiteValue().isPresent()
                ? level.finiteValue().orElseThrow().toString()
                : level.render();
        return formatNatural(value) + "\n级别：" + levelText + "，归约后：" + reducedLevelText(value);
    }

    /** The hyperoperation level: a Bashicu matrix in text form, or a number for a finite level. */
    private static @NonNull Ordinal evalLevel(@NonNull String token) {
        Optional<Natural> finite = Natural.parse(token);
        if (finite.isPresent()) {
            return BmsOrdinalNotation.standard().finite(finite.get());
        }
        try {
            return BmsOrdinal.of(BmsMatrix.parse(token));
        } catch (IllegalArgumentException error) {
            throw new CalcError("级别既不是数字也不是 BMS 矩阵：" + token);
        }
    }

    private static @NonNull String reducedLevelText(@NonNull Natural value) {
        Optional<Ordinal> reduced = value.reducedLevel();
        if (reduced.isEmpty()) {
            return value.finiteLevel().isPresent()
                    ? "有限级别 " + value.finiteLevel().orElseThrow()
                    : "在预算内归约不完";
        }
        Ordinal level = reduced.get();
        return level instanceof BmsOrdinal ordinal ? ordinal.render() : level.toString();
    }

    private @NonNull String rank(@NonNull String rest) {
        Natural value = evalOne(rest, "rank");
        String text = formatNatural(value) +
                "\nrank()：" + value.rank().map(Ordinal::render).orElse("（精确值或 BEYOND 没有级别）") +
                "\n归约后级别：" + reducedLevelText(value);
        return text;
    }

    // ------------------------------------------------------------------ ordinals

    private static @NonNull BmsOrdinal evalOrdinal(@NonNull String token) {
        try {
            return BmsOrdinal.of(BmsMatrix.parse(token));
        } catch (IllegalArgumentException error) {
            throw new CalcError("不是 BMS 矩阵：" + token + "（例如 (0)(1) 是 ω，(0)(1,1) 是 ε₀）");
        }
    }

    private @NonNull String ordinal(@NonNull String rest) {
        BmsOrdinal value = evalOrdinal(rest);
        return value.toString() + "（" + value.render() + "）"
                + (value.finiteValue().isPresent() ? "，有限" : value.isLimit() ? "，极限" : "，后继");
    }

    /**
     * {@code ordcmp a b}: the lexicographic comparison of two Bashicu ordinals. The relation line keeps the
     * signed order, and the verdict line reports the proof from
     * {@link BmsOrdinal#compareMagnitude(BmsOrdinal)} - for BMS this is always one of the three exact
     * proofs, never {@code UNKNOWN} and never a lean - with the verdict spelled out in words.
     */
    private @NonNull String ordinalCompare(@NonNull String rest) {
        String[] parts = twoArguments(rest, "ordcmp");
        BmsOrdinal left = evalOrdinal(parts[0]);
        BmsOrdinal right = evalOrdinal(parts[1]);
        ComparisonResult proof = left.compareMagnitude(right);
        int order = left.compareTo(right);
        String relation = order == 0 ? left + " = " + right
                : order < 0 ? left + " < " + right : left + " > " + right;
        String verdict = switch (proof) {
            case GREATER -> "GREATER（前者大）";
            case LESS -> "LESS（后者大）";
            case EQUAL -> "EQUAL（相等）";
            default -> proof.toString();
        };
        return relation + "\n证明：" + verdict;
    }

    private @NonNull String ordinalSequence(@NonNull String rest) {
        String matrix = rest;
        int count = 5;
        int split = splitIndex(rest);
        if (split >= 0) {
            matrix = rest.substring(0, split).trim();
            try {
                count = Integer.parseInt(rest.substring(split).trim());
            } catch (NumberFormatException error) {
                throw new CalcError("基本列项数必须是整数：" + rest.substring(split).trim());
            }
        }
        if (count < 0 || count > 64) {
            throw new CalcError("基本列项数要在 0 到 64 之间，是 " + count);
        }
        BmsOrdinal value = evalOrdinal(matrix);
        if (!value.isLimit()) {
            return value + " 不是极限序数，没有基本列";
        }
        StringBuilder text = new StringBuilder(value + " 的基本列（ω[m]=m+1 约定，前 " + count + " 项）：");
        for (int index = 0; index < count; index++) {
            Optional<Ordinal> element = value.fundamentalSequence(Natural.of(index));
            if (element.isEmpty()) {
                text.append("\n  [").append(index).append("] 不可物化（实现的上限）");
                continue;
            }
            Ordinal item = element.get();
            String rendered = item instanceof BmsOrdinal ordinal ? ordinal.render() : item.toString();
            text.append("\n  [").append(index).append("] ").append(rendered);
        }
        return text.toString();
    }

    /**
     * {@code ordexp matrix n}: the raw bad-root expansion of {@link BmsOrdinal#expand(int)}, presented the
     * way the documentation does - the chain {@code S[n] = G ~ B_0 ~ ... ~ B_{n-1}} with {@code B_0 = B} -
     * one element per line from {@code S[0] = G} up to {@code S[n]}, each line labelling the chain prefix
     * it carries and showing the resulting matrix (with the identified ordinal name where the shape has
     * one, so the reader sees {@code ω²} expand into {@code ω·2}, {@code ω·3}, ...). An element whose
     * matrix would exceed {@link BmsOrdinalNotation#MAX_EXPANSION_COLUMNS} columns is not materialised:
     * the line says 不可物化 instead, which is this implementation's documented bound rather than a
     * mathematical claim. The matrix stays a single whitespace-delimited token and the count a plain
     * integer, so the parenthesized-argument grammar never collides with the matrix writing.
     */
    private @NonNull String ordinalExpansion(@NonNull String rest) {
        int split = splitIndex(rest);
        if (split < 0) {
            throw new CalcError("ordexp 需要矩阵和展开份数两个参数");
        }
        String matrix = rest.substring(0, split).trim();
        String countText = rest.substring(split).trim();
        int count;
        try {
            count = Integer.parseInt(countText);
        } catch (NumberFormatException error) {
            throw new CalcError("展开份数必须是整数：" + countText);
        }
        if (count < 0 || count > 64) {
            throw new CalcError("展开份数要在 0 到 64 之间，是 " + count);
        }
        BmsOrdinal value = evalOrdinal(matrix);
        if (!value.isLimit()) {
            return value + " 不是极限序数，没有坏根展开";
        }
        StringBuilder text = new StringBuilder(value + " 的坏根展开（S[n] = G ~ B_0 ~ … ~ B_{n-1}，S[0] 到 S["
                + count + "]）：");
        for (int index = 0; index <= count; index++) {
            Optional<BmsOrdinal> element = value.fundamentalSequence(index);
            if (element.isEmpty()) {
                text.append("\n  S[").append(index).append("] 不可物化（需要超过 ")
                        .append(BmsOrdinalNotation.MAX_EXPANSION_COLUMNS).append(" 列，实现的上限）");
                continue;
            }
            BmsOrdinal item = element.get();
            text.append("\n  S[").append(index).append("] = ").append(chainLabel(index)).append(" = ")
                    .append(item);
            String rendered = item.render();
            if (!rendered.equals(item.toString())) {
                text.append("（").append(rendered).append("）");
            }
        }
        return text.toString();
    }

    /** The chain label {@code G}, {@code G ~ B_0}, {@code G ~ B_0 ~ B_1}, ... for the expansion listing. */
    private static @NonNull String chainLabel(int index) {
        if (index == 0) {
            return "G";
        }
        StringBuilder label = new StringBuilder("G ~ B_0");
        for (int copy = 1; copy < index; copy++) {
            label.append(" ~ B_").append(copy);
        }
        return label.toString();
    }
}
