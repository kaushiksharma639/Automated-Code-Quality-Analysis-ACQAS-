package ACQAS.demo.service;

import ACQAS.demo.entity.HealthStatus;
import ACQAS.demo.entity.IssueCategory;
import ACQAS.demo.entity.IssueSeverity;
import ACQAS.demo.service.FallbackCodeAnalyzer.RawIssue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiAnalysisService {

	private static final Logger log = LoggerFactory.getLogger(AiAnalysisService.class);

	public record AiAnalysisResult(
			String detectedLanguage,
			int score,
			HealthStatus status,
			String summary,
			String analysisEngine,
			List<RawIssue> issues
	) {
	}

	private final LanguageDetector languageDetector;
	private final FallbackCodeAnalyzer fallbackAnalyzer;
	private final ObjectMapper objectMapper;
	private final RestClient restClient;

	@Value("${acqas.ai.provider:auto}")
	private String defaultProvider;

	@Value("${acqas.ai.gemini.api-key:}")
	private String defaultGeminiKey;

	@Value("${acqas.ai.gemini.model:gemini-3.8-flash}")
	private String defaultGeminiModel;

	@Value("${acqas.ai.openai.api-key:}")
	private String defaultOpenAiKey;

	@Value("${acqas.ai.openai.base-url:https://api.openai.com/v1}")
	private String defaultOpenAiBaseUrl;

	@Value("${acqas.ai.openai.model:gpt-4o-mini}")
	private String defaultOpenAiModel;

	public AiAnalysisService(
			LanguageDetector languageDetector,
			FallbackCodeAnalyzer fallbackAnalyzer,
			ObjectMapper objectMapper
	) {
		this.languageDetector = languageDetector;
		this.fallbackAnalyzer = fallbackAnalyzer;
		this.objectMapper = objectMapper;
		this.restClient = RestClient.builder().build();
	}

	public AiAnalysisResult analyze(
			String filename,
			String code,
			String requestedProvider,
			String requestedApiKey,
			String requestedModel
	) {
		String heuristicLang = languageDetector.detect(filename, code);
		String provider = normalizeProvider(requestedProvider);
		String keyOverride = isPresent(requestedApiKey) ? requestedApiKey.trim() : null;
		String modelOverride = isPresent(requestedModel) ? requestedModel.trim() : null;

		String geminiKey = keyOverride != null && "gemini".equals(provider) ? keyOverride
				: (keyOverride != null && "auto".equals(provider) && !isPresent(defaultGeminiKey) && !isPresent(defaultOpenAiKey) && keyOverride.startsWith("AIza") ? keyOverride : defaultGeminiKey);
		String openAiKey = keyOverride != null && "openai".equals(provider) ? keyOverride
				: (keyOverride != null && "auto".equals(provider) && !isPresent(defaultOpenAiKey) && !keyOverride.startsWith("AIza") ? keyOverride : defaultOpenAiKey);

		if ("gemini".equals(provider) || ("auto".equals(provider) && isPresent(geminiKey))) {
			String model = modelOverride != null ? modelOverride : defaultGeminiModel;
			try {
				return callGemini(code, heuristicLang, geminiKey, model);
			} catch (Exception ex) {
				log.warn("Gemini analysis failed, falling back to built-in analyzer: {}", ex.getMessage());
				return runFallback(code, heuristicLang, "built-in-fallback (Gemini unavailable)");
			}
		}

		if ("openai".equals(provider) || ("auto".equals(provider) && isPresent(openAiKey))) {
			String model = modelOverride != null ? modelOverride : defaultOpenAiModel;
			try {
				return callOpenAi(code, heuristicLang, openAiKey, model);
			} catch (Exception ex) {
				log.warn("OpenAI analysis failed, falling back to built-in analyzer: {}", ex.getMessage());
				return runFallback(code, heuristicLang, "built-in-fallback (OpenAI unavailable)");
			}
		}

		return runFallback(code, heuristicLang, "built-in-heuristic");
	}

	private AiAnalysisResult callGemini(String code, String heuristicLang, String apiKey, String model) throws Exception {
		if (!isPresent(apiKey)) {
			throw new IllegalStateException("Missing Gemini API key");
		}
		String prompt = buildPrompt(code, heuristicLang);

		Map<String, Object> schema = Map.of(
				"type", "OBJECT",
				"properties", Map.of(
						"detectedLanguage", Map.of("type", "STRING"),
						"summary", Map.of("type", "STRING"),
						"issues", Map.of(
								"type", "ARRAY",
								"items", Map.of(
										"type", "OBJECT",
										"properties", Map.of(
												"lineNumber", Map.of("type", "INTEGER"),
												"endLineNumber", Map.of("type", "INTEGER"),
												"severity", Map.of("type", "STRING", "enum", List.of("CRITICAL", "HIGH", "MEDIUM", "LOW")),
												"category", Map.of("type", "STRING", "enum", List.of("BUGS", "SECURITY", "DESIGN", "STYLE")),
												"title", Map.of("type", "STRING"),
												"explanation", Map.of("type", "STRING"),
												"suggestedFix", Map.of("type", "STRING")
										),
										"required", List.of("lineNumber", "severity", "category", "title", "explanation", "suggestedFix")
								)
						)
				),
				"required", List.of("detectedLanguage", "summary", "issues")
		);

		Map<String, Object> body = Map.of(
				"contents", List.of(Map.of(
						"parts", List.of(Map.of("text", prompt))
				)),
				"generationConfig", Map.of(
						"temperature", 0.2,
						"responseMimeType", "application/json",
						"responseSchema", schema
				)
		);

		String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
		String rawResponse = restClient.post()
				.uri(url)
				.header("x-goog-api-key", apiKey)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.body(String.class);

		JsonNode root = objectMapper.readTree(rawResponse);
		String jsonText = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asString("");
		return parseAiJson(jsonText, heuristicLang, "gemini:" + model, code);
	}

	private AiAnalysisResult callOpenAi(String code, String heuristicLang, String apiKey, String model) throws Exception {
		if (!isPresent(apiKey)) {
			throw new IllegalStateException("Missing OpenAI API key");
		}
		String prompt = buildPrompt(code, heuristicLang);
		String endpoint = defaultOpenAiBaseUrl.endsWith("/")
				? defaultOpenAiBaseUrl + "chat/completions"
				: defaultOpenAiBaseUrl + "/chat/completions";

		Map<String, Object> body = Map.of(
				"model", model,
				"temperature", 0.2,
				"response_format", Map.of("type", "json_object"),
				"messages", List.of(
						Map.of("role", "system", "content", "You are ACQAS, an automated multi-language code quality analyzer. Always reply strictly with valid JSON."),
						Map.of("role", "user", "content", prompt)
				)
		);

		String rawResponse = restClient.post()
				.uri(endpoint)
				.header("Authorization", "Bearer " + apiKey)
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.body(String.class);

		JsonNode root = objectMapper.readTree(rawResponse);
		String jsonText = root.path("choices").path(0).path("message").path("content").asString("");
		return parseAiJson(jsonText, heuristicLang, "openai:" + model, code);
	}

	private AiAnalysisResult parseAiJson(String jsonText, String fallbackLang, String engine, String code) throws Exception {
		if (jsonText == null || jsonText.isBlank()) {
			throw new IllegalStateException("Empty response from AI provider");
		}
		String cleaned = stripMarkdownFences(jsonText);
		JsonNode node = objectMapper.readTree(cleaned);

		String detectedLang = node.path("detectedLanguage").asString("").trim();
		if (detectedLang.isEmpty()) {
			detectedLang = fallbackLang;
		}
		String summary = node.path("summary").asString("").trim();

		int maxLines = code.split("\\R", -1).length;
		List<RawIssue> issues = new ArrayList<>();
		JsonNode issuesNode = node.path("issues");
		if (issuesNode.isArray()) {
			for (JsonNode item : issuesNode) {
				int line = Math.max(1, Math.min(maxLines, item.path("lineNumber").asInt(1)));
				int endLine = item.hasNonNull("endLineNumber")
						? Math.max(line, Math.min(maxLines, item.path("endLineNumber").asInt(line)))
						: line;
				IssueSeverity severity = IssueSeverity.fromString(item.path("severity").asString("MEDIUM"));
				IssueCategory category = IssueCategory.fromString(item.path("category").asString("BUGS"));
				String title = item.path("title").asString("Code quality issue").trim();
				String explanation = item.path("explanation").asString("Potential issue detected.").trim();
				String suggestedFix = item.path("suggestedFix").asString("Review and refactor this line.").trim();
				boolean isSyntax = title.toLowerCase(Locale.ROOT).contains("syntax error");
				issues.add(new RawIssue(line, endLine, severity, category, title, explanation, suggestedFix, isSyntax));
			}
		}

		List<RawIssue> sorted = sortIssues(issues);
		int score = calculateScore(sorted);
		HealthStatus status = HealthStatus.fromScore(score);
		if (summary.isEmpty()) {
			summary = buildSummary(detectedLang, score, status, sorted);
		}
		return new AiAnalysisResult(detectedLang, score, status, summary, engine, sorted);
	}

	private AiAnalysisResult runFallback(String code, String detectedLang, String engine) {
		List<RawIssue> raw = fallbackAnalyzer.analyze(code, detectedLang);
		List<RawIssue> sorted = sortIssues(raw);
		int score = calculateScore(sorted);
		HealthStatus status = HealthStatus.fromScore(score);
		String summary = buildSummary(detectedLang, score, status, sorted);
		return new AiAnalysisResult(detectedLang, score, status, summary, engine, sorted);
	}

	private List<RawIssue> sortIssues(List<RawIssue> issues) {
		return issues.stream()
				.sorted(Comparator
						.comparingInt((RawIssue i) -> i.severity().getRank()).reversed()
						.thenComparingInt(RawIssue::lineNumber))
				.toList();
	}

	private int calculateScore(List<RawIssue> issues) {
		int penalty = 0;
		boolean hasSyntaxError = false;
		for (RawIssue issue : issues) {
			penalty += issue.severity().getPenalty();
			if (issue.syntaxError()) {
				hasSyntaxError = true;
			}
		}
		int score = Math.max(0, Math.min(100, 100 - penalty));
		if (hasSyntaxError) {
			score = Math.min(score, 45);
		}
		return score;
	}

	private String buildSummary(String language, int score, HealthStatus status, List<RawIssue> issues) {
		if (issues.isEmpty()) {
			return "Detected " + language + ". No issues found — code health is " + status + " (" + score + "/100).";
		}
		return "Detected " + language + ". Found " + issues.size() + " issue(s) across style, bugs, design, and security; overall health is " + status + " (" + score + "/100).";
	}

	private String buildPrompt(String code, String heuristicLang) {
		String[] lines = code.split("\\R", -1);
		StringBuilder numbered = new StringBuilder();
		for (int i = 0; i < lines.length; i++) {
			numbered.append(i + 1).append(": ").append(lines[i]).append('\n');
		}
		return """
				Analyze the following source code for code quality, bugs, design flaws, style problems, and security vulnerabilities.
				Auto-detect the exact programming language (hint: %s).
				Return ONLY a valid JSON object with this exact structure:
				{
				  "detectedLanguage": "string",
				  "summary": "1-2 sentence plain-language overview",
				  "issues": [
				    {
				      "lineNumber": 1,
				      "endLineNumber": 1,
				      "severity": "CRITICAL | HIGH | MEDIUM | LOW",
				      "category": "BUGS | SECURITY | DESIGN | STYLE",
				      "title": "short concise issue title",
				      "explanation": "plain-language explanation of what is wrong and why it matters",
				      "suggestedFix": "clear, actionable fix suggestion"
				    }
				  ]
				}
				Line numbers MUST match the 1-based line numbers shown before each line below.

				CODE:
				%s
				""".formatted(heuristicLang, numbered);
	}

	private String stripMarkdownFences(String text) {
		String trimmed = text.trim();
		if (trimmed.startsWith("```")) {
			int firstNewline = trimmed.indexOf('\n');
			if (firstNewline > -1) {
				trimmed = trimmed.substring(firstNewline + 1);
			}
			if (trimmed.endsWith("```")) {
				trimmed = trimmed.substring(0, trimmed.length() - 3);
			}
		}
		return trimmed.trim();
	}

	private String normalizeProvider(String requestedProvider) {
		String raw = isPresent(requestedProvider) ? requestedProvider : defaultProvider;
		if (!isPresent(raw)) {
			return "auto";
		}
		return raw.trim().toLowerCase(Locale.ROOT);
	}

	private boolean isPresent(String value) {
		return value != null && !value.trim().isEmpty();
	}
}
