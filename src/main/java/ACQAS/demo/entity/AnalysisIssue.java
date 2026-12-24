package ACQAS.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "analysis_issues")
@Getter
@Setter
@NoArgsConstructor
public class AnalysisIssue {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "analysis_id", nullable = false)
	private CodeAnalysis analysis;

	@Column(name = "line_number", nullable = false)
	private int lineNumber;

	@Column(name = "end_line_number")
	private Integer endLineNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private IssueSeverity severity;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private IssueCategory category;

	@Column(nullable = false, length = 180)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String explanation;

	@Column(name = "suggested_fix", nullable = false, columnDefinition = "TEXT")
	private String suggestedFix;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;
}
