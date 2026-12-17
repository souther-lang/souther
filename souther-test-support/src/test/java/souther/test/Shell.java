package souther.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The shell this repository runs, a script or a step's run, read as the tests that hold how it is
 * written read it: as commands, each with the code the shell runs and the parts it runs one by one.
 *
 * <p>A test asks one of two things of the shell. What a command runs it asks of a part: a simple
 * command, apart from the ones a pipe or a list joins it to and from the ones it substitutes, with
 * the operator after it. Where a command is, inside which loop, it asks of the parts in their order,
 * the reserved words that open and close a loop being the first words of parts. So the shell is read
 * for its quotes, its substitutions and subshells, its operators and its case patterns, the way the
 * shell reads them, and for nothing else: where a backslash continues a line, the two are dropped,
 * as the shell drops them.
 *
 * <p>Nor is this repository's shell written in every form the shell reads. A form this reading would
 * take otherwise than the shell does is refused, with where it is, and not read the nearest way: a
 * line a pipe, an and or an or ends, which the shell goes on with past comments and blank lines; a
 * comment or a blank line after a line a backslash continues, which ends the command; a command
 * substituted between backquotes; a here document opened with {@code <<-}, whose end a tab may
 * precede; one whose word is more than a name, quoted whole or not, up to where the shell's word
 * ends; an unquoted one that substitutes a command, which would run code that is not a command's;
 * and text that ends inside a command. A here document is otherwise data, read from the line after
 * the one that opens it up to a line that is its word and nothing else, and is no command's code.
 *
 * <p>A function is one that opens with its name, a pair of parentheses and a brace on a line of its
 * own and closes with a brace at the start of one; those two lines are no command's.
 *
 * <p>It is the reading of souther-native-compiler's {@code Scripts}, which the same checks there are
 * asked of.
 */
final class Shell {

    private static final Pattern OPENS = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*)\\(\\) \\{\\s*$");

    /** A here document's word, after its {@code <<}, quoted or not. */
    private static final Pattern WORD = Pattern.compile("\\s*(['\"]?)([A-Za-z_][A-Za-z0-9_]*)\\1(?=[\\s;|&()<>]|$)");

    /** What a part says where the next word is a case's first pattern. */
    private static final Pattern CASE = Pattern.compile("\\s*case\\s.*\\sin", Pattern.DOTALL);

    private static final Pattern ESAC = Pattern.compile("esac(?=[\\s;|&()<>]|$)");

    /**
     * The operators that join the part after them to the pipeline or the list of the one before: a
     * line one ends goes on with the next. The others, {@code ;}, {@code ;;} and {@code &}, end a list.
     */
    private static final Set<String> JOINING = Set.of("|", "|&", "&&", "||");

    /** A reserved word before a command's name, which runs the command after it. */
    private static final Pattern RESERVED = Pattern.compile("^(?:!|\\{|if|elif|while|until|do|then|else|time)(?:\\s+|$)");

    private static final Set<String> LOOPS = Set.of("while", "until", "for", "select");

    private static final Pattern ASSIGNMENT = Pattern.compile(
            "^[A-Za-z_][A-Za-z0-9_]*(?:\\[[^\\]]*\\])?\\+?=(?:'[^']*'|\"(?:[^\"\\\\]|\\\\.)*\"|[^\\s'\"])*(?:\\s+|$)");

    /** A command that runs the one after it. */
    private static final Pattern RUNS_THE_NEXT = Pattern.compile("^(?:command|exec|env)(?:\\s+-\\S+)*(?:\\s+|$)");

    private static final Pattern FIRST_WORD = Pattern.compile("^(?:'([^']*)'|\"([^\"]*)\"|(\\S+))");

    private Shell() {
    }

    /** A form this reading would take otherwise than the shell does, with where it is. */
    static final class Refused extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Refused(String why) {
            super(why);
        }
    }

    /**
     * A command: where it is, {@code <name>:<line>}, the code the shell runs, its lines one after
     * another and no comment, its parts in order, and the function it is in, or "".
     */
    record Command(String where, String code, List<Part> parts, String function) {
    }

    /**
     * A simple command of a command, or of a group: its code; its own, the code with what its groups
     * run left out, as {@code x="$()"}; the operator after it, {@code |}, {@code |&}, which pipes its
     * standard error with its output, {@code ||}, {@code &&}, {@code ;}, {@code ;;} or {@code &},
     * where the end of a line, or of the group, is a {@code ;}; and the groups it holds, in order.
     */
    record Part(String code, String own, String operator, List<Group> groups) {

        /** Whether its output, by {@code |}, or its output and its error, by {@code |&}, is the next part's input. */
        boolean pipes() {
            return operator.equals("|") || operator.equals("|&");
        }

        /** The loop it opens, by the reserved word it starts with, {@code while}, {@code until}, {@code for} or {@code select}, or "". */
        String loop() {
            Matcher first = FIRST_WORD.matcher(own);
            return (first.lookingAt() && LOOPS.contains(first.group())) ? first.group() : "";
        }

        /**
         * The name of the command it runs: its first word after the reserved words and assignments
         * before it, and after {@code command}, {@code exec} or {@code env}, which run what follows;
         * of a path, its last name; "" where it runs none. A part that is a reserved word with no
         * command after it, {@code for}, {@code done}, {@code fi}, is named by that word.
         */
        String command() {
            String rest = own;
            while (true) {
                String stripped = RUNS_THE_NEXT.matcher(ASSIGNMENT.matcher(RESERVED.matcher(rest).replaceFirst(""))
                        .replaceFirst("")).replaceFirst("");
                if (stripped.equals(rest)) {
                    break;
                }
                rest = stripped;
            }
            Matcher word = FIRST_WORD.matcher(rest);
            if (!word.lookingAt()) {
                return "";
            }
            String name = word.group().replace("'", "").replace("\"", "");
            return name.substring(name.lastIndexOf('/') + 1);
        }

        /** This part and every part of what it substitutes or runs in a subshell. */
        Stream<Part> andWhatItHolds() {
            return Stream.concat(Stream.of(this),
                    groups.stream().flatMap(it -> it.parts().stream()).flatMap(Part::andWhatItHolds));
        }
    }

    /** What a part runs apart: a command substitution, {@code $(...)}, or a subshell, {@code (...)}. */
    record Group(boolean substitution, List<Part> parts) {
    }

    /** The commands of <text>, the shell of <name>; refuses a form it is not to be written in. */
    static List<Command> commands(String name, String text) {
        List<String> lines = text.lines().toList();
        List<Command> commands = new ArrayList<>();
        StringBuilder code = new StringBuilder();
        String function = "";
        boolean pattern = false;
        int from = 0;
        int at = 0;
        while (at < lines.size()) {
            String line = lines.get(at);
            if (code.isEmpty()) {
                from = at;
                if (line.isBlank() || line.strip().startsWith("#")) {
                    at++;
                    continue;
                }
                Matcher opens = OPENS.matcher(line);
                if (opens.matches() || line.startsWith("}")) {
                    function = opens.matches() ? opens.group(1) : "";
                    at++;
                    continue;
                }
            }
            int before = code.length();
            code.append(line).append('\n');
            at++;
            Reading reading;
            try {
                reading = new Reader(code.toString(), pattern).read();
            } catch (Refused e) {
                throw new Refused(name + ":" + at + ": " + e.getMessage());
            }
            for (Document document : reading.documents()) {
                if (document.at() < before) {
                    continue;
                }
                int opened = at;
                StringBuilder body = new StringBuilder();
                while (at < lines.size() && !lines.get(at).equals(document.word())) {
                    body.append(lines.get(at)).append('\n');
                    at++;
                }
                if (at == lines.size()) {
                    throw new Refused(name + ":" + opened + ": a here document with no line that ends it: "
                            + document.word());
                }
                at++;
                if (!document.quoted() && (body.indexOf("$(") >= 0 || body.indexOf("`") >= 0)) {
                    throw new Refused(name + ":" + opened + ": an unquoted here document that substitutes a command");
                }
            }
            if (reading.open()) {
                continue;
            }
            commands.add(new Command(name + ":" + (from + 1), reading.code(), reading.parts(), function));
            pattern = reading.pattern();
            code.setLength(0);
        }
        if (!code.isEmpty()) {
            throw new Refused(name + ":" + (from + 1) + ": a command the text ends inside");
        }
        return commands;
    }

    /** A here document opened at <at> of a command's text, with its word, and whether that is quoted. */
    private record Document(int at, String word, boolean quoted) {
    }

    /**
     * What one read of a command's text, so far, tells: its code, its parts, the here documents it
     * opens, whether it is open, a quote, a group or a continued line not closed, so that the
     * command goes on with the next line, and whether what comes after it is a case's pattern.
     */
    private record Reading(String code, List<Part> parts, List<Document> documents, boolean open, boolean pattern) {
    }

    /** One read of a command's text, from outside any quote: one method to each context it opens. */
    private static final class Reader {

        private final String text;
        private final StringBuilder code = new StringBuilder();
        private final List<Document> documents = new ArrayList<>();
        private boolean open;
        private int at;

        /** Whether the text starts, and then whether it ends, where a case's pattern is next. */
        private boolean pattern;

        Reader(String text, boolean pattern) {
            this.text = text;
            this.pattern = pattern;
        }

        Reading read() {
            List<Part> parts = list(false);
            return new Reading(code.toString().stripTrailing(), parts, documents, open, pattern);
        }

        /** A part being read: where its code starts, and its groups with where each one's code is. */
        private final class Building {

            private final int from;
            private final List<Group> groups = new ArrayList<>();
            private final List<int[]> spans = new ArrayList<>();

            Building(int from) {
                this.from = from;
            }

            boolean empty() {
                return code.substring(from).isBlank() && groups.isEmpty();
            }

            Part done(String operator) {
                StringBuilder own = new StringBuilder();
                int after = from;
                for (int[] span : spans) {
                    own.append(code, after, span[0]);
                    after = span[1];
                }
                own.append(code, after, code.length());
                return new Part(code.substring(from).strip(), own.toString().strip(), operator, List.copyOf(groups));
            }
        }

        /**
         * The parts of a list up to the end of the text, or, in a group, up to the parenthesis closing
         * it. A case's pattern, after its {@code in} and after each {@code ;;} up to its {@code esac},
         * is no part, and an or in it is no pipe.
         */
        private List<Part> list(boolean group) {
            List<Part> parts = new ArrayList<>();
            Building part = new Building(code.length());
            String last = ";";
            boolean pattern = !group && this.pattern;
            while (at < text.length()) {
                char c = text.charAt(at);
                if (group && c == ')' && !pattern) {
                    if (!part.empty()) {
                        parts.add(part.done(";"));
                    }
                    return parts;
                }
                if (!pattern && Character.isWhitespace(c) && CASE.matcher(code.substring(part.from)).matches()) {
                    pattern = true;
                }
                if (pattern && !Character.isWhitespace(c)) {
                    if (!part.empty()) {
                        parts.add(part.done(";"));
                    }
                    pattern = false;
                    if (!ESAC.matcher(text).region(at, text.length()).lookingAt()) {
                        pattern();
                    }
                    part = new Building(code.length());
                    continue;
                }
                int from = at;
                String operator = operator();
                if (operator != null) {
                    if (part.empty()) {
                        if (operator.equals("\n") && JOINING.contains(last)) {
                            throw new Refused("a line that " + last + " ends, which the next line goes on with");
                        }
                    } else {
                        last = operator.equals("\n") ? ";" : operator;
                        parts.add(part.done(last));
                    }
                    pattern |= operator.equals(";;");
                    code.append(text, from, at);
                    part = new Building(code.length());
                    continue;
                }
                read(c, part);
            }
            open |= group;
            if (!part.empty()) {
                parts.add(part.done(";"));
            }
            if (!group) {
                this.pattern = pattern;
            }
            return parts;
        }

        /** Reads what starts at <c>, outside quotes, into <part>. */
        private void read(char c, Building part) {
            if (c == '\\') {
                escape();
            } else if (c == '\'') {
                single();
            } else if (c == '"') {
                dbl(part);
            } else if (c == '`') {
                throw new Refused("a command substituted between backquotes");
            } else if (text.startsWith("$'", at)) {
                escaping();
            } else if (text.startsWith("$(", at)) {
                take(2);
                group(true, part);
            } else if (text.startsWith("${", at)) {
                parameter(part);
            } else if (c == '(') {
                take(1);
                group(false, part);
            } else if (c == '#' && (at == 0 || Character.isWhitespace(text.charAt(at - 1)))) {
                while (at < text.length() && text.charAt(at) != '\n') {
                    at++;
                }
            } else if (text.startsWith("<<<", at)) {
                take(3);
            } else if (text.startsWith("<<", at)) {
                document();
            } else {
                take(1);
            }
        }

        /** The operator at the reader, taken, or null: a line's end is one. */
        private String operator() {
            for (String operator : List.of("||", "&&", ";;", "|&", "|", ";", "\n")) {
                if (text.startsWith(operator, at)) {
                    at += operator.length();
                    return operator;
                }
            }
            if (text.charAt(at) == '&' && at > 0 && "<>".indexOf(text.charAt(at - 1)) < 0
                    && !text.startsWith("&>", at)) {
                at++;
                return "&";
            }
            return null;
        }

        /** A case's pattern, up to and with the parenthesis that ends it. */
        private void pattern() {
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == ')') {
                    take(1);
                    return;
                }
                if (c == '\\') {
                    take(Math.min(2, text.length() - at));
                } else if (c == '\'') {
                    single();
                } else if (c == '"') {
                    dbl(new Building(code.length()));
                } else {
                    take(1);
                }
            }
            open = true;
        }

        private void group(boolean substitution, Building part) {
            int from = code.length();
            List<Part> parts = list(true);
            part.spans.add(new int[] {from, code.length()});
            part.groups.add(new Group(substitution, parts));
            if (at < text.length()) {
                take(1);
            }
        }

        /** A backslash: before a line break, it and the break are nothing, as the shell drops them. */
        private void escape() {
            if (text.startsWith("\\\n", at)) {
                at += 2;
                continued();
            } else {
                take(Math.min(2, text.length() - at));
            }
        }

        /** A {@code $'...'}, in which a backslash escapes a quote. */
        private void escaping() {
            take(2);
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == '\'') {
                    take(1);
                    return;
                }
                take(c == '\\' ? Math.min(2, text.length() - at) : 1);
            }
            open = true;
        }

        /** After a line a backslash continues: the end of the text, or a line that is code. */
        private void continued() {
            if (at == text.length()) {
                open = true;
                return;
            }
            int end = text.indexOf('\n', at);
            String next = text.substring(at, end < 0 ? text.length() : end).strip();
            if (next.isEmpty() || next.startsWith("#")) {
                throw new Refused("a comment or a blank line after a line a backslash continues");
            }
        }

        private void single() {
            int end = text.indexOf('\'', at + 1);
            if (end < 0) {
                open = true;
                take(text.length() - at);
            } else {
                take(end + 1 - at);
            }
        }

        private void dbl(Building part) {
            take(1);
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == '"') {
                    take(1);
                    return;
                }
                inQuotes(c, part);
            }
            open = true;
        }

        private void parameter(Building part) {
            take(2);
            while (at < text.length()) {
                char c = text.charAt(at);
                if (c == '}') {
                    take(1);
                    return;
                }
                if (c == '\'') {
                    single();
                } else if (c == '"') {
                    dbl(part);
                } else {
                    inQuotes(c, part);
                }
            }
            open = true;
        }

        /** Reads what starts at <c> in double quotes or in a parameter's braces, into <part>. */
        private void inQuotes(char c, Building part) {
            if (c == '\\') {
                if (text.startsWith("\\\n", at)) {
                    at += 2;
                } else {
                    take(Math.min(2, text.length() - at));
                }
            } else if (c == '`') {
                throw new Refused("a command substituted between backquotes");
            } else if (text.startsWith("$(", at)) {
                take(2);
                group(true, part);
            } else if (text.startsWith("${", at)) {
                parameter(part);
            } else {
                take(1);
            }
        }

        private void document() {
            int opens = at;
            take(2);
            if (text.startsWith("-", at)) {
                throw new Refused("a here document opened with <<-");
            }
            Matcher word = WORD.matcher(text).region(at, text.length());
            if (!word.lookingAt()) {
                throw new Refused("a here document whose word is not a name");
            }
            documents.add(new Document(opens, word.group(2), !word.group(1).isEmpty()));
            take(word.end() - at);
        }

        private void take(int count) {
            code.append(text, at, at + count);
            at += count;
        }
    }
}
