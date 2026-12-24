package ACQAS.demo.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "code_analyses")
@Getter
@Setter
@NoArgsConstructor
public class CodeAnalysis {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(nullable = false, length = 160)
	private String title;

	@Column(length = 255)
	private String filename;

	@Lob
	@Column(name = "source_code", nullable = false, columnDefinition = "LONGTEXT")
	private String sourceCode;

	@Column(name = "detected_language", nullable = false, length = 50)
	private String detectedLanguage;

	@Column(nullable = false)
	private int score;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private HealthStatus status;

	@Column(name = "total_issues", nullable = false)
	private int totalIssues;

	@Column(name = "style_count", nullable = false)
	private int styleCount;

	@Column(name = "bugs_count", nullable = false)
	private int bugsCount;

	@Column(name = "design_count", nullable = false)
	private int designCount;

	@Column(name = "security_count", nullable = false)
	private int securityCount;

	@Column(columnDefinition = "TEXT")
	private String summary;

	@Column(name = "analysis_engine", nullable = false, length = 64)
	private String analysisEngine;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder ASC")
	private List<AnalysisIssue> issues = new ArrayList<>();

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public void addIssue(AnalysisIssue issue) {
		issue.setAnalysis(this);
		issues.add(issue);
	}
}
