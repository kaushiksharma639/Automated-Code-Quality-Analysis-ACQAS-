package ACQAS.demo.service;

import ACQAS.demo.entity.IssueCategory;
import ACQAS.demo.entity.IssueSeverity;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FallbackCodeAnalyzer {

	public record RawIssue(
			int lineNumber,
			Integer endLineNumber,
			IssueSeverity severity,
			IssueCategory category,
			String title,
			String explanation,
			String suggestedFix,
			boolean syntaxError
	) {
		public RawIssue(
				int lineNumber,
				Integer endLineNumber,
				IssueSeverity severity,
				IssueCategory category,
				String title,
				String explanation,
				String suggestedFix
		) {
			this(lineNumber, endLineNumber, severity, category, title, explanation, suggestedFix, false);
		}
	}

	private record BracketToken(char ch, int lineNumber) {
	}

	private static final Set<String> SEMICOLON_LANGUAGES = Set.of(
			"Java", "C", "C++", "C/C++", "C#", "PHP", "Rust"
	);

	private static final Set<String> BRACE_LANGUAGES = Set.of(
			"Java", "C", "C++", "C/C++", "C#", "JavaScript", "JavaScript (JSX)",
			"TypeScript", "TypeScript (TSX)", "Go", "Rust", "Kotlin", "Swift", "PHP"
	);

	private static final Pattern SECRET_PATTERN = Pattern.compile(
			"(?i)(password|passwd|pwd|secret|api[_-]?key|access[_-]?token|auth[_-]?token|private[_-]?key)\\s*[:=]\\s*[\"'][^\"']{4,}[\"']"
	);
	private static final Pattern SQL_CONCAT_PATTERN = Pattern.compile(
			"(?i)(SELECT|INSERT|UPDATE|DELETE)\\b[^;\\n]*[\"']\\s*[+.]\\s*[a-zA-Z_]"
	);
	private static final Pattern SQL_TEMPLATE_PATTERN = Pattern.compile(
			"(?i)(SELECT|INSERT|UPDATE|DELETE)\\b[^\\n`]*\\$\\{[^}]+\\}"
	);
	private static final Pattern SQL_FSTRING_PATTERN = Pattern.compile(
			"(?i)f[\"'](SELECT|INSERT|UPDATE|DELETE)\\b[^\"']*\\{[^}]+\\}"
	);
	private static final Pattern EVAL_EXEC_PATTERN = Pattern.compile(
			"\\b(eval|exec)\\s*\\(|Runtime\\.getRuntime\\(\\)\\.exec\\s*\\(|os\\.system\\s*\\(|subprocess\\.(run|Popen|call)\\([^)]*shell\\s*=\\s*True"
	);
	private static final Pattern XSS_PATTERN = Pattern.compile(
			"\\.innerHTML\\s*=|dangerouslySetInnerHTML|document\\.write\\s*\\("
	);
	private static final Pattern WEAK_HASH_PATTERN = Pattern.compile(
			"(?i)\\b(MD5|SHA-?1|hashlib\\.md5|hashlib\\.sha1)\\b"
	);
	private static final Pattern INSECURE_HTTP_PATTERN = Pattern.compile(
			"[\"']http://(?!localhost|127\\.0\\.0\\.1)[^\"']+[\"']"
	);
	private static final Pattern EMPTY_CATCH_SINGLE = Pattern.compile(
			"\\b(catch\\s*\\([^)]*\\)|except[^:]*:)\\s*(\\{\\s*\\}|pass\\b)"
	);
	private static final Pattern BARE_EXCEPT_PATTERN = Pattern.compile("^\\s*except\\s*:\\s*(#.*)?$");
	private static final Pattern LOOSE_EQUALITY_PATTERN = Pattern.compile("[^=!<>]==[^=]|!=[^=]");
	private static final Pattern ASSIGN_IN_IF_PATTERN = Pattern.compile("\\bif\\s*\\([^=!<>]*[^=!<>]=[^=][^)]*\\)");
	private static final Pattern DEBUG_PRINT_PATTERN = Pattern.compile(
			"\\b(console\\.(log|debug)|System\\.out\\.println|System\\.err\\.println|print\\s*\\()"
	);
	private static final Pattern TODO_PATTERN = Pattern.compile("(?i)\\b(TODO|FIXME|HACK|XXX)\\b");
	private static final Pattern METHOD_HEADER_PATTERN = Pattern.compile(
			"^(public|private|protected|static|final|synchronized|abstract|default|override|suspend|fun|func|fn|function)\\b.*\\)\\s*(throws\\s+[\\w.,\\s]+)?$"
	);
	private static final Pattern PYTHON_BLOCK_HEADER_PATTERN = Pattern.compile(
			"^(def|class|if|elif|else|for|while|try|except|finally|with)\\b"
	);
	private static final Pattern JAVA_PARAM_PATTERN = Pattern.compile(
			"\\b(?:public|private|protected|static|final|\\s)+[\\w<>\\[\\]]+\\s+\\w+\\s*\\(([^)]*)\\)"
	);

	public List<RawIssue> analyze(String code, String language) {
		List<RawIssue> issues = new ArrayList<>();
		if (code == null || code.isBlank()) {
			return issues;
		}

		String[] lines = code.split("\\R", -1);
		String lang = language != null ? language : "Unknown / Generic";

		// 1. Structural & syntax checks (braces, parentheses, semicolons, Python colons, unclosed strings)
		checkSyntaxAndStructure(lines, lang, issues);

		// 2. Null-safety parameter check for Java / C#
		if ("Java".equals(lang) || "C#".equals(lang)) {
			checkNullSafety(lines, issues);
		}

		// 3. Line-by-line security, bug, design, and style checks
		Map<String, Integer> seenLongLines = new HashMap<>();
		int braceDepth = 0;
		int maxFunctionLength = 0;
		int currentFunctionStart = -1;
		int currentFunctionBaseDepth = 0;

		for (int idx = 0; idx < lines.length; idx++) {
			int lineNum = idx + 1;
			String line = lines[idx];
			String trimmed = line.trim();

			if (SECRET_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.SECURITY,
						"Hardcoded secret or credential",
						"A password, API key, or secret token appears hardcoded directly in source code. Anyone with read access to the repository or build artifacts can extract it.",
						"Move the secret to an environment variable or secrets manager (e.g., System.getenv(\"API_KEY\") or process.env.API_KEY) and rotate the exposed credential."
				));
			}

			if (SQL_CONCAT_PATTERN.matcher(line).find()
					|| SQL_TEMPLATE_PATTERN.matcher(line).find()
					|| SQL_FSTRING_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.SECURITY,
						"Potential SQL injection vulnerability",
						"A SQL query appears to be built by concatenating or interpolating variables directly into the query string, which can let attackers alter the query.",
						"Use parameterized queries or prepared statements (e.g., '?' placeholders or named parameters) instead of string concatenation."
				));
			}

			if (EVAL_EXEC_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.SECURITY,
						"Unsafe dynamic code or shell execution",
						"Executing strings with eval/exec or shell=True exposes the application to arbitrary code or command injection if any part of the input is untrusted.",
						"Replace eval/exec with safe parsing or explicit dispatch maps, and pass command arguments as an array without invoking a shell."
				));
			}

			if (XSS_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.SECURITY,
						"Potential Cross-Site Scripting (XSS) sink",
						"Writing raw HTML directly into the DOM can execute malicious scripts if the content includes unsanitized user input.",
						"Use textContent / standard template escaping, or sanitize HTML with a vetted sanitizer such as DOMPurify before rendering."
				));
			}

			if (WEAK_HASH_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.SECURITY,
						"Weak cryptographic hash algorithm",
						"MD5 and SHA-1 are cryptographically broken and vulnerable to collision attacks.",
						"Use SHA-256/SHA-512 for integrity checks, or BCrypt/Argon2 for password hashing."
				));
			}

			if (INSECURE_HTTP_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.SECURITY,
						"Unencrypted HTTP URL",
						"Communicating over plain HTTP exposes requests and responses to eavesdropping and tampering in transit.",
						"Switch the URL to HTTPS to enforce TLS encryption."
				));
			}

			if (EMPTY_CATCH_SINGLE.matcher(line).find() || isEmptyMultilineCatch(lines, idx)) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.BUGS,
						"Empty exception handler swallows errors",
						"Catching an exception without logging, rethrowing, or recovering silently hides failures and makes debugging very difficult.",
						"Log the error with context, handle the failure explicitly, or rethrow a domain-specific exception."
				));
			}

			if (BARE_EXCEPT_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.BUGS,
						"Bare except clause catches system exits",
						"A bare 'except:' in Python catches KeyboardInterrupt and SystemExit along with normal errors, masking unexpected behavior.",
						"Catch a specific exception type such as 'except ValueError as err:' or at minimum 'except Exception as err:'."
				));
			}

			if (ASSIGN_IN_IF_PATTERN.matcher(line).find() && !trimmed.startsWith("//") && !trimmed.startsWith("*")) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.BUGS,
						"Possible assignment inside conditional",
						"Using a single '=' inside an if condition assigns a value instead of comparing, which is frequently an accidental typo.",
						"Use '==' or '===' for comparison, or move the assignment onto its own line before the condition."
				));
			}

			if ((lang.contains("JavaScript") || lang.contains("TypeScript"))
					&& LOOSE_EQUALITY_PATTERN.matcher(line).find()
					&& !trimmed.startsWith("//")) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.BUGS,
						"Loose equality operator (== or !=)",
						"JavaScript's loose equality performs implicit type coercion (e.g., '' == 0 is true), which often leads to subtle bugs.",
						"Use strict equality ('===' and '!==') so both value and type must match."
				));
			}

			if (trimmed.contains("while (true)") || trimmed.contains("while(true)") || trimmed.equals("while True:")) {
				if (!hasBreakOrReturnNearby(lines, idx)) {
					issues.add(new RawIssue(
							lineNum, lineNum, IssueSeverity.HIGH, IssueCategory.BUGS,
							"Potential infinite loop without clear exit",
							"An unconditional loop without an obvious break or return path nearby may hang the thread or exhaust CPU.",
							"Add an explicit termination condition in the loop header or ensure a clear break/return exit path."
					));
				}
			}

			int openBraces = countChar(line, '{');
			int closeBraces = countChar(line, '}');
			if (currentFunctionStart == -1 && looksLikeFunctionStart(trimmed)) {
				currentFunctionStart = lineNum;
				currentFunctionBaseDepth = braceDepth;
			}
			braceDepth = Math.max(0, braceDepth + openBraces - closeBraces);

			if (braceDepth >= 5 && openBraces > 0) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.DESIGN,
						"Deeply nested control flow (depth " + braceDepth + ")",
						"Deeply nested blocks make control flow hard to read, test, and maintain without missing edge cases.",
						"Use early returns (guard clauses) or extract inner blocks into small, descriptive helper functions."
				));
			}

			if (currentFunctionStart != -1 && braceDepth <= currentFunctionBaseDepth && closeBraces > 0) {
				int length = lineNum - currentFunctionStart + 1;
				if (length > 55 && length > maxFunctionLength) {
					maxFunctionLength = length;
					issues.add(new RawIssue(
							currentFunctionStart, lineNum, IssueSeverity.MEDIUM, IssueCategory.DESIGN,
							"Long function or method (" + length + " lines)",
							"Large functions accumulate multiple responsibilities and become brittle to modify or unit test.",
							"Split the function into smaller single-purpose helpers with clear names."
					));
				}
				currentFunctionStart = -1;
			}

			if (hasTooManyParameters(trimmed)) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.DESIGN,
						"Function has too many parameters",
						"Functions accepting more than 5 parameters are error-prone at call sites and hard to extend cleanly.",
						"Group related parameters into a dedicated configuration/request object or DTO."
				));
			}

			if (TODO_PATTERN.matcher(line).find()) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.LOW, IssueCategory.DESIGN,
						"Unresolved TODO/FIXME marker",
						"A lingering TODO/FIXME/HACK comment indicates incomplete implementation or known technical debt.",
						"Either complete the pending work now or link it to a tracked issue with clear acceptance criteria."
				));
			}

			if (DEBUG_PRINT_PATTERN.matcher(line).find() && !trimmed.startsWith("//") && !trimmed.startsWith("#")) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.LOW, IssueCategory.STYLE,
						"Debug print statement left in code",
						"Console/stdout debug prints clutter production output and lack log levels or structured context.",
						"Remove temporary debug output or replace it with a proper logger (e.g., SLF4J logger.debug/info)."
				));
			}

			if (line.length() > 120) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.LOW, IssueCategory.STYLE,
						"Line exceeds 120 characters (" + line.length() + " chars)",
						"Overly long lines require horizontal scrolling in editors and code reviews, reducing readability.",
						"Wrap arguments, chained calls, or long strings across multiple lines."
				));
			}

			if (trimmed.length() >= 35 && !trimmed.startsWith("import ") && !trimmed.startsWith("//") && !trimmed.startsWith("*")) {
				Integer prevLine = seenLongLines.putIfAbsent(trimmed, lineNum);
				if (prevLine != null) {
					issues.add(new RawIssue(
							lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.DESIGN,
							"Duplicated logic (matches line " + prevLine + ")",
							"The expression on this line repeats line " + prevLine + ". Duplicated code risks drifting out of sync when changes are made.",
							"Extract the repeated logic into a shared helper function or constant."
					));
				}
			}
		}

		return deduplicateByLineAndTitle(issues);
	}

	private void checkSyntaxAndStructure(String[] lines, String lang, List<RawIssue> issues) {
		Deque<BracketToken> stack = new ArrayDeque<>();
		boolean inBlockComment = false;
		boolean isBraceLang = BRACE_LANGUAGES.contains(lang) || "Unknown / Generic".equals(lang);
		boolean isSemicolonLang = SEMICOLON_LANGUAGES.contains(lang);
		boolean isPython = "Python".equals(lang);

		for (int idx = 0; idx < lines.length; idx++) {
			int lineNum = idx + 1;
			String line = lines[idx];
			String trimmed = stripLineComment(line, lang).trim();

			// Scan brackets/braces/parens & unclosed quotes outside strings/comments
			boolean inSingle = false;
			boolean inDouble = false;
			for (int i = 0; i < line.length(); i++) {
				char c = line.charAt(i);
				char next = (i + 1 < line.length()) ? line.charAt(i + 1) : '\0';

				if (inBlockComment) {
					if (c == '*' && next == '/') {
						inBlockComment = false;
						i++;
					}
					continue;
				}
				if (!inSingle && !inDouble) {
					if (c == '/' && next == '/') {
						break;
					}
					if (c == '/' && next == '*') {
						inBlockComment = true;
						i++;
						continue;
					}
					if (c == '#' && (isPython || "Bash".equals(lang) || "Ruby".equals(lang) || "YAML".equals(lang))) {
						break;
					}
				}
				if (c == '\\' && (inSingle || inDouble)) {
					i++;
					continue;
				}
				if (c == '"' && !inSingle) {
					inDouble = !inDouble;
					continue;
				}
				if (c == '\'' && !inDouble && !isPython) {
					inSingle = !inSingle;
					continue;
				}
				if (inSingle || inDouble) {
					continue;
				}

				if (c == '{' || c == '(' || c == '[') {
					stack.push(new BracketToken(c, lineNum));
				} else if (c == '}' || c == ')' || c == ']') {
					if (stack.isEmpty()) {
						issues.add(new RawIssue(
								lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
								"Syntax error: unexpected closing '" + c + "'",
								"Found a closing '" + c + "' on line " + lineNum + " with no matching opening '" + matchingOpen(c) + "'. This will fail to compile or parse.",
								"Remove the extra '" + c + "' or add the missing opening '" + matchingOpen(c) + "' where the block begins.",
								true
						));
					} else {
						BracketToken top = stack.peek();
						if (top.ch() == matchingOpen(c)) {
							stack.pop();
						} else {
							issues.add(new RawIssue(
									lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
									"Syntax error: mismatched '" + c + "' (expected '" + matchingClose(top.ch()) + "')",
									"Line " + lineNum + " closes with '" + c + "', but the open '" + top.ch() + "' from line " + top.lineNumber() + " has not been closed yet.",
									"Close '" + top.ch() + "' from line " + top.lineNumber() + " with '" + matchingClose(top.ch()) + "' or fix the bracket type on line " + lineNum + ".",
									true
							));
							stack.pop();
						}
					}
				}
			}

			if ((inDouble || inSingle) && !trimmed.contains("\"\"\"") && !trimmed.contains("'''")) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
						"Syntax error: unclosed string literal",
						"A string quote opened on line " + lineNum + " is never closed on that line.",
						"Add the missing closing quote at the end of the string literal.",
						true
				));
			}

			if (trimmed.isEmpty() || trimmed.startsWith("@") || trimmed.startsWith("#")) {
				continue;
			}

			// Missing '{' after method/function signature
			if (isBraceLang && METHOD_HEADER_PATTERN.matcher(trimmed).find()) {
				String nextLine = nextNonEmptyTrimmed(lines, idx);
				if (!trimmed.endsWith(";") && !trimmed.endsWith("{") && (nextLine == null || !nextLine.startsWith("{"))) {
					issues.add(new RawIssue(
							lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
							"Syntax error: missing opening brace '{' after method declaration",
							"The method or function declaration on line " + lineNum + " does not open a body with '{' and is not an abstract ';' declaration.",
							"Add '{' at the end of line " + lineNum + " (or on the next line) to start the method body.",
							true
					));
				}
			}

			// Missing semicolon in Java / C / C++ / C# / PHP / Rust
			if (isSemicolonLang && isMissingSemicolon(trimmed, lines, idx)) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
						"Syntax error: missing semicolon ';'",
						"Statement on line " + lineNum + " in " + lang + " is missing a terminating semicolon ';', which will prevent compilation.",
						"Add ';' at the end of line " + lineNum + ": " + trimmed + ";",
						true
				));
			}

			// Missing colon in Python block headers
			if (isPython && PYTHON_BLOCK_HEADER_PATTERN.matcher(trimmed).find()
					&& !trimmed.endsWith(":") && !trimmed.endsWith("\\")) {
				issues.add(new RawIssue(
						lineNum, lineNum, IssueSeverity.CRITICAL, IssueCategory.BUGS,
						"Syntax error: missing ':' at end of Python block header",
						"Python requires a colon ':' at the end of def, class, if/elif/else, loop, or try/except statements.",
						"Append ':' to the end of line " + lineNum + ".",
						true
				));
			}
		}

		while (!stack.isEmpty()) {
			BracketToken unclosed = stack.pop();
			issues.add(new RawIssue(
					unclosed.lineNumber(), unclosed.lineNumber(), IssueSeverity.CRITICAL, IssueCategory.BUGS,
					"Syntax error: unclosed '" + unclosed.ch() + "'",
					"The '" + unclosed.ch() + "' opened on line " + unclosed.lineNumber() + " is never closed.",
					"Add a matching '" + matchingClose(unclosed.ch()) + "' to close the block or expression.",
					true
			));
		}
	}

	private void checkNullSafety(String[] lines, List<RawIssue> issues) {
		Set<String> primitives = Set.of("int", "long", "double", "float", "boolean", "char", "byte", "short", "void");
		Map<String, Integer> nullableParams = new LinkedHashMap<>();
		int methodDepth = 0;

		for (int idx = 0; idx < lines.length; idx++) {
			int lineNum = idx + 1;
			String trimmed = lines[idx].trim();

			if (nullableParams.isEmpty()) {
				Matcher m = JAVA_PARAM_PATTERN.matcher(trimmed);
				if (m.find() && !trimmed.startsWith("if") && !trimmed.startsWith("while") && !trimmed.startsWith("for")) {
					String paramList = m.group(1).trim();
					if (!paramList.isEmpty()) {
						for (String part : paramList.split(",")) {
							String[] tokens = part.trim().split("\\s+");
							if (tokens.length >= 2) {
								String type = tokens[tokens.length - 2].replaceAll("<.*>", "");
								String name = tokens[tokens.length - 1].replaceAll("\\[\\]", "");
								if (!primitives.contains(type) && !type.endsWith("[]")) {
									nullableParams.put(name, lineNum);
								}
							}
						}
					}
					methodDepth = Math.max(1, countChar(lines[idx], '{') - countChar(lines[idx], '}'));
				}
				continue;
			}

			methodDepth += countChar(lines[idx], '{') - countChar(lines[idx], '}');
			for (String param : List.copyOf(nullableParams.keySet())) {
				if (trimmed.contains(param + " == null") || trimmed.contains(param + " != null")
						|| trimmed.contains("requireNonNull(" + param)
						|| trimmed.contains("Optional.ofNullable(" + param)) {
					nullableParams.remove(param);
					continue;
				}
				if (trimmed.matches(".*\\b" + Pattern.quote(param) + "\\s*\\.\\s*\\w+.*")) {
					issues.add(new RawIssue(
							lineNum, lineNum, IssueSeverity.MEDIUM, IssueCategory.BUGS,
							"Potential NullPointerException on '" + param + "'",
							"Parameter '" + param + "' is dereferenced on line " + lineNum + " without checking for null first. Passing null will throw a NullPointerException at runtime.",
							"Add a guard clause before using '" + param + "' (e.g., if (" + param + " == null) return false; or Objects.requireNonNull(" + param + "))."
					));
					nullableParams.remove(param);
				}
			}

			if (methodDepth <= 0) {
				nullableParams.clear();
			}
		}
	}

	private boolean isMissingSemicolon(String trimmed, String[] lines, int idx) {
		if (trimmed.endsWith(";") || trimmed.endsWith("{") || trimmed.endsWith("}")
				|| trimmed.endsWith(":") || trimmed.endsWith(",")) {
			return false;
		}
		if (trimmed.startsWith("public ") || trimmed.startsWith("private ") || trimmed.startsWith("protected ")
				|| trimmed.startsWith("class ") || trimmed.startsWith("interface ")
				|| trimmed.startsWith("enum ") || trimmed.startsWith("record ")) {
			return false;
		}
		if (trimmed.matches("^(if|else|for|while|switch|try|catch|finally|do)\\b.*")) {
			return false;
		}
		// Continuation lines ending in operators or opening parens
		char last = trimmed.charAt(trimmed.length() - 1);
		if (last == '(' || last == '[' || last == '+' || last == '-' || last == '*'
				|| last == '/' || last == '&' || last == '|' || last == '?' || last == '.'
				|| last == '=') {
			return false;
		}
		String next = nextNonEmptyTrimmed(lines, idx);
		if (next != null && (next.startsWith(".") || next.startsWith("&&") || next.startsWith("||")
				|| next.startsWith("?") || next.startsWith(":") || next.startsWith("{")
				|| next.startsWith(")"))) {
			return false;
		}
		return true;
	}

	private String nextNonEmptyTrimmed(String[] lines, int idx) {
		for (int j = idx + 1; j < lines.length; j++) {
			String t = lines[j].trim();
			if (!t.isEmpty() && !t.startsWith("//") && !t.startsWith("#")) {
				return t;
			}
		}
		return null;
	}

	private String stripLineComment(String line, String lang) {
		int idx = line.indexOf("//");
		if (idx >= 0 && !line.substring(0, idx).contains(":\"")) {
			return line.substring(0, idx);
		}
		if ("Python".equals(lang) || "Bash".equals(lang) || "Ruby".equals(lang)) {
			int hash = line.indexOf('#');
			if (hash >= 0) {
				return line.substring(0, hash);
			}
		}
		return line;
	}

	private char matchingOpen(char close) {
		return switch (close) {
			case '}' -> '{';
			case ')' -> '(';
			case ']' -> '[';
			default -> close;
		};
	}

	private char matchingClose(char open) {
		return switch (open) {
			case '{' -> '}';
			case '(' -> ')';
			case '[' -> ']';
			default -> open;
		};
	}

	private boolean isEmptyMultilineCatch(String[] lines, int idx) {
		String trimmed = lines[idx].trim();
		if (!(trimmed.startsWith("catch") && trimmed.endsWith("{"))) {
			return false;
		}
		for (int j = idx + 1; j < Math.min(lines.length, idx + 4); j++) {
			String next = lines[j].trim();
			if (next.isEmpty()) {
				continue;
			}
			return next.equals("}");
		}
		return false;
	}

	private boolean hasBreakOrReturnNearby(String[] lines, int idx) {
		for (int j = idx + 1; j < Math.min(lines.length, idx + 25); j++) {
			String next = lines[j].trim();
			if (next.contains("break") || next.contains("return") || next.contains("throw")) {
				return true;
			}
		}
		return false;
	}

	private boolean looksLikeFunctionStart(String trimmed) {
		return (trimmed.contains("(") && trimmed.endsWith("{")
				&& !trimmed.startsWith("if") && !trimmed.startsWith("for")
				&& !trimmed.startsWith("while") && !trimmed.startsWith("switch")
				&& !trimmed.startsWith("catch"));
	}

	private boolean hasTooManyParameters(String trimmed) {
		if (!(trimmed.contains("(") && trimmed.contains(")")) || trimmed.startsWith("//") || trimmed.startsWith("#")) {
			return false;
		}
		if (!(trimmed.startsWith("public ") || trimmed.startsWith("private ") || trimmed.startsWith("protected ")
				|| trimmed.startsWith("def ") || trimmed.startsWith("function ") || trimmed.startsWith("func ")
				|| trimmed.startsWith("fn "))) {
			return false;
		}
		Matcher m = Pattern.compile("\\(([^)]*)\\)").matcher(trimmed);
		if (!m.find()) {
			return false;
		}
		String params = m.group(1).trim();
		if (params.isEmpty()) {
			return false;
		}
		return params.split(",").length > 5;
	}

	private int countChar(String s, char target) {
		int count = 0;
		for (int i = 0; i < s.length(); i++) {
			if (s.charAt(i) == target) {
				count++;
			}
		}
		return count;
	}

	private List<RawIssue> deduplicateByLineAndTitle(List<RawIssue> raw) {
		List<RawIssue> result = new ArrayList<>();
		Map<String, Boolean> seen = new HashMap<>();
		for (RawIssue item : raw) {
			String key = item.lineNumber() + "::" + item.title();
			if (seen.putIfAbsent(key, Boolean.TRUE) == null) {
				result.add(item);
			}
		}
		return result;
	}
}
