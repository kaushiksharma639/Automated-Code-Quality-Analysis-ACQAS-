package ACQAS.demo.service;

import ACQAS.demo.dto.AnalysisDtos.AnalysisDetailDto;
import ACQAS.demo.dto.AnalysisDtos.AnalysisSummaryDto;
import ACQAS.demo.dto.AnalysisDtos.AnalyzeRequest;
import ACQAS.demo.dto.AnalysisDtos.CategoryBreakdown;
import ACQAS.demo.dto.AnalysisDtos.ComparisonDto;
import ACQAS.demo.dto.AnalysisDtos.IssueDto;
import ACQAS.demo.entity.AnalysisIssue;
import ACQAS.demo.entity.CodeAnalysis;
import ACQAS.demo.entity.IssueCategory;
import ACQAS.demo.entity.User;
import ACQAS.demo.repository.CodeAnalysisRepository;
import ACQAS.demo.service.AiAnalysisService.AiAnalysisResult;
import ACQAS.demo.service.FallbackCodeAnalyzer.RawIssue;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AnalysisService {

	private final CodeAnalysisRepository analysisRepository;
	private final AiAnalysisService aiAnalysisService;

	public AnalysisService(
			CodeAnalysisRepository analysisRepository,
			AiAnalysisService aiAnalysisService
	) {
		this.analysisRepository = analysisRepository;
		this.aiAnalysisService = aiAnalysisService;
	}

	@Transactional
	public AnalysisDetailDto runAndSave(User user, AnalyzeRequest request) {
		AiAnalysisResult result = aiAnalysisService.analyze(
				request.filename(),
				request.code(),
				request.aiProvider(),
				request.aiApiKey(),
				request.aiModel()
		);

		int bugs = 0;
		int security = 0;
		int design = 0;
		int style = 0;
		for (RawIssue issue : result.issues()) {
			switch (issue.category()) {
				case BUGS -> bugs++;
				case SECURITY -> security++;
				case DESIGN -> design++;
				case STYLE -> style++;
			}
		}

		String title = resolveTitle(request.title(), request.filename(), result.detectedLanguage());

		CodeAnalysis entity = new CodeAnalysis();
		entity.setUser(user);
		entity.setTitle(title);
		entity.setFilename(request.filename() != null && !request.filename().isBlank() ? request.filename().trim() : null);
		entity.setSourceCode(request.code());
		entity.setDetectedLanguage(result.detectedLanguage());
		entity.setScore(result.score());
		entity.setStatus(result.status());
		entity.setTotalIssues(result.issues().size());
		entity.setBugsCount(bugs);
		entity.setSecurityCount(security);
		entity.setDesignCount(design);
		entity.setStyleCount(style);
		entity.setSummary(result.summary());
		entity.setAnalysisEngine(result.analysisEngine());

		List<RawIssue> rawIssues = result.issues();
		for (int i = 0; i < rawIssues.size(); i++) {
			RawIssue raw = rawIssues.get(i);
			AnalysisIssue issueEntity = new AnalysisIssue();
			issueEntity.setLineNumber(raw.lineNumber());
			issueEntity.setEndLineNumber(raw.endLineNumber());
			issueEntity.setSeverity(raw.severity());
			issueEntity.setCategory(raw.category());
			issueEntity.setTitle(truncate(raw.title(), 180));
			issueEntity.setExplanation(raw.explanation());
			issueEntity.setSuggestedFix(raw.suggestedFix());
			issueEntity.setSortOrder(i);
			entity.addIssue(issueEntity);
		}

		CodeAnalysis saved = analysisRepository.save(entity);
		return toDetailDto(saved);
	}

	@Transactional(readOnly = true)
	public List<AnalysisSummaryDto> listHistory(User user) {
		return analysisRepository.findAllByUserIdOrderByCreatedAtDesc(user.getId())
				.stream()
				.map(this::toSummaryDto)
				.toList();
	}

	@Transactional(readOnly = true)
	public AnalysisDetailDto getDetail(User user, Long id) {
		CodeAnalysis entity = analysisRepository.findWithIssuesByIdAndUserId(id, user.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found"));
		return toDetailDto(entity);
	}

	@Transactional
	public void deleteAnalysis(User user, Long id) {
		CodeAnalysis entity = analysisRepository.findWithIssuesByIdAndUserId(id, user.getId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found"));
		analysisRepository.delete(entity);
	}

	@Transactional(readOnly = true)
	public ComparisonDto compare(User user, Long baselineId, Long currentId) {
		AnalysisDetailDto baseline = getDetail(user, baselineId);
		AnalysisDetailDto current = getDetail(user, currentId);

		Set<String> baselineKeys = new HashSet<>();
		for (IssueDto issue : baseline.issues()) {
			baselineKeys.add(issueFingerprint(issue));
		}
		Set<String> currentKeys = new HashSet<>();
		for (IssueDto issue : current.issues()) {
			currentKeys.add(issueFingerprint(issue));
		}

		List<IssueDto> resolvedIssues = baseline.issues().stream()
				.filter(i -> !currentKeys.contains(issueFingerprint(i)))
				.toList();
		List<IssueDto> newIssues = current.issues().stream()
				.filter(i -> !baselineKeys.contains(issueFingerprint(i)))
				.toList();

		return new ComparisonDto(
				baseline,
				current,
				current.score() - baseline.score(),
				current.totalIssues() - baseline.totalIssues(),
				current.breakdown().bugs() - baseline.breakdown().bugs(),
				current.breakdown().security() - baseline.breakdown().security(),
				current.breakdown().design() - baseline.breakdown().design(),
				current.breakdown().style() - baseline.breakdown().style(),
				resolvedIssues,
				newIssues
		);
	}

	private String issueFingerprint(IssueDto issue) {
		return issue.category() + "::" + issue.severity() + "::" + issue.title().toLowerCase();
	}

	private AnalysisSummaryDto toSummaryDto(CodeAnalysis entity) {
		return new AnalysisSummaryDto(
				entity.getId(),
				entity.getTitle(),
				entity.getFilename(),
				entity.getDetectedLanguage(),
				entity.getScore(),
				entity.getStatus(),
				entity.getTotalIssues(),
				new CategoryBreakdown(
						entity.getBugsCount(),
						entity.getSecurityCount(),
						entity.getDesignCount(),
						entity.getStyleCount()
				),
				entity.getAnalysisEngine(),
				entity.getCreatedAt()
		);
	}

	private AnalysisDetailDto toDetailDto(CodeAnalysis entity) {
		List<IssueDto> issueDtos = entity.getIssues().stream()
				.map(i -> new IssueDto(
						i.getId(),
						i.getLineNumber(),
						i.getEndLineNumber(),
						i.getSeverity(),
						i.getCategory(),
						i.getTitle(),
						i.getExplanation(),
						i.getSuggestedFix()
				))
				.toList();

		return new AnalysisDetailDto(
				entity.getId(),
				entity.getTitle(),
				entity.getFilename(),
				entity.getSourceCode(),
				entity.getDetectedLanguage(),
				entity.getScore(),
				entity.getStatus(),
				entity.getTotalIssues(),
				new CategoryBreakdown(
						entity.getBugsCount(),
						entity.getSecurityCount(),
						entity.getDesignCount(),
						entity.getStyleCount()
				),
				entity.getSummary(),
				entity.getAnalysisEngine(),
				entity.getCreatedAt(),
				issueDtos
		);
	}

	private String resolveTitle(String title, String filename, String language) {
		if (title != null && !title.isBlank()) {
			return truncate(title.trim(), 160);
		}
		if (filename != null && !filename.isBlank()) {
			return truncate(filename.trim(), 160);
		}
		return language + " Snippet";
	}

	private String truncate(String s, int maxLen) {
		if (s == null || s.length() <= maxLen) {
			return s;
		}
		return s.substring(0, maxLen);
	}
}
