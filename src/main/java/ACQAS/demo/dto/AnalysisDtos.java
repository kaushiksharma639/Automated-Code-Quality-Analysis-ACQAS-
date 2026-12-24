package ACQAS.demo.dto;

import ACQAS.demo.entity.HealthStatus;
import ACQAS.demo.entity.IssueCategory;
import ACQAS.demo.entity.IssueSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class AnalysisDtos {

	private AnalysisDtos() {
	}

	public record AnalyzeRequest(
			@Size(max = 160)
			String title,

			@Size(max = 255)
			String filename,

			@NotBlank(message = "Source code cannot be empty")
			String code,

			String aiProvider,
			String aiApiKey,
			String aiModel
	) {
	}

	public record CategoryBreakdown(
			int bugs,
			int security,
			int design,
			int style
	) {
	}

	public record IssueDto(
			Long id,
			int lineNumber,
			Integer endLineNumber,
			IssueSeverity severity,
			IssueCategory category,
			String title,
			String explanation,
			String suggestedFix
	) {
	}

	public record AnalysisSummaryDto(
			Long id,
			String title,
			String filename,
			String detectedLanguage,
			int score,
			HealthStatus status,
			int totalIssues,
			CategoryBreakdown breakdown,
			String analysisEngine,
			Instant createdAt
	) {
	}

	public record AnalysisDetailDto(
			Long id,
			String title,
			String filename,
			String sourceCode,
			String detectedLanguage,
			int score,
			HealthStatus status,
			int totalIssues,
			CategoryBreakdown breakdown,
			String summary,
			String analysisEngine,
			Instant createdAt,
			List<IssueDto> issues
	) {
	}

	public record ComparisonDto(
			AnalysisDetailDto baseline,
			AnalysisDetailDto current,
			int scoreDelta,
			int totalIssuesDelta,
			int bugsDelta,
			int securityDelta,
			int designDelta,
			int styleDelta,
			List<IssueDto> resolvedIssues,
			List<IssueDto> newIssues
	) {
	}
}
