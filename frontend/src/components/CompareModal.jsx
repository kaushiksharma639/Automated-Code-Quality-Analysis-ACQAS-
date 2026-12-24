import { useState } from 'react';
import { X, ArrowRight, Minus, Maximize2 } from 'lucide-react';

function DeltaBadge({ value, higherIsBetter = false }) {
  if (value === 0) {
    return <span style={{ color: 'var(--text-muted)' }}>0</span>;
  }
  const positive = higherIsBetter ? value > 0 : value < 0;
  const sign = value > 0 ? `+${value}` : String(value);
  return <span className={positive ? 'delta-pos' : 'delta-neg'}>{sign}</span>;
}

export default function CompareModal({ comparison, onClose }) {
  const [minimized, setMinimized] = useState(false);

  if (!comparison) return null;
  const { baseline, current } = comparison;

  if (minimized) {
    return (
      <div className="minimized-dock">
        <span style={{ fontSize: 13, fontWeight: 600 }}>
          Comparison: <DeltaBadge value={comparison.scoreDelta} higherIsBetter /> pts
        </span>
        <button
          type="button"
          className="btn btn-secondary"
          style={{ padding: '4px 10px', fontSize: 12 }}
          onClick={() => setMinimized(false)}
          title="Restore comparison window"
        >
          <Maximize2 size={13} />
          Restore
        </button>
        <button
          type="button"
          className="btn btn-ghost"
          style={{ padding: 4 }}
          onClick={onClose}
          title="Close comparison"
        >
          <X size={15} />
        </button>
      </div>
    );
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h3>Run Comparison</h3>
          <div style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
            <button
              type="button"
              className="btn btn-ghost"
              onClick={() => setMinimized(true)}
              title="Minimize comparison popup"
            >
              <Minus size={18} />
            </button>
            <button type="button" className="btn btn-ghost" onClick={onClose} title="Close">
              <X size={18} />
            </button>
          </div>
        </div>

        <div className="compare-grid">
          <div className="compare-box">
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Baseline Run</div>
            <div style={{ fontWeight: 700, margin: '4px 0' }}>{baseline.title}</div>
            <div style={{ fontSize: 13 }}>
              Score: <strong>{baseline.score}/100</strong> ({baseline.status}) • {baseline.totalIssues} issues
            </div>
          </div>
          <div className="compare-box">
            <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Current Run</div>
            <div style={{ fontWeight: 700, margin: '4px 0' }}>{current.title}</div>
            <div style={{ fontSize: 13 }}>
              Score: <strong>{current.score}/100</strong> ({current.status}) • {current.totalIssues} issues
            </div>
          </div>
        </div>

        <div className="compare-box" style={{ marginBottom: 16 }}>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 18, fontSize: 13 }}>
            <span>
              Score Delta: <DeltaBadge value={comparison.scoreDelta} higherIsBetter />
            </span>
            <span>
              Total Issues: <DeltaBadge value={comparison.totalIssuesDelta} />
            </span>
            <span>
              Bugs: <DeltaBadge value={comparison.bugsDelta} />
            </span>
            <span>
              Security: <DeltaBadge value={comparison.securityDelta} />
            </span>
            <span>
              Design: <DeltaBadge value={comparison.designDelta} />
            </span>
            <span>
              Style: <DeltaBadge value={comparison.styleDelta} />
            </span>
          </div>
        </div>

        <div style={{ marginBottom: 14 }}>
          <h4 style={{ margin: '0 0 8px', color: 'var(--pass)' }}>
            Resolved Issues ({comparison.resolvedIssues.length})
          </h4>
          {comparison.resolvedIssues.length === 0 ? (
            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>None resolved between these runs.</div>
          ) : (
            <ul style={{ margin: 0, paddingLeft: 18, fontSize: 13, lineHeight: 1.7 }}>
              {comparison.resolvedIssues.map((i, idx) => (
                <li key={idx}>
                  <strong>[{i.severity}]</strong> {i.title} <ArrowRight size={12} style={{ verticalAlign: 'middle' }} /> Fixed
                </li>
              ))}
            </ul>
          )}
        </div>

        <div>
          <h4 style={{ margin: '0 0 8px', color: 'var(--fail)' }}>
            New Issues ({comparison.newIssues.length})
          </h4>
          {comparison.newIssues.length === 0 ? (
            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>No new issues introduced.</div>
          ) : (
            <ul style={{ margin: 0, paddingLeft: 18, fontSize: 13, lineHeight: 1.7 }}>
              {comparison.newIssues.map((i, idx) => (
                <li key={idx}>
                  <strong>[{i.severity}]</strong> Line {i.lineNumber}: {i.title}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
