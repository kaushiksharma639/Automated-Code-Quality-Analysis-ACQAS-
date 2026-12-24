import { useMemo, useState } from 'react';
import {
  Bug,
  ShieldAlert,
  Layers,
  Paintbrush,
  CheckCircle2,
  AlertTriangle,
  XCircle,
  Cpu,
  FileCode2,
  ChevronDown,
  ChevronUp,
} from 'lucide-react';

const CATEGORY_META = [
  { key: 'ALL', label: 'Total Issues', icon: null },
  { key: 'BUGS', label: 'Bugs', icon: Bug },
  { key: 'SECURITY', label: 'Security', icon: ShieldAlert },
  { key: 'DESIGN', label: 'Design', icon: Layers },
  { key: 'STYLE', label: 'Style', icon: Paintbrush },
];

export default function ResultsPanel({
  analysis,
  selectedIssueId,
  minimized,
  onToggleMinimize,
  onSelectIssue,
}) {
  const [categoryFilter, setCategoryFilter] = useState('ALL');

  const filteredIssues = useMemo(() => {
    const list = analysis?.issues || [];
    if (categoryFilter === 'ALL') return list;
    return list.filter((i) => i.category === categoryFilter);
  }, [analysis, categoryFilter]);

  if (!analysis) {
    return (
      <section className="fixes-card empty-state">
        Paste code or upload a file above and click <strong>Analyze</strong> to view detected
        language, health score, category summary, and prioritized fix suggestions.
      </section>
    );
  }

  const StatusIcon =
    analysis.status === 'PASS'
      ? CheckCircle2
      : analysis.status === 'WARNING'
        ? AlertTriangle
        : XCircle;

  const counts = {
    ALL: analysis.totalIssues,
    BUGS: analysis.breakdown?.bugs ?? 0,
    SECURITY: analysis.breakdown?.security ?? 0,
    DESIGN: analysis.breakdown?.design ?? 0,
    STYLE: analysis.breakdown?.style ?? 0,
  };

  if (minimized) {
    return (
      <section className="results-minimized-bar">
        <div className="lang-badges">
          <span className="badge">
            <FileCode2 size={14} color="#93c5fd" />
            {analysis.detectedLanguage}
          </span>
          <span className={`status-badge ${analysis.status}`}>
            <StatusIcon size={13} style={{ verticalAlign: 'middle', marginRight: 5 }} />
            {analysis.status} • {analysis.score}/100
          </span>
          <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>
            {analysis.totalIssues} issue{analysis.totalIssues === 1 ? '' : 's'}
            {analysis.issues?.[0] ? ` (Top: Line ${analysis.issues[0].lineNumber} — ${analysis.issues[0].title})` : ''}
          </span>
        </div>

        <button
          type="button"
          className="btn btn-secondary"
          style={{ padding: '6px 12px', fontSize: 13 }}
          onClick={onToggleMinimize}
          title="Expand analysis results"
        >
          <ChevronUp size={15} />
          Show Results
        </button>
      </section>
    );
  }

  return (
    <>
      <div className="results-grid">
        <section className="health-card">
          <div className="health-top">
            <div className="lang-badges">
              <span className="badge">
                <FileCode2 size={14} color="#93c5fd" />
                {analysis.detectedLanguage}
              </span>
              <span className="badge" title="Analysis engine used">
                <Cpu size={14} color="#a5b4fc" />
                {analysis.analysisEngine}
              </span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <span className={`status-badge ${analysis.status}`}>
                <StatusIcon size={13} style={{ verticalAlign: 'middle', marginRight: 5 }} />
                {analysis.status}
              </span>
              <button
                type="button"
                className="btn btn-secondary"
                style={{ padding: '4px 10px', fontSize: 12 }}
                onClick={onToggleMinimize}
                title="Minimize results so you have more room to edit code"
              >
                <ChevronDown size={14} />
                Minimize
              </button>
            </div>
          </div>

          <div className="health-score-row">
            <span style={{ color: 'var(--text-muted)', fontSize: 13, fontWeight: 600 }}>
              Code Health Score
            </span>
            <span className="health-score-value">{analysis.score} / 100</span>
          </div>

          <div className="health-bar-track" role="progressbar" aria-valuenow={analysis.score} aria-valuemin={0} aria-valuemax={100}>
            <div
              className={`health-bar-fill ${analysis.status}`}
              style={{ width: `${analysis.score}%` }}
            />
          </div>

          <p className="health-summary">{analysis.summary}</p>
        </section>

        <section className="summary-panel">
          <div className="summary-cards">
            {CATEGORY_META.map(({ key, label, icon: Icon }) => (
              <button
                key={key}
                type="button"
                className={`stat-card ${categoryFilter === key ? 'active' : ''}`}
                onClick={() => setCategoryFilter(key)}
                title={`Filter by ${label}`}
              >
                <span className="stat-label">
                  {Icon && <Icon size={12} style={{ verticalAlign: 'middle', marginRight: 4 }} />}
                  {label}
                </span>
                <span className="stat-num">{counts[key]}</span>
              </button>
            ))}
          </div>
        </section>
      </div>

      <section className="fixes-card">
        <div className="fixes-header">
          <h3>
            What to Fix ({filteredIssues.length}
            {categoryFilter !== 'ALL' ? ` in ${categoryFilter}` : ''})
          </h3>
          <div style={{ display: 'flex', gap: 8 }}>
            {categoryFilter !== 'ALL' && (
              <button
                type="button"
                className="btn btn-secondary"
                style={{ padding: '5px 10px', fontSize: 12 }}
                onClick={() => setCategoryFilter('ALL')}
              >
                Show All Categories
              </button>
            )}
            <button
              type="button"
              className="btn btn-ghost"
              style={{ padding: '5px 10px', fontSize: 12 }}
              onClick={onToggleMinimize}
              title="Collapse results panel"
            >
              <ChevronDown size={14} />
              Minimize
            </button>
          </div>
        </div>

        {filteredIssues.length === 0 ? (
          <div className="empty-state" style={{ padding: '20px 10px' }}>
            {analysis.totalIssues === 0
              ? 'No issues found! Your code passed all quality checks.'
              : `No issues in the ${categoryFilter} category.`}
          </div>
        ) : (
          <div className="fix-list">
            {filteredIssues.map((issue) => (
              <div
                key={issue.id || `${issue.lineNumber}-${issue.title}`}
                className={`fix-item sev-${issue.severity} ${selectedIssueId === issue.id ? 'selected' : ''}`}
                onClick={() => onSelectIssue(issue)}
              >
                <div className="fix-top">
                  <div className="fix-badges">
                    <span className={`sev-pill ${issue.severity}`}>{issue.severity}</span>
                    <span className="badge" style={{ fontSize: 11, padding: '2px 8px' }}>
                      {issue.category}
                    </span>
                    <span className="line-pill">
                      Line {issue.lineNumber}
                      {issue.endLineNumber && issue.endLineNumber !== issue.lineNumber
                        ? `–${issue.endLineNumber}`
                        : ''}
                    </span>
                  </div>
                </div>
                <div className="fix-title">{issue.title}</div>
                <p className="fix-explanation">{issue.explanation}</p>
                <div className="fix-suggestion">
                  <strong>Suggested Fix:</strong> {issue.suggestedFix}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </>
  );
}
